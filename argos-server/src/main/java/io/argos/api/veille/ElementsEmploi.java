package io.argos.api.veille;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.api.MotifVeille;
import io.argos.api.SuiviDesBarometres;
import io.argos.api.preference.ResolutionPreferences;
import io.argos.api.veille.ActualitesResource.ActualiteVue;
import io.argos.api.veille.MarcheVue.IndicateurVue;
import io.argos.api.veille.MarcheVue.ValeurVue;
import io.argos.catalog.territoire.CatalogueTerritoires;
import io.argos.catalog.territoire.Territoire;
import io.argos.commun.securite.Caller;
import io.argos.emploi.IdentifiantBarometre;
import io.argos.emploi.IndicateursMarche;
import io.argos.emploi.ReferentielMetiers;
import io.argos.signal.web.ActualitesWeb;
import io.argos.workspace.preference.PreferencesService;

/**
 * Éléments du thème « Emploi » de la page « Actualités » (EMP-01, EMP-05, EMP-06) : un élément par baromètre que l'appelant
 * suit, rangé dans la section « Marché du travail ». L'élément porte la dernière valeur de chaque indicateur publié par France
 * Travail, la valeur de la période précédente de même durée, la période, la date de publication, l'unité d'un salaire et la
 * mention « France Travail » ; son identifiant change à chaque nouvelle publication. Un couple sans publication dit « Aucune
 * donnée publiée pour ce territoire », jamais un zéro. Ces éléments ne sont pas des signaux : « Ma veille » ne les restitue pas
 * (PRF-21), ni les courriels, digests et notifications du poste (EMP-08), et ne sont lus qu'avec le compte de l'appelant.
 *
 * <p>Les valeurs viennent de l'API de France Travail : données externes, restituées comme citations non fiables.
 */
@ApplicationScoped
class ElementsEmploi {

    /** Thème de la page « Actualités » qui restitue les baromètres suivis. */
    static final String THEME_EMPLOI = "Emploi";

    /** Profil dont la page « Actualités » propose le thème même sans baromètre suivi. */
    static final String PROFIL = "emploi";

    /** Section de la page « Actualités » : la rubrique « Marché du travail » du profil. */
    static final String SECTION = "MARCHE";

    /** Source de l'information à attribuer. */
    static final String ATTRIBUTION = "France Travail";

