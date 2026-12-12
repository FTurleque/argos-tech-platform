package io.argos.api.veille;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.api.MotifVeille;
import io.argos.api.SignauxAbonnements;
import io.argos.api.SignauxAbonnements.ElementRetenu;
import io.argos.api.preference.ResolutionPreferences;
import io.argos.api.veille.ActualitesResource.ActualiteVue;
import io.argos.api.veille.ActualitesResource.ActualiteVue.Dates;
import io.argos.api.veille.ActualitesResource.ActualiteVue.Entete;
import io.argos.api.veille.ActualitesResource.ActualiteVue.Provenance;
import io.argos.api.veille.ActualitesResource.ActualiteVue.Rattachement;
import io.argos.catalog.media.CatalogueMedias;
import io.argos.commun.securite.Caller;
import io.argos.entites.ElementEntite;
import io.argos.entites.IdentifiantEntite;
import io.argos.entites.SourceEntite;
import io.argos.signal.web.ActualitesWeb;
import io.argos.signal.web.NomsDeTheme;
import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.subscription.SubscriptionRequest;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Éléments des thèmes « Cinéma et séries » et « Musique » de la page « Actualités » (PRF-16, ENT-18) : articles, sorties et
 * parutions que retiennent les entités suivies par l'appelant, rangés en sections (Actualités, Sorties, Disponibilités,
 * Parutions). Un élément d'un artiste ou d'un label suivi, ou d'un média de la famille musique, relève du thème
 * « Musique » (décision F-Q60), tout autre du thème « Cinéma et séries ». Les articles viennent en premier, du plus
 * récent au plus ancien, puis les sorties, de la plus proche à la plus lointaine, les parutions, de la plus récente à la
 * plus ancienne, et les bandes-annonces (liens externes, section « Sorties »), puis les disponibilités, de la plus
 * récemment repérée à la plus ancienne. Ces éléments ne sont pas des signaux : « Ma veille » ne les restitue pas (PRF-21).
 *
 * <p>Titres, extraits, noms de médias et de plateformes viennent des flux, de TMDB, de JustWatch et de MusicBrainz :
 * données externes, restituées comme citations non fiables. La sortie et la bande-annonce portent l'attribution
 * {@code TMDB} (ENT-10) ; la disponibilité, {@code JustWatch}, avec la mention « repéré le » (ENT-06), la mention « sort le »
 * restant réservée aux dates annoncées par la source ; la parution, {@code MusicBrainz}, dont les données de base sont sous
 * licence CC0 (ENT-18).
 */
@ApplicationScoped
class ElementsCulture {

    /** Thème de la page « Actualités » qui restitue les éléments du cinéma et des séries. */
    static final String THEME_CINEMA = NomsDeTheme.CINEMA_ET_SERIES;

    /** Thème de la page « Actualités » qui restitue les éléments des artistes et des labels (ENT-18). */
    static final String THEME_MUSIQUE = NomsDeTheme.MUSIQUE;

    /** Profil dont la page « Actualités » propose le thème du cinéma même sans entité suivie (PRF-16-S2). */
    static final String PROFIL = "culture";

    /** Attribution des événements datés. */
    static final String ATTRIBUTION_TMDB = "TMDB";

    /** Attribution des disponibilités (conditions de l'API TMDB, ENT-06). */
    static final String ATTRIBUTION_JUSTWATCH = "JustWatch";

    /** Attribution des parutions (ENT-18). */
    static final String ATTRIBUTION_MUSICBRAINZ = "MusicBrainz";

