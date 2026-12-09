package io.argos.api.veille;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.api.MotifVeille;
import io.argos.api.SignauxAbonnements;
import io.argos.api.preference.ResolutionPreferences;
import io.argos.api.veille.ActualitesResource.ActualiteVue;
import io.argos.commun.securite.Caller;
import io.argos.entites.ElementEntite;
import io.argos.signal.web.ActualitesWeb;
import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Éléments du thème « Cinéma et séries » de la page « Actualités » (PRF-16) : articles et sorties que retiennent les
 * entités suivies par l'appelant, rangés en trois sections (Actualités, Sorties, Disponibilités). Les articles viennent en
 * premier, du plus récent au plus ancien, puis les sorties, de la plus proche à la plus lointaine, et les bandes-annonces
 * (liens externes, section « Sorties »), puis les disponibilités, de la plus récemment repérée à la plus ancienne. Ces
 * éléments ne sont pas des signaux : « Ma veille » ne les restitue pas (PRF-21).
 *
 * <p>Titres, extraits, noms de médias et de plateformes viennent des flux, de TMDB et de JustWatch : données externes,
 * restituées comme citations non fiables. La sortie et la bande-annonce portent l'attribution {@code TMDB} (ENT-10) ; la
 * disponibilité, {@code JustWatch}, avec la mention « repéré le » (ENT-06), la mention « sort le » restant réservée aux
 * dates annoncées par la source.
 */
@ApplicationScoped
class ElementsCulture {

    /** Thème de la page « Actualités » qui restitue les éléments des entités suivies. */
    static final String THEME = "Cinéma et séries";

    /** Profil dont la page « Actualités » propose le thème même sans entité suivie (PRF-16-S2). */
    static final String PROFIL = "culture";

    /** Attribution des événements datés. */
    static final String ATTRIBUTION_TMDB = "TMDB";

    /** Attribution des disponibilités (conditions de l'API TMDB, ENT-06). */
    static final String ATTRIBUTION_JUSTWATCH = "JustWatch";

