package io.argos.api.veille;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import io.argos.api.DemandePage;
import io.argos.api.Erreur;
import io.argos.api.MotifVeille;
import io.argos.api.preference.PreferencesEffectives;
import io.argos.api.preference.ResolutionPreferences;
import io.argos.api.security.Access;
import io.argos.api.veille.VeilleProfilsResource.FaitsVue;
import io.argos.catalog.profil.CatalogueProfils;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Page;
import io.argos.commun.securite.Caller;
import io.argos.signal.web.ActualitesWeb;
import io.argos.signal.web.NomsDeTheme;
import io.argos.signal.web.ResumesVeille;
import io.argos.workspace.preference.ContenuVeille;
import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.subscription.SubscriptionService;
import io.quarkus.security.Authenticated;

/**
 * Page « Actualités » de l'utilisateur courant (PRF-20, PRF-21) : les éléments qui informent sur les sujets suivis,
 * à côté de « Ma veille » ({@link VeilleProfilsResource}) qui restitue ce qui peut demander une action. Les deux
 * lectures ne partagent aucun élément : celle-ci ne lit que les actualités des sources web.
 *
 * <p>Mêmes règles de visibilité que « Ma veille » : lectures sous la RLS avec le compte de l'appelant, sources
 * personnelles et sources des espaces dont il est membre. Le serveur ne porte aucune règle propre à un thème : il
 * filtre sur le thème de la source qui a reçu l'actualité la première (WEB-08, PRF-13), ou sur son absence pour
 * « Sans thème » (PRF-13-S5).
 *
 * <p>Avec un profil demandé (PRF-02, ARCH-0060), les sources du catalogue et les entités ou baromètres suivis se limitent aux
 * abonnements de ce profil et au socle d'équipe. Une source personnelle ou d'espace n'est rattachée à aucun profil : ses
 * actualités paraissent avec chacun.
 */
@Path("/api/v1/me/actualites")
@Tag(name = "Veille")
@Authenticated
@Produces(MediaType.APPLICATION_JSON)
public class ActualitesResource {

