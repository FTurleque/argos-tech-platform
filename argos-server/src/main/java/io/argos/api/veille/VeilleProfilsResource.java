package io.argos.api.veille;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import io.argos.api.Erreur;
import io.argos.api.DemandePage;
import io.argos.api.MotifVeille;
import io.argos.api.preference.PreferencesEffectives;
import io.argos.api.preference.ResolutionPreferences;
import io.argos.api.security.Access;
import io.argos.commun.Pagination;
import io.argos.commun.securite.LimiteurDebit;
import io.argos.commun.securite.Caller;
import io.argos.catalog.profil.CatalogueProfils;
import io.argos.catalog.profil.ManifesteProfil;
import io.argos.impact.MatchRules;
import io.argos.releaseradar.CyclesDeVie;
import io.argos.workspace.preference.ContenuVeille;
import io.argos.workspace.preference.PreferencesService;
import io.quarkus.security.Authenticated;

/**
 * Veille de l'utilisateur courant : celle du profil demandé, avec les abonnements personnels rattachés à ce profil
 * (ABO-14), ou, sans profil demandé, l'union de ses profils actifs (PRF-02, PRF-04, PRF-06, ARCH-0060).
 *
 * <p>Ordre d'application : les droits d'abord (lectures sous la RLS avec le compte de l'appelant, limitées
 * à ses espaces : SEC-0055, PRF-05), puis les profils actifs, puis leurs garde-fous, enfin la fusion sans
 * doublon avec les rubriques de chaque profil ({@link UnionProfils}). La mise en page ne reçoit que ces
 * éléments, avec leurs mentions obligatoires.
 *
 * <p>Catégories de sources restituées : {@value #CATEGORIE_AVIS} (avis de sécurité qui impactent un projet
 * visible, rapprochés par la stratégie du profil {@code developpeur}) et {@value #CATEGORIE_TEXTES} (fiches
 * réglementaires des espaces de l'appelant, validées par un expert métier, ADR-0018). Une fiche non validée
 * n'est jamais candidate, quel que soit le profil, et le garde-fou {@code VALIDATION_HUMAINE} d'un profil
 * s'applique en plus à tout élément qu'il range.
 *
 * <p>Les avis de sécurité retenus par les abonnements {@code PERSONAL} actifs de l'appelant s'ajoutent à cette
 * union, dans la limite de ses droits (décision Q-3 de {@code profils-veille}, ABO-04) : un même avis est restitué
 * une fois, avec ses rubriques de profil et les abonnements qui l'ont retenu ; un avis que seul un abonnement
 * retient n'a pas de rubrique. Les projets concernés restent limités aux espaces de l'appelant.
 *
 * <p>Les sorties, correctifs et fins de support des produits des sujets suivis (abonnements personnels et d'équipe actifs)
 * s'ajoutent à cette union, dans les rubriques {@code versions} et {@code fins-de-support} du profil {@code developpeur}
 * ({@link EcheancesDesSujets}, PRF-15) : chaque échéance nomme son produit et n'est rattachée qu'aux sujets dont la fiche
 * le contient.
 *
 * <p>La veille est restituée par pages au format commun des listes (PRF-09, ARCH-0059), triée ({@link #ORDRE}).
 * {@code total} est le nombre exact d'éléments de l'union et chaque élément est atteignable par pagination, sans
 * profondeur de page maximale (PRF-10, {@link CompositionVeille}).
 */
@Path("/api/v1/me/veille")
@Tag(name = "Veille")
@Authenticated
@Produces(MediaType.APPLICATION_JSON)
public class VeilleProfilsResource {

    /** Avis de sécurité qui impacte un projet visible. */
    public static final String AVIS_SECURITE = "AVIS_SECURITE";
    /** Fiche d'analyse d'un texte officiel, validée par un expert métier. */
    public static final String FICHE_REGLEMENTAIRE = "FICHE_REGLEMENTAIRE";
    /** Catégorie de sources des avis de sécurité (manifestes, {@code categoriesSources}). */
    public static final String CATEGORIE_AVIS = "avis-securite";
    /** Catégorie de sources des textes officiels (manifestes, {@code categoriesSources}). */
    public static final String CATEGORIE_TEXTES = "textes-officiels";

    @Schema(name = "RubriqueElementVeille")
    public record RubriqueVue(String profil, String identifiant, String libelle) {
    }