    private static final String TEXTE_SANS_DONNEE = "Aucune donnée publiée pour ce territoire.";
    private static final String TYPE_ELEMENT = "BAROMETRE";
    private static final int MOIS_TRIMESTRE = 3;
    private static final int MOIS_ANNEE = 12;
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.FRENCH);
    private static final DateTimeFormatter MOIS = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.FRENCH);
    private static final Map<String, String> LIBELLES = Map.of("DEMANDEURS_INSCRITS", "Demandeurs d'emploi inscrits",
            "NOUVEAUX_DEMANDEURS", "Nouveaux demandeurs d'emploi", "OFFRES_ENREGISTREES", "Offres d'emploi enregistrées",
            "EMBAUCHES", "Embauches", "DYNAMIQUE_EMPLOI", "Dynamique de l'emploi", "DIFFICULTES_RECRUTEMENT",
            "Difficultés de recrutement", "SALAIRE_PROPOSE", "Salaire proposé");
    private static final Map<String, String> UNITES = Map.of("BRUT_ANNUEL", "brut annuel", "BRUT_MENSUEL", "brut mensuel",
            "BRUT_HORAIRE", "brut horaire");

    @Inject
    SuiviDesBarometres suivis;

    @Inject
    IndicateursMarche indicateurs;

    @Inject
    ReferentielMetiers metiers;

    @Inject
    CatalogueTerritoires territoires;

    @Inject
    PreferencesService preferences;

    @Inject
    ResolutionPreferences resolution;

    /** Vrai si le thème demandé est celui que cette classe restitue. */
    static boolean estUnTheme(String theme) {
        return THEME_EMPLOI.equals(theme);
    }

    /**
     * Éléments des baromètres dont l'appelant a un suivi actif (un suivi suspendu n'en donne pas, EMP-03-S6) : ceux qui
     * ont des publications d'abord, du plus récent au plus ancien.
     */
    List<ActualiteVue> elements(Caller caller, BornesFaits bornes) {
        List<SuiviDesBarometres.BarometreSuivi> suivis = this.suivis.barometresActifs(caller);
        List<IndicateursMarche.Barometre> lus = indicateurs.lire(suivis.stream().map(SuiviDesBarometres.BarometreSuivi::identifiant)
                .toList());
        Map<String, String> intitules = metiers.intitules(suivis.stream().map(suivi -> suivi.identifiant().codeRome())
                .distinct().toList());
        return IntStream.range(0, suivis.size())
                .mapToObj(rang -> vue(suivis.get(rang), lus.get(rang), intitules, bornes))
                .sorted(Comparator.comparing((Element element) -> element.recent() == null).thenComparing(Element::recent,
                        Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(element -> element.vue().titre()))
                .map(Element::vue).toList();
    }

    /**
     * Thème « Emploi » : proposé dès que le profil est actif ou qu'un baromètre a un suivi actif, avec le nombre de ses
     * éléments.
     */
    Optional<ActualitesWeb.ThemeActualites> theme(Caller caller) {
        int nombre = suivis.barometresActifs(caller).size();
        if (nombre == 0 && !profilActif(caller.accountId())) {
            return Optional.empty();
        }
        return Optional.of(new ActualitesWeb.ThemeActualites(THEME_EMPLOI, nombre));
    }

    private boolean profilActif(UUID compteId) {
        return resolution.resoudre(preferences.lire(compteId)).profilsActifs().contains(PROFIL);
    }

    /** Élément rendu et date de sa dernière publication, qui sert à l'ordre. */
    private record Element(ActualiteVue vue, LocalDate recent) {
    }

    private Element vue(SuiviDesBarometres.BarometreSuivi suivi, IndicateursMarche.Barometre publies, Map<String, String> intitules,
            BornesFaits bornes) {
        IdentifiantBarometre identifiant = suivi.identifiant();
        String intitule = intitules.getOrDefault(identifiant.codeRome(), identifiant.codeRome());
        String territoire = territoires.trouver(identifiant.territoire()).map(Territoire::libelle).orElse(identifiant.territoire());
        List<IndicateurVue> vues = publies.indicateurs().stream().map(ElementsEmploi::indicateur).toList();
        LocalDate recent = publies.indicateurs().stream().map(indicateur -> indicateur.derniere().fin())
                .max(Comparator.naturalOrder()).orElse(null);
        LocalDate publieLe = publies.indicateurs().stream().map(indicateur -> indicateur.derniere().publieLe())
                .filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(recent);
        String texte = vues.isEmpty() ? TEXTE_SANS_DONNEE : texte(vues);
        ActualitesWeb.ContenuExterne contenu = new ActualitesWeb.ContenuExterne(texte, ActualitesWeb.NATURE, false);
        String titre = intitule + " : " + territoire;
        MarcheVue marche = new MarcheVue(identifiant.codeRome(), intitule, identifiant.territoire(), territoire, vues.isEmpty(),
                vues);
        ActualiteVue vue = ActualiteVue.element(new ActualiteVue.Entete(identifiantElement(identifiant, recent), TYPE_ELEMENT, titre, null),
                new ActualiteVue.Dates(publieLe == null ? null : publieLe.atStartOfDay().toInstant(ZoneOffset.UTC), null),
                new ActualiteVue.Provenance(contenu, List.of(new ActualitesWeb.Citation(null, ATTRIBUTION, "FRANCE_TRAVAIL", null)),
                        FaitsSource.texte(texte, bornes)),
                new ActualiteVue.Rattachement(SECTION, List.of(MotifVeille.abonnement(suivi.abonnementId(), "Baromètre : " + titre)),
                        ATTRIBUTION, null, marche));
        return new Element(vue, recent);
    }

    /**
     * Une ligne par indicateur. La période de la dernière valeur s'écrit une fois en tête quand elle est commune à tous les
     * indicateurs, sinon à la fin de chaque ligne.
     */
    private static String texte(List<IndicateurVue> vues) {
        List<String> periodes = vues.stream().map(vue -> vue.derniere().periode()).distinct().toList();
        if (periodes.size() == 1) {
            return Stream.concat(Stream.of("Période : " + periodes.get(0)), vues.stream().map(ElementsEmploi::ligne))
                    .collect(Collectors.joining("\n"));
        }
        return vues.stream().map(vue -> ligne(vue) + " — " + vue.derniere().periode()).collect(Collectors.joining("\n"));
    }

    /** Identifiant stable d'un baromètre à une publication : il change quand une publication plus récente arrive. */
    private static UUID identifiantElement(IdentifiantBarometre identifiant, LocalDate recent) {
        return UUID.nameUUIDFromBytes((identifiant.texte() + "|" + recent).getBytes(StandardCharsets.UTF_8));
    }

    private static IndicateurVue indicateur(IndicateursMarche.Indicateur indicateur) {
        return new IndicateurVue(indicateur.indicateur(), LIBELLES.getOrDefault(indicateur.indicateur(), indicateur.indicateur()),
                valeur(indicateur.derniere()), indicateur.precedente() == null ? null : valeur(indicateur.precedente()));
    }

    private static ValeurVue valeur(IndicateursMarche.Valeur valeur) {
        return new ValeurVue(valeur.nombre(), valeur.texte(), valeur.unite(), valeur.unite() == null ? null
                : UNITES.getOrDefault(valeur.unite(), valeur.unite()), periode(valeur.debut(), valeur.fin(), true),
                valeur.debut(), valeur.fin(), valeur.publieLe());
    }

    /** « 3e trimestre 2026 », « septembre 2026 », « 2026 » ou « du 1 avril 2026 au 15 mai 2026 ». */
    static String periode(LocalDate debut, LocalDate fin, boolean avecAnnee) {
        Period duree = Period.between(debut, fin.plusDays(1)).normalized();
        boolean alignee = duree.getDays() == 0 && debut.getDayOfMonth() == 1;
        Optional<String> civile = alignee ? periodeCivile(debut, duree.toTotalMonths(), avecAnnee) : Optional.empty();
        return civile.orElseGet(() -> "du " + JOUR.format(debut) + " au " + JOUR.format(fin));
    }

    /** Trimestre, mois ou année civils qui commencent le 1er jour du mois de {@code debut} et durent {@code mois} mois. */
    private static Optional<String> periodeCivile(LocalDate debut, long mois, boolean avecAnnee) {
        int moisDepuisJanvier = debut.getMonthValue() - 1;
        if (mois == MOIS_TRIMESTRE && moisDepuisJanvier % MOIS_TRIMESTRE == 0) {
            int rang = moisDepuisJanvier / MOIS_TRIMESTRE + 1;
            String annee = avecAnnee ? " " + debut.getYear() : "";
            return Optional.of((rang == 1 ? "1er" : rang + "e") + " trimestre" + annee);
        }
        if (mois == 1) {
            return Optional.of(avecAnnee ? MOIS.format(debut) : debut.getMonth().getDisplayName(TextStyle.FULL, Locale.FRENCH));
        }
        if (mois == MOIS_ANNEE && moisDepuisJanvier == 0) {
            return Optional.of(String.valueOf(debut.getYear()));
        }
        return Optional.empty();
    }

    /**
     * « Difficultés de recrutement : très fortes (2e trimestre : fortes) » ; l'année de la période précédente n'est dite que
     * si elle diffère de celle de la dernière.
     */
    private static String ligne(IndicateurVue indicateur) {
        StringBuilder ligne = new StringBuilder(indicateur.libelle()).append(" : ").append(affiche(indicateur.derniere()));
        ValeurVue precedente = indicateur.precedente();
        if (precedente != null) {
            boolean autreAnnee = precedente.debut().getYear() != indicateur.derniere().debut().getYear();
            ligne.append(" (").append(periode(precedente.debut(), precedente.fin(), autreAnnee)).append(" : ")
                    .append(affiche(precedente)).append(')');
        }
        return ligne.toString();
    }

    private static String affiche(ValeurVue valeur) {
        String brute = valeur.texte() != null ? valeur.texte()
                : valeur.nombre().stripTrailingZeros().toPlainString().replace('.', ',');
        return valeur.uniteLibelle() == null ? brute : brute + " (" + valeur.uniteLibelle() + ")";
    }
}