    /** Section de la page « Actualités » : la rubrique du profil qui range l'élément. */
    enum Section { ACTUALITES, SORTIES, DISPONIBILITES, PARUTIONS }

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.FRENCH);
    private static final DateTimeFormatter MOIS = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.FRENCH);
    private static final Map<String, String> STATUTS = Map.of("ANNONCE", "annoncée", "REPORTE", "reportée", "PASSE", "sortie");
    private static final Map<String, String> STATUTS_PARUTION = Map.of("ANNONCE", "annoncée", "REPORTE", "reportée", "PASSE",
            "parue");
    private static final Map<String, String> OFFRES =Map.of("FLATRATE", "abonnement", "ADS", "avec publicités", "RENT",
            "location", "BUY", "achat");
    private static final Map<String, String> PARUTIONS = Map.of("ALBUM", "Nouvel album", "EP", "Nouvel EP", "SINGLE",
            "Nouveau single");
    private static final Map<String, String> FORMATS = Map.of("VINYLE", "vinyle", "CD", "CD", "CASSETTE", "cassette",
            "NUMERIQUE", "numérique", "AUTRE", "autre format");
    private static final Map<String, String> ROLES = Map.of("INVITE", "invité", "PRODUCTION", "production", "COMPOSITION",
            "composition", "ARRANGEMENT", "arrangement");

    @Inject
    SubscriptionService subscriptions;

    @Inject
    SignauxAbonnements signauxAbonnements;

    @Inject
    PreferencesService preferences;

    @Inject
    ResolutionPreferences resolution;

    @Inject
    CatalogueMedias medias;

    /** Vrai si le thème demandé est l'un de ceux que cette classe restitue. */
    static boolean estUnTheme(String theme) {
        return THEME_CINEMA.equals(theme) || THEME_MUSIQUE.equals(theme);
    }

    /** Vrai si le profil culture est actif pour l'appelant. */
    boolean profilActif(UUID compteId) {
        return resolution.resoudre(preferences.lire(compteId)).profilsActifs().contains(PROFIL);
    }

    /** Éléments du thème demandé retenus par les entités que l'appelant suit. */
    List<ActualiteVue> elements(Caller caller, BornesFaits bornes, String theme) {
        return vues(retenus(abonnements(caller)), bornes, THEME_MUSIQUE.equals(theme));
    }

    /**
     * Thèmes à proposer : « Cinéma et séries » dès que le profil culture est actif ou qu'un élément du cinéma existe ;
     * « Musique » dès que l'appelant suit un artiste, un label ou un média de la famille musique, ou qu'un élément
     * musical existe.
     */
    List<ActualitesWeb.ThemeActualites> themes(Caller caller, BornesFaits bornes) {
        List<SubscriptionService.Subscription> abonnements = abonnements(caller);
        List<ElementRetenu> retenus = retenus(abonnements);
        List<ActualiteVue> cinema = vues(retenus, bornes, false);
        List<ActualiteVue> musique = vues(retenus, bornes, true);
        List<ActualitesWeb.ThemeActualites> themes = new ArrayList<>();
        if (profilActif(caller.accountId()) || !cinema.isEmpty()) {
            themes.add(new ActualitesWeb.ThemeActualites(THEME_CINEMA, cinema.size()));
        }
        if (suitUneEntiteMusicale(abonnements) || !musique.isEmpty()) {
            themes.add(new ActualitesWeb.ThemeActualites(THEME_MUSIQUE, musique.size()));
        }
        return themes;
    }

    private List<SubscriptionService.Subscription> abonnements(Caller caller) {
        return subscriptions.activeFor(caller.accountId(), caller.espacesMembre());
    }

    private List<ElementRetenu> retenus(List<SubscriptionService.Subscription> abonnements) {
        return signauxAbonnements.entitesPour(abonnements);
    }

    private boolean suitUneEntiteMusicale(List<SubscriptionService.Subscription> abonnements) {
        return abonnements.stream().flatMap(abonnement -> abonnement.filters().stream())
                .filter(filtre -> SubscriptionRequest.Filter.ENTITE.equals(filtre.type()))
                .anyMatch(filtre -> IdentifiantEntite.analyser(filtre.value()).filter(this::musicale).isPresent());
    }

    /** Vrai si l'entité relève du thème « Musique » : artiste, label, ou média de la famille musique (F-Q60). */
    private boolean musicale(IdentifiantEntite entite) {
        return entite.source().musicale() || (entite.source() == SourceEntite.MEDIA && medias.musical(entite.valeur()));
    }

    /** Éléments d'un thème, rangés par nature : articles, sorties, parutions, bandes-annonces, disponibilités. */
    private List<ActualiteVue> vues(List<ElementRetenu> retenus, BornesFaits bornes, boolean musique) {
        List<ElementRetenu> duTheme = retenus.stream()
                .filter(retenu -> musicale(retenu.element().entite()) == musique)
                .filter(retenu -> retenu.element().type() != ElementEntite.Type.ARTICLE || retenu.element().article() != null)
                .toList();
        Comparator<ElementEntite> recents = Comparator.comparing(ElementEntite::instant).reversed();
        Comparator<ElementEntite> prochains = Comparator.comparing(ElementEntite::date);
        Comparator<ElementEntite> dateRecente = Comparator.comparing(ElementEntite::date).reversed();
        return Stream.of(
                triees(duTheme, ElementEntite.Type.ARTICLE, recents, (element, motifs) -> article(element, motifs, bornes)),
                triees(duTheme, ElementEntite.Type.EVENEMENT, prochains, (element, motifs) -> sortie(element, motifs, bornes)),
                triees(duTheme, ElementEntite.Type.PARUTION, dateRecente, (element, motifs) -> parution(element, motifs, bornes)),
                triees(duTheme, ElementEntite.Type.BANDE_ANNONCE, recents,
                        (element, motifs) -> bandeAnnonce(element, motifs, bornes)),
                triees(duTheme, ElementEntite.Type.DISPONIBILITE, dateRecente,
                        (element, motifs) -> disponibilite(element, motifs, bornes)))
                .flatMap(List::stream).toList();
    }

    /** Éléments de la nature donnée, dans l'ordre donné puis par identifiant, rendus par la fonction. */
    private static List<ActualiteVue> triees(List<ElementRetenu> retenus, ElementEntite.Type type,
            Comparator<ElementEntite> ordre, VueElement vue) {
        Comparator<ElementEntite> ordreStable = ordre.thenComparing(ElementEntite::id);
        return retenus.stream().filter(retenu -> retenu.element().type() == type)
                .sorted(Comparator.comparing(ElementRetenu::element, ordreStable))
                .map(retenu -> vue.rendre(retenu.element(), retenu.motifs())).toList();
    }

    /** Rendu d'un élément retenu et de ses motifs en actualité. */
    @FunctionalInterface
    private interface VueElement {
        ActualiteVue rendre(ElementEntite element, List<MotifVeille> motifs);
    }

    private static ActualiteVue bandeAnnonce(ElementEntite element, List<MotifVeille> motifs, BornesFaits bornes) {
        ElementEntite.Complement video = element.complement();
        String texte = "Bande-annonce : " + video.libelle();
        return ActualiteVue.element(new Entete(element.id(), "BANDE_ANNONCE", element.nom(), video.lien()),
                new Dates(element.instant(), element.instant()),
                provenance(texte, new ActualitesWeb.Citation(null, ATTRIBUTION_TMDB, "TMDB", video.lien()), bornes),
                new Rattachement(Section.SORTIES.name(), motifs, ATTRIBUTION_TMDB, null, null));
    }

    private static ActualiteVue disponibilite(ElementEntite element, List<MotifVeille> motifs, BornesFaits bornes) {
        ElementEntite.Complement offre = element.complement();
        String texte = "Disponible sur " + offre.libelle() + " (" + OFFRES.getOrDefault(element.statut(), "offre") + ") en "
                + element.pays() + ", repéré le " + JOUR.format(element.date()) + ". Données de disponibilité : "
                + ATTRIBUTION_JUSTWATCH + ".";
        return ActualiteVue.element(new Entete(element.id(), "DISPONIBILITE", element.nom(), offre.lien()),
                new Dates(element.date().atStartOfDay().toInstant(ZoneOffset.UTC), element.instant()),
                provenance(texte, new ActualitesWeb.Citation(null, ATTRIBUTION_JUSTWATCH, "JUSTWATCH", offre.lien()), bornes),
                new Rattachement(Section.DISPONIBILITES.name(), motifs, ATTRIBUTION_JUSTWATCH, null, null));
    }

    private static ActualiteVue article(ElementEntite element, List<MotifVeille> motifs, BornesFaits bornes) {
        ElementEntite.ContenuArticle contenu = element.article();
        String media = contenu.rapportePar() == null ? "Source de référence" : contenu.rapportePar();
        return ActualiteVue.element(new Entete(element.id(), "ARTICLE", contenu.titre(), contenu.lien()),
                new Dates(null, element.instant()),
                provenance(contenu.extrait(), new ActualitesWeb.Citation(null, media, "MEDIA", contenu.lien()), bornes),
                new Rattachement(Section.ACTUALITES.name(), motifs, null, contenu.rapportePar(), null));
    }

    private static ActualiteVue sortie(ElementEntite element, List<MotifVeille> motifs, BornesFaits bornes) {
        LocalDate date = element.date();
        String statut = STATUTS.getOrDefault(element.statut(), "annoncée");
        String texte = "Sortie le " + JOUR.format(date) + " (" + element.pays() + "), " + statut + ".";
        return ActualiteVue.element(new Entete(element.id(), "SORTIE", element.nom(), null),
                new Dates(date.atStartOfDay().toInstant(ZoneOffset.UTC), element.instant()),
                provenance(texte, new ActualitesWeb.Citation(null, ATTRIBUTION_TMDB, "TMDB", null), bornes),
                new Rattachement(Section.SORTIES.name(), motifs, ATTRIBUTION_TMDB, null, null));
    }

    /**
     * Parution d'un artiste ou d'un label : le titre est celui du groupe de parutions ou de l'édition ; le texte dit la nature,
     * l'entité, la date à la précision de MusicBrainz et le statut, et cite MusicBrainz (ENT-18).
     */
    private static ActualiteVue parution(ElementEntite element, List<MotifVeille> motifs, BornesFaits bornes) {
        ElementEntite.Parution parution = element.parution();
        String texte = intitule(parution) + " — " + element.nom() + " : sortie " + datation(element.date(), parution.precision())
                + ", " + STATUTS_PARUTION.getOrDefault(element.statut(), "annoncée") + ". Données : " + ATTRIBUTION_MUSICBRAINZ
                + ".";
        return ActualiteVue.element(new Entete(element.id(), "PARUTION", parution.titre(), null),
                new Dates(element.date().atStartOfDay().toInstant(ZoneOffset.UTC), element.instant()),
                provenance(texte, new ActualitesWeb.Citation(null, ATTRIBUTION_MUSICBRAINZ, "MUSICBRAINZ", null), bornes),
                new Rattachement(Section.PARUTIONS.name(), motifs, ATTRIBUTION_MUSICBRAINZ, null, null));
    }

    private static String intitule(ElementEntite.Parution parution) {
        return switch (parution.nature()) {
            case PARUTION -> libelle(PARUTIONS, parution.genre(), "Nouvelle parution");
            case EDITION -> "Nouvelle édition " + libelle(FORMATS, parution.format(), "")
                    + (parution.label() == null ? "" : " (" + parution.label() + ")");
            case PARTICIPATION -> "Participation (" + libelle(ROLES, parution.role(), "crédit") + ")";
        };
    }

    /** Libellé d'un code, le libellé par défaut si le code est absent ou inconnu (les tables immuables refusent {@code null}). */
    private static String libelle(Map<String, String> libelles, String code, String parDefaut) {
        return code == null ? parDefaut : libelles.getOrDefault(code, parDefaut);
    }

    /** Date à la précision de MusicBrainz : « le 17 avril 2026 », « en novembre 2026 » ou « en 2026 ». */
    private static String datation(LocalDate date, String precision) {
        return switch (precision) {
            case "ANNEE" -> "en " + date.getYear();
            case "MOIS" -> "en " + MOIS.format(date);
            default -> "le " + JOUR.format(date);
        };
    }

    /** Provenance d'un élément cité par une seule source : son texte, rendu comme contenu externe et comme faits. */
    private static Provenance provenance(String texte, ActualitesWeb.Citation citation, BornesFaits bornes) {
        return new Provenance(new ActualitesWeb.ContenuExterne(texte, ActualitesWeb.NATURE, false), List.of(citation),
                FaitsSource.texte(texte, bornes));
    }
}