    /** Rubrique d'un profil actif et nombre d'éléments de toute la veille qui en relèvent. */
    @Schema(name = "RubriqueDeSommaire")
    public record RubriqueComptee(String profil, String identifiant, String libelle, long nombre) {
    }

    /**
     * Échéance d'un produit du calendrier des sorties que retient un sujet suivi (PRF-15) : {@code nature} vaut
     * {@code SORTIE}, {@code CORRECTIF} ou {@code FIN_DE_SUPPORT}. {@code version} vient de la source externe : donnée non
     * fiable, à rendre comme texte.
     */
    @Schema(name = "EcheanceProduitVeille")
    public record EcheanceVue(String produit, String version, String nature) {
    }

    @Schema(name = "ProjetConcerne")
    public record ProjetVue(UUID projetId, String projet, MatchRules.Level niveau) {
    }

    /** Intervalle de versions affectées : {@code depuis} incluse, {@code avant} exclue, {@code jusqua} incluse. */
    @Schema(name = "PlageAffectee")
    public record PlageVue(String depuis, String avant, String jusqua) {
    }

    /** Intervalles d'un paquet, en liste bornée : ceux montrés et le nombre des autres. */
    @Schema(name = "PlagesAffectees")
    public record PlagesVue(List<PlageVue> montrees, int autres) {
    }

    /** Versions d'un paquet, en liste bornée : celles montrées et le nombre des autres. */
    @Schema(name = "VersionsListees")
    public record VersionsVue(List<String> montrees, int autres) {
    }

    /**
     * Paquet touché par un avis : {@code versions} énumère les versions que la source donne sans intervalle,
     * {@code corrigees} les versions corrigées qu'elle donne, {@code sansCorrectif} les intervalles pour lesquels elle
     * n'en donne aucune.
     */
    @Schema(name = "PaquetTouche")
    public record PaquetVue(String paquet, String ecosysteme, PlagesVue plages, VersionsVue versions,
            VersionsVue corrigees, PlagesVue sansCorrectif) {
    }

    /** Faits de la source d'un élément (PRF-11). Les textes sont des données externes, à rendre comme texte. */
    @Schema(name = "FaitsElementVeille")
    public record FaitsVue(
            @Schema(description = "Extrait en texte brut du texte de la source ; absent si elle n'en donne pas.")
            String extrait,
            @Schema(description = "Paquets touchés par un avis : ceux des projets visibles de l'appelant, à défaut ceux"
                    + " de l'avis.") List<PaquetVue> paquets,
            @Schema(description = "Nombre de paquets touchés non détaillés.") int autresPaquets,
            @Schema(description = "Mise à jour ou vérification de version à faire, seulement quand la source donne une"
                    + " version corrigée.")
            String action) {
    }

    /**
     * Élément de veille restitué une seule fois. Le titre vient de la source : donnée externe non fiable,
     * à rendre comme texte.
     */
    @Schema(name = "ElementVeilleProfils")
    public record ElementVue(String type, UUID id, String source, String identifiant, String titre, String resume,
            String gravite, Instant date, LocalDate dateEffet, String lien, List<String> profils,
            List<RubriqueVue> rubriques, List<String> gardeFous, String mentionValidation, List<ProjetVue> projets,
            @Schema(description = "Abonnements PERSONAL de l'appelant qui ont retenu l'élément (décision Q-3) ; vide"
                    + " si l'élément ne vient que de ses profils actifs. Un élément sans profil vient seulement de"
                    + " ces abonnements.") List<UUID> abonnements,
            @Schema(description = "Sujets suivis et abonnements pour lesquels l'élément est restitué, une seule fois"
                    + " chacun (SUJ-10) ; vide si l'élément ne vient que des profils actifs. Le champ abonnements est"
                    + " conservé pour les clients installés.") List<MotifVeille> motifs,
            @Schema(description = "Mention « produit par l'IA » quand le résumé vient du modèle (ARCH-0023) ; absente"
                    + " sinon.") String mentionIa,
            @Schema(description = "Mention de la source, de sa licence et de la date de dernière mise à jour des"
                    + " données, quand la source l'exige (Licence Ouverte des textes officiels) ; absente sinon.")
            String mentionSource,
            FaitsVue faits,
            @Schema(description = "Produit, branche et nature d'une échéance du calendrier des sorties (type"
                    + " ECHEANCE_PRODUIT, PRF-15) ; absent pour les autres éléments.") EcheanceVue echeance) {
    }

