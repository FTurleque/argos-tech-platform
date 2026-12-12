package io.argos.api.veille;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.api.MotifVeille;
import io.argos.api.veille.VeilleProfilsResource.EcheanceVue;
import io.argos.api.veille.VeilleProfilsResource.ElementVue;
import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.catalog.sujet.FicheSujet;
import io.argos.horloge.LectureHeure;
import io.argos.releaseradar.CalendrierSorties;
import io.argos.releaseradar.CyclesDeVie;
import io.argos.workspace.subscription.SubscriptionRequest;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Sorties, correctifs et fins de support des produits des sujets suivis (PRF-15, SUJ-11), restitués par « Ma veille »
 * dans les rubriques {@code versions} et {@code fins-de-support} du profil {@code developpeur}.
 *
 * <p>Les sujets suivis sont ceux que désigne un filtre {@code SUJET} d'un abonnement actif de l'appelant, personnel ou
 * d'équipe ({@link SubscriptionService#activeFor}, qui exclut les abonnements facultatifs auxquels il a renoncé). Les
 * produits sont lus dans la fiche courante de chaque sujet ; un sujet absent du catalogue n'en désigne aucun (SUJ-08).
 * Chaque échéance nomme son produit et n'est rattachée qu'aux sujets dont la fiche le contient (SUJ-11). Les cycles sont
 * ceux de la copie locale d'endoflife.date, publique : aucun droit n'est tiré d'un sujet (ABO-05).
 *
 * <p>La fenêtre de restitution va de {@value CalendrierSorties#HORIZON_COURT_JOURS} jours avant à
 * {@value CalendrierSorties#HORIZON_COURT_JOURS} jours après la date du jour ([QUESTION] Q-7 de
 * {@code suivre-des-sujets}). Deux lectures au plus : les échéances et l'état de fraîcheur des produits, quel que soit
 * le nombre de sujets suivis. Le texte d'une échéance, venu d'une source externe, n'est pas fiable : il est rendu comme
 * texte.
 */
@ApplicationScoped
class EcheancesDesSujets {

    /** Type des éléments restitués pour l'échéance d'un produit. */
    static final String TYPE = "ECHEANCE_PRODUIT";
    /** Catégorie de sources des sorties et correctifs (manifestes, {@code categoriesSources}). */
    static final String CATEGORIE_VERSIONS = "versions";
    /** Catégorie de sources des fins de support (manifestes, {@code categoriesSources}). */
    static final String CATEGORIE_FINS_DE_SUPPORT = "fins-de-support";

    /** Catégories de sources des échéances. */
    static final Set<String> CATEGORIES = Set.of(CATEGORIE_VERSIONS, CATEGORIE_FINS_DE_SUPPORT);

    private static final String FILTRE_SUJET = SubscriptionRequest.Filter.SUJET;
    private static final String PORTEE_PERSONNELLE = "PERSONAL";

    @Inject
    CatalogueSujets sujets;

    @Inject
    CalendrierSorties calendrier;

    @Inject
    CyclesDeVie cycles;

    @Inject
    Clock horloge;

    /** Candidats à l'union et fraîcheur des produits dont ils viennent. */
    record Echeances(List<UnionProfils.CandidatAbonnement<ElementVue>> candidats, List<CyclesDeVie.EtatProduit> etats) {

        static final Echeances AUCUNE = new Echeances(List.of(), List.of());
    }

    /** Sujet suivi : sa fiche courante et les abonnements personnels de l'appelant qui le désignent. */
    private record SujetSuivi(FicheSujet fiche, Set<UUID> abonnementsPersonnels) {
    }

    /**
     * Échéances des produits des sujets que désignent les abonnements actifs donnés, sur la fenêtre de restitution.
     *
     * @param abonnements abonnements actifs qui s'appliquent à l'appelant, personnels et d'équipe
     * @param compteId    compte de l'appelant, propriétaire de ses abonnements personnels
     */
    Echeances pour(List<SubscriptionService.Subscription> abonnements, UUID compteId) {
        Map<String, SujetSuivi> suivis = sujetsSuivis(abonnements, compteId);
        List<String> produits = suivis.values().stream()
                .flatMap(suivi -> suivi.fiche().criteres().produitsCalendrier().stream()).distinct().sorted().toList();
        if (produits.isEmpty()) {
            return Echeances.AUCUNE;
        }
        LocalDate aujourdhui = LectureHeure.jour(horloge);
        List<UnionProfils.CandidatAbonnement<ElementVue>> candidats = new ArrayList<>();
        for (CalendrierSorties.EcheanceProduit echeance : calendrier.echeancesProduits(produits,
                aujourdhui.minusDays(CalendrierSorties.HORIZON_COURT_JOURS),
                aujourdhui.plusDays(CalendrierSorties.HORIZON_COURT_JOURS))) {
            candidats.add(candidat(echeance, suivis));
        }
        return new Echeances(candidats, etatsDesProduits(produits));
    }

    /**
     * État de fraîcheur de chaque produit demandé, dans l'ordre donné. Un produit que la synchronisation n'a jamais
     * enregistré (fiche récente) reçoit l'état {@value CyclesDeVie#JAMAIS_SYNCHRONISE}, sans échéance.
     */
    private List<CyclesDeVie.EtatProduit> etatsDesProduits(List<String> produits) {
        Map<String, CyclesDeVie.EtatProduit> connus = new LinkedHashMap<>();
        cycles.etats(produits).forEach(etat -> connus.put(etat.produit(), etat));
        return produits.stream().map(produit -> connus.getOrDefault(produit, CyclesDeVie.EtatProduit.jamaisSynchronise(produit)))
                .toList();
    }

    /** Sujets publiés que désignent les filtres {@code SUJET} des abonnements, dans l'ordre des abonnements. */
    private Map<String, SujetSuivi> sujetsSuivis(List<SubscriptionService.Subscription> abonnements, UUID compteId) {
        Map<String, SujetSuivi> suivis = new LinkedHashMap<>();
        for (SubscriptionService.Subscription abonnement : abonnements) {
            boolean personnel = PORTEE_PERSONNELLE.equals(abonnement.scope()) && compteId.equals(abonnement.ownerUserId());
            valeursSujet(abonnement).stream().map(sujets::trouver).flatMap(Optional::stream)
                    .forEach(fiche -> suivre(suivis, fiche, personnel ? abonnement.id() : null));
        }
        return suivis;
    }

    /** Valeurs des filtres {@code SUJET} d'un abonnement. */
    private static List<String> valeursSujet(SubscriptionService.Subscription abonnement) {
        return abonnement.filters().stream().filter(filtre -> FILTRE_SUJET.equals(filtre.type()))
                .map(SubscriptionRequest.Filter::value).toList();
    }

    /** Note le sujet comme suivi ; l'abonnement n'est retenu que s'il est personnel (absent sinon). */
    private static void suivre(Map<String, SujetSuivi> suivis, FicheSujet fiche, UUID abonnementPersonnel) {
        SujetSuivi suivi = suivis.computeIfAbsent(fiche.identifiant(),
                identifiant -> new SujetSuivi(fiche, new LinkedHashSet<>()));
        if (abonnementPersonnel != null) {
            suivi.abonnementsPersonnels().add(abonnementPersonnel);
        }
    }

    /** Candidat d'une échéance, rattaché aux seuls sujets suivis dont la fiche contient son produit (SUJ-11). */
    private static UnionProfils.CandidatAbonnement<ElementVue> candidat(CalendrierSorties.EcheanceProduit echeance,
            Map<String, SujetSuivi> suivis) {
        List<MotifVeille> motifs = new ArrayList<>();
        Set<UUID> abonnements = new LinkedHashSet<>();
        for (SujetSuivi suivi : suivis.values()) {
            if (suivi.fiche().criteres().produitsCalendrier().contains(echeance.produit())) {
                motifs.add(MotifVeille.sujet(suivi.fiche().identifiant(), suivi.fiche().libelle()));
                abonnements.addAll(suivi.abonnementsPersonnels());
            }
        }
        ElementVue element = element(echeance);
        return new UnionProfils.CandidatAbonnement<>(new UnionProfils.Candidat<>(TYPE + ":" + element.id(),
                Set.of(categorie(echeance.nature())), false, element), abonnements, motifs);
    }

    private static String categorie(CalendrierSorties.Nature nature) {
        return switch (nature) {
            case SORTIE, CORRECTIF -> CATEGORIE_VERSIONS;
            case FIN_DE_SUPPORT -> CATEGORIE_FINS_DE_SUPPORT;
        };
    }

    /** Élément de veille d'une échéance : produit et branche en titre, note de la source en résumé. */
    private static ElementVue element(CalendrierSorties.EcheanceProduit echeance) {
        UUID id = UUID.nameUUIDFromBytes((echeance.produit() + "|" + echeance.version() + "|" + echeance.nature())
                .getBytes(StandardCharsets.UTF_8));
        return new ElementVue(TYPE, id, echeance.source(), echeance.produit(), echeance.produit() + " " + echeance.version(),
                echeance.note(), null, echeance.date().atStartOfDay(ZoneOffset.UTC).toInstant(), echeance.date(), null,
                List.of(), List.of(), List.of(), null, List.of(), List.of(), List.of(), null, null, null,
                new EcheanceVue(echeance.produit(), echeance.version(), echeance.nature().name()));
    }
}