    /** Section de la page « Actualités » : la rubrique du profil qui range l'élément. */
    enum Section { ACTUALITES, SORTIES, DISPONIBILITES }

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.FRENCH);
    private static final Map<String, String> STATUTS = Map.of("ANNONCE", "annoncée", "REPORTE", "reportée", "PASSE", "sortie");
    private static final Map<String, String> OFFRES = Map.of("FLATRATE", "abonnement", "ADS", "avec publicités", "RENT",
            "location", "BUY", "achat");

    @Inject
    SubscriptionService subscriptions;

    @Inject
    SignauxAbonnements signauxAbonnements;

    @Inject
    PreferencesService preferences;

    @Inject
    ResolutionPreferences resolution;

    /** Vrai si le profil culture est actif pour l'appelant. */
    boolean profilActif(UUID compteId) {
        return resolution.resoudre(preferences.lire(compteId)).profilsActifs().contains(PROFIL);
    }

    /** Éléments retenus par les entités que l'appelant suit, articles puis sorties. */
    List<ActualiteVue> elements(Caller caller, BornesFaits bornes) {
        List<SignauxAbonnements.ElementRetenu> retenus = signauxAbonnements.entitesPour(
                subscriptions.activeFor(caller.accountId(), caller.espacesMembre()));
        List<ActualiteVue> articles = retenus.stream().filter(retenu -> retenu.element().type() == ElementEntite.Type.ARTICLE
                && retenu.element().article() != null)
                .sorted(Comparator.comparing((SignauxAbonnements.ElementRetenu retenu) -> retenu.element().instant())
                        .reversed().thenComparing(retenu -> retenu.element().id()))
                .map(retenu -> article(retenu.element(), retenu.motifs(), bornes)).toList();
        List<ActualiteVue> sorties = retenus.stream().filter(retenu -> retenu.element().type() == ElementEntite.Type.EVENEMENT)
                .sorted(Comparator.comparing((SignauxAbonnements.ElementRetenu retenu) -> retenu.element().date())
                        .thenComparing(retenu -> retenu.element().id()))
                .map(retenu -> sortie(retenu.element(), retenu.motifs(), bornes)).toList();
        List<ActualiteVue> bandesAnnonces = retenus.stream()
                .filter(retenu -> retenu.element().type() == ElementEntite.Type.BANDE_ANNONCE)
                .sorted(Comparator.comparing((SignauxAbonnements.ElementRetenu retenu) -> retenu.element().instant()).reversed()
                        .thenComparing(retenu -> retenu.element().id()))
                .map(retenu -> bandeAnnonce(retenu.element(), retenu.motifs(), bornes)).toList();
        List<ActualiteVue> disponibilites = retenus.stream()
                .filter(retenu -> retenu.element().type() == ElementEntite.Type.DISPONIBILITE)
                .sorted(Comparator.comparing((SignauxAbonnements.ElementRetenu retenu) -> retenu.element().date()).reversed()
                        .thenComparing(retenu -> retenu.element().id()))
                .map(retenu -> disponibilite(retenu.element(), retenu.motifs(), bornes)).toList();
        return java.util.stream.Stream.of(articles, sorties, bandesAnnonces, disponibilites).flatMap(List::stream).toList();
    }

    private static ActualiteVue bandeAnnonce(ElementEntite element, List<MotifVeille> motifs, BornesFaits bornes) {
        ElementEntite.Complement video = element.complement();
        String texte = "Bande-annonce : " + video.libelle();
        return new ActualiteVue(element.id(), "BANDE_ANNONCE", element.nom(), video.lien(), element.instant(), element.instant(),
                externe(texte), List.of(new ActualitesWeb.Citation(null, ATTRIBUTION_TMDB, "TMDB", video.lien())),
                FaitsSource.texte(texte, bornes), Section.SORTIES.name(), motifs, ATTRIBUTION_TMDB, null);
    }

    private static ActualiteVue disponibilite(ElementEntite element, List<MotifVeille> motifs, BornesFaits bornes) {
        ElementEntite.Complement offre = element.complement();
        String texte = "Disponible sur " + offre.libelle() + " (" + OFFRES.getOrDefault(element.statut(), "offre") + ") en "
                + element.pays() + ", repéré le " + JOUR.format(element.date()) + ". Données de disponibilité : "
                + ATTRIBUTION_JUSTWATCH + ".";
        return new ActualiteVue(element.id(), "DISPONIBILITE", element.nom(), offre.lien(),
                element.date().atStartOfDay().toInstant(ZoneOffset.UTC), element.instant(), externe(texte),
                List.of(new ActualitesWeb.Citation(null, ATTRIBUTION_JUSTWATCH, "JUSTWATCH", offre.lien())),
                FaitsSource.texte(texte, bornes), Section.DISPONIBILITES.name(), motifs, ATTRIBUTION_JUSTWATCH, null);
    }

    private static ActualiteVue article(ElementEntite element, List<MotifVeille> motifs, BornesFaits bornes) {
        ElementEntite.ContenuArticle contenu = element.article();
        String media = contenu.rapportePar() == null ? "Source de référence" : contenu.rapportePar();
        return new ActualiteVue(element.id(), "ARTICLE", contenu.titre(), contenu.lien(), null, element.instant(),
                externe(contenu.extrait()), List.of(new ActualitesWeb.Citation(null, media, "MEDIA", contenu.lien())),
                FaitsSource.texte(contenu.extrait(), bornes), Section.ACTUALITES.name(), motifs, null,
                contenu.rapportePar());
    }

    private static ActualiteVue sortie(ElementEntite element, List<MotifVeille> motifs, BornesFaits bornes) {
        LocalDate date = element.date();
        String statut = STATUTS.getOrDefault(element.statut(), "annoncée");
        String texte = "Sortie le " + JOUR.format(date) + " (" + element.pays() + "), " + statut + ".";
        return new ActualiteVue(element.id(), "SORTIE", element.nom(), null, date.atStartOfDay().toInstant(ZoneOffset.UTC),
                element.instant(), externe(texte), List.of(new ActualitesWeb.Citation(null, ATTRIBUTION_TMDB, "TMDB", null)),
                FaitsSource.texte(texte, bornes), Section.SORTIES.name(), motifs, ATTRIBUTION_TMDB, null);
    }

    private static ActualitesWeb.ContenuExterne externe(String texte) {
        return new ActualitesWeb.ContenuExterne(texte, ActualitesWeb.NATURE, false);
    }
}