    /**
     * Page de la veille (PRF-09, ARCH-0059) : éléments de la page, numéro de page, taille appliquée, nombre d'éléments
     * de la veille demandée, profils actifs de l'appelant et sommaire de toute la veille.
     */
    @Schema(name = "VeilleProfils")
    public record Veille(List<ElementVue> items, int page, int size, long total, List<String> profilsActifs,
            @Schema(description = "Chaque rubrique du profil demandé, ou de tous les profils actifs, avec le nombre"
                    + " d'éléments de toute la veille qui en relèvent, quelle que soit la page ; un élément que seuls des"
                    + " abonnements retiennent ne relève d'aucune.")
            List<RubriqueComptee> sommaire,
            @Schema(description = "État de fraîcheur du calendrier des produits des sujets suivis (PRF-15-S3) : un produit"
                    + " dont la dernière synchronisation a échoué est EN_ERREUR et garde ses échéances connues, un produit"
                    + " jamais synchronisé est JAMAIS_SYNCHRONISE sans échéance ; vide sans sujet suivi qui désigne un produit.")
            List<CyclesDeVie.EtatProduit> calendrier) {

        Veille(CompositionVeille.Composee composee, List<String> profilsActifs) {
            this(composee.page().items(), composee.page().page(), composee.page().size(), composee.page().total(),
                    profilsActifs, composee.sommaire(), composee.calendrier());
        }
    }

    /** Ordre de la veille : date la plus récente d'abord, sans date en dernier, puis type et identifiant (texte). */
    static final Comparator<ElementVue> ORDRE = Comparator
            .comparing(ElementVue::date, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(ElementVue::type)
            .thenComparing(element -> element.id().toString());

    @Inject
    Access access;

    @Inject
    PreferencesService preferences;

    @Inject
    ResolutionPreferences resolution;

    @Inject
    CatalogueProfils catalogue;

    @Inject
    CompositionVeille composition;

    @ConfigProperty(name = "argos.veille.debit.requetes-par-minute", defaultValue = "60")
    int requetesParMinute;

    private LimiteurDebit limiteur;

    @PostConstruct
    void initialiser() {
        limiteur = new LimiteurDebit(requetesParMinute);
    }

    @GET
    @Operation(summary = "Veille de l'appelant : éléments sans doublon du profil demandé et de ses abonnements PERSONAL rattachés"
            + " à ce profil, ou union de ses profils actifs sans profil demandé, avec rubriques et garde-fous")
    @APIResponse(responseCode = "200", description = "Page de la veille, triée par date décroissante (DATE, par défaut) ou"
            + " par priorité (PRIORITE : avis impactants du plus grave au moins grave, fiches, puis le reste), puis type et"
            + " identifiant")
    @APIResponse(responseCode = "400", description = "Paramètre page ou size non entier, ordre autre que DATE ou PRIORITE,"
            + " ou profil inactif ou inconnu (DONNEE_INVALIDE)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Veille veille(@BeanParam DemandePage demande,
            @Parameter(description = "Ordre : DATE ou PRIORITE ; par défaut, la présentation enregistrée du compte"
                    + " (DATE sinon)") @QueryParam("ordre") String ordre,
            @Parameter(description = "Profil actif de l'appelant à restituer ; absent ou blanc : l'union de ses profils actifs")
            @QueryParam("profil") String profil) {
        Pagination pagination = demande.pagination();
        Caller caller = access.authenticated();
        limiteur.exiger(caller.accountId());
        PreferencesEffectives effectives = resolution.resoudre(preferences.lire(caller.accountId()));
        // Sans `ordre`, la présentation enregistrée du compte s'applique (PRF-14-S3), pour tout client.
        OrdreVeille ordreDemande = OrdreVeille.demande(ordre == null || ordre.isBlank() ? effectives.presentation() : ordre);
        PerimetreVeille perimetre = PerimetreVeille.demande(profil, effectives.profilsActifs(), catalogue);
        ContenuVeille contenu = ContenuVeille.reconnu(effectives.contenu()).orElse(ContenuVeille.PAR_DEFAUT);
        return new Veille(composition.page(perimetre, caller, pagination, ordreDemande, contenu),
                perimetre.actifs().stream().map(ManifesteProfil::identifiant).toList());
    }
}