    /**
     * Actualité de la page : les champs de {@link ActualitesWeb.Actualite} et les faits de sa source (PRF-11-S3). Le
     * titre, le contenu et l'extrait viennent de la source : données externes, à rendre comme texte.
     */
    @Schema(name = "ActualiteAffichee")
    public record ActualiteVue(UUID id, String type, String titre, String lien, Instant publieLe, Instant recuLe,
            ActualitesWeb.ContenuExterne contenu, List<ActualitesWeb.Citation> sources,
            @Schema(description = "Faits de la source : extrait en texte brut, absent quand la source ne donne que le"
                    + " titre ; jamais de paquet ni d'action pour une actualité.") FaitsVue faits,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @Schema(description = "Section d'un thème « Cinéma et séries », « Musique »  ou « Emploi » : ACTUALITES,"
                    + " SORTIES, DISPONIBILITES, PARUTIONS ou MARCHE ; absent d'une actualité de source web.") String section,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @Schema(description = "Entités suivies qui retiennent l'élément ; absent d'une actualité de source web.")
            List<MotifVeille> motifs,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @Schema(description = "Source de l'information datée à attribuer : TMDB ; JustWatch pour une disponibilité ;"
                    + " MusicBrainz pour une parution.")
            String attribution,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @Schema(description = "Média qui rapporte l'information d'un article ; absent s'il est confirmé par une source"
                    + " de référence.") String rapportePar,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @Schema(description = "Indicateurs publiés par France Travail pour un baromètre de l'emploi : valeurs, périodes,"
                    + " unité d'un salaire ; absent d'un autre élément.") MarcheVue marche,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @Schema(description = "Résumé en français produit par l'IA, pour l'utilisateur qui a choisi « faits et résumé »"
                    + " (IAG-06) : texte produit à partir du contenu de la source, qui ne remplace jamais ses faits ; absent"
                    + " quand le contenu choisi est « faits seuls » ou que le résumé n'est pas encore produit.")
            String resume,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @Schema(description = "Mention « produit par l'IA » qui accompagne le résumé ; absente sans résumé.")
            String mentionIa) {

        /** Identité d'un élément de la page : identifiant, type, titre et lien. */
        record Entete(UUID id, String type, String titre, String lien) {
        }

        /** Dates d'un élément : publication par sa source, réception par ARGOS. */
        record Dates(Instant publieLe, Instant recuLe) {
        }

        /** Provenance d'un élément : contenu externe, sources qui le citent et faits restitués. */
        record Provenance(ActualitesWeb.ContenuExterne contenu, List<ActualitesWeb.Citation> sources, FaitsVue faits) {
        }

        /** Rattachement d'un élément à la veille : section du thème, motifs, attribution, média et indicateurs du marché. */
        record Rattachement(String section, List<MotifVeille> motifs, String attribution, String rapportePar, MarcheVue marche) {
        }

        /** Élément sans résumé : ceux de la page « Actualités » qui ne viennent pas d'une source web. */
        static ActualiteVue element(Entete entete, Dates dates, Provenance provenance, Rattachement rattachement) {
            return new ActualiteVue(entete.id(), entete.type(), entete.titre(), entete.lien(), dates.publieLe(), dates.recuLe(),
                    provenance.contenu(), provenance.sources(), provenance.faits(), rattachement.section(), rattachement.motifs(),
                    rattachement.attribution(), rattachement.rapportePar(), rattachement.marche(), null, null);
        }

        static ActualiteVue depuis(ActualitesWeb.Actualite actualite, BornesFaits bornes, String resume) {
            return new ActualiteVue(actualite.id(), actualite.type(), actualite.titre(), actualite.lien(),
                    actualite.publieLe(), actualite.recuLe(), actualite.contenu(), actualite.sources(),
                    FaitsSource.texte(actualite.contenu().texte(), bornes), null, null, null, null, null,
                    resume, resume == null ? null : ResumesVeille.MENTION);
        }
    }

    @Inject
    Access access;

    @Inject
    BornesFaits bornes;

    @Inject
    ActualitesWeb actualites;

    @Inject
    ElementsCulture culture;

    @Inject
    ElementsEmploi emploi;

    @Inject
    PreferencesService preferences;

    @Inject
    ResolutionPreferences resolution;

    @Inject
    CatalogueProfils catalogue;

    @Inject
    SubscriptionService subscriptions;

    @Inject
    ResumesVeille resumes;

    @GET
    @Operation(summary = "Actualités de l'appelant par thème : articles des sources web qu'il suit, une seule fois chacun,"
            + " du plus récent au plus ancien")
    @APIResponse(responseCode = "200", description = "Page d'actualités, contenu externe cité et marqué non fiable")
    @APIResponse(responseCode = "400", description = "Paramètre page ou size non entier, thème de plus de 40"
            + " caractères, ou profil inactif ou inconnu (DONNEE_INVALIDE)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    public Page<ActualiteVue> actualites(@BeanParam DemandePage demande,
            @Parameter(description = "Thème à afficher ; absent ou blanc : toutes les actualités ; « Sans thème », sans"
                    + " égard à la casse, à la forme Unicode, aux caractères de largeur nulle ni aux blancs entre les mots :"
                    + " celles des sources sans thème. Un thème sans actualité donne une page vide.")
            @QueryParam("theme") String theme,
            @Parameter(description = "Profil actif de l'appelant à restituer ; absent ou blanc : toutes ses actualités")
            @QueryParam("profil") String profil) {
        var pagination = demande.pagination();
        String themeDemande = NomsDeTheme.demande(theme);
        if (themeDemande != null && themeDemande.codePointCount(0, themeDemande.length()) > NomsDeTheme.LONGUEUR_MAX) {
            throw new DonneeInvalide("Le thème ne doit pas dépasser " + NomsDeTheme.LONGUEUR_MAX + " caractères.");
        }
        Caller caller = access.authenticated();
        // Une lecture des préférences par page, jamais par actualité.
        PreferencesEffectives effectives = effectives(caller);
        PerimetreVeille perimetre = PerimetreVeille.demande(profil, effectives.profilsActifs(), catalogue);
        if (ElementsCulture.estUnTheme(themeDemande)) {
            return Page.extraire(culture.elements(caller, perimetre, bornes, themeDemande), pagination);
        }
        if (ElementsEmploi.estUnTheme(themeDemande)) {
            return Page.extraire(emploi.elements(caller, perimetre, bornes), pagination);
        }
        Page<ActualitesWeb.Actualite> page = actualites.page(caller.accountId(), themeDemande, selection(caller, perimetre),
                pagination);
        // Sans « faits et résumé », ni lecture ni demande de résumé (IAG-06-S4).
        Map<UUID, String> resumesDisponibles = ContenuVeille.FAITS_ET_RESUME.name().equals(effectives.contenu())
                ? resumes.pourActualites(page.items(), caller.accountId()) : Map.of();
        return page.convertir(actualite -> ActualiteVue.depuis(actualite, bornes, resumesDisponibles.get(actualite.id())));
    }

    private PreferencesEffectives effectives(Caller caller) {
        return resolution.resoudre(preferences.lire(caller.accountId()));
    }

    /** Sources lues : toutes sans profil demandé ; sinon celles du catalogue se limitent aux sujets de ce profil. */
    private ActualitesWeb.SelectionSources selection(Caller caller, PerimetreVeille perimetre) {
        if (perimetre.profil().isEmpty()) {
            return ActualitesWeb.SelectionSources.TOUTES;
        }
        return new ActualitesWeb.SelectionSources(
                perimetre.sujets(subscriptions.activeFor(caller.accountId(), caller.espacesMembre())));
    }

    @GET
    @Path("/themes")
    @Operation(summary = "Thèmes non vides des actualités de l'appelant, avec leur nombre d'actualités visibles")
    @APIResponse(responseCode = "200", description = "Thèmes à proposer dans le sous-menu « Actualités », un par nom"
            + " sans distinction de casse ; « Cinéma et séries » dès que le profil culture est restitué ou qu'une entité"
            + " suivie retient un élément, même s'il n'y en a aucun (PRF-16-S2) ; « Musique » dès qu'un artiste ou un"
            + " label est suivi ou qu'un élément musical existe (ENT-18) ; « Emploi » dès que le profil emploi est restitué ou"
            + " qu'un baromètre est suivi (EMP-01) ; « Sans thème », en dernier, compte les actualités des sources sans"
            + " thème dès qu'une source a un thème (PRF-13-S5) ; vide tant qu'aucune source n'a de thème")
    @APIResponse(responseCode = "400", description = "Profil inactif ou inconnu (DONNEE_INVALIDE)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    public List<ActualitesWeb.ThemeActualites> themes(
            @Parameter(description = "Profil actif de l'appelant à restituer ; absent ou blanc : toutes ses actualités")
            @QueryParam("profil") String profil) {
        Caller caller = access.authenticated();
        PerimetreVeille perimetre = PerimetreVeille.demande(profil, effectives(caller).profilsActifs(), catalogue);
        ActualitesWeb.ThemesDesSources desSources = actualites.themes(caller.accountId(), selection(caller, perimetre));
        List<ActualitesWeb.ThemeActualites> themes = new ArrayList<>(desSources.nommes());
        themes.addAll(culture.themes(caller, perimetre, bornes));
        emploi.theme(caller, perimetre).ifPresent(themes::add);
        desSources.sansTheme().ifPresent(themes::add);
        return themes;
    }
}
