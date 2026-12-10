package io.argos.api;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.catalog.sujet.CriteresSujet;
import io.argos.catalog.sujet.FicheSujet;
import io.argos.catalog.sujet.RegleSelection;
import io.argos.commun.securite.Caller;
import io.argos.entites.ElementEntite;
import io.argos.impact.ImpactsDUnProjet;
import io.argos.signal.SignalQueries;
import io.argos.workspace.subscription.SubscriptionRequest;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Signaux publics retenus par des abonnements de veille (DF-ABO-2), partagés par la restitution des
 * abonnements ({@code GET /api/v1/me/watch}) et par la veille par profils ({@code GET /api/v1/me/veille},
 * décision Q-3 de {@code profils-veille}).
 *
 * <p>Un critère désigne ce qui intéresse l'utilisateur, jamais ce qu'il a le droit de voir (ABO-05) : les
 * critères {@code TECHNOLOGY}, {@code PACKAGE} et {@code SOURCE} choisissent des signaux publics ; un critère
 * {@code PROJECT} ne retient que les signaux qui impactent ce projet s'il appartient à un espace de
 * l'appelant (lecture sous la RLS). Les critères {@code VENDOR}, {@code THEME}, {@code DOMAIN} et
 * {@code SEVERITY} ne sont pas interprétés ici. Aucun impact n'est restitué par cette classe : l'appelant
 * lit lui-même les impacts de son périmètre.
 *
 * <p>Un critère {@code SUJET} est déplié, à chaque restitution, en technologies, paquets et sources de la fiche
 * courante du sujet (ABO-10) ; quand la fiche déclare une règle de sélection, les signaux venus de ses sources sont
 * triés par cette règle (SUJ-09). Un sujet absent du catalogue ne retient rien (SUJ-08, ABO-10-S4). Chaque signal
 * est restitué une fois, avec ses motifs : les sujets qui l'ont retenu et les abonnements dont un autre filtre l'a
 * retenu (SUJ-10).
 *
 * <p>Un critère {@code ENTITE} est déplié, à chaque restitution, en événements et articles de l'entité suivie qui
 * respectent ses options (ABO-11, {@link DepliageEntites}). Ces éléments ne sont pas des signaux : ils forment une liste
 * à part ({@link Correspondances#entites()}) que {@code GET /api/v1/me/watch} et {@code GET /api/v1/me/veille} ne
 * restituent pas (PRF-21).
 */
@ApplicationScoped
public class SignauxAbonnements {

    private static final Logger LOG = Logger.getLogger(SignauxAbonnements.class);

    private static final String FILTRE_SUJET = SubscriptionRequest.Filter.SUJET;
    private static final String FILTRE_ENTITE = SubscriptionRequest.Filter.ENTITE;

    /** Filtre d'un baromètre de l'emploi : lu par les indicateurs du marché du travail, jamais par les signaux. */
    private static final String FILTRE_BAROMETRE = SubscriptionRequest.Filter.BAROMETRE;

    /** Nombre maximal de signaux lus par abonnement. */
    static final int PAR_ABONNEMENT = 100;

    /**
     * Signaux retenus, dans l'ordre de première correspondance.
     *
     * @param signaux    signaux publics retenus, par identifiant
     * @param retenusPar abonnements qui ont retenu chaque signal, dans l'ordre des abonnements
     * @param motifs     motifs de chaque signal, sans doublon, dans l'ordre de première correspondance (SUJ-10)
     * @param entites    éléments retenus par les filtres {@code ENTITE} (ABO-11), dans l'ordre de première correspondance ;
     *                   ce ne sont pas des signaux : « Ma veille » et {@code GET /api/v1/me/watch} ne les restituent pas
     */
    public record Correspondances(Map<UUID, SignalQueries.SignalView> signaux, Map<UUID, Set<UUID>> retenusPar,
            Map<UUID, List<MotifVeille>> motifs, List<ElementRetenu> entites) {
    }

    /**
     * Élément d'une entité retenu par des abonnements : l'événement ou l'article, les abonnements qui l'ont retenu et
     * ses motifs, sans doublon (ENT-09, SUJ-10).
     *
     * @param element    élément rattaché à une entité
     * @param retenusPar abonnements qui l'ont retenu, dans l'ordre des abonnements
     * @param motifs     entités suivies qui l'ont retenu, dans l'ordre de première correspondance
     */
    public record ElementRetenu(ElementEntite element, Set<UUID> retenusPar, List<MotifVeille> motifs) {
    }

    @Inject
    SignalQueries signals;

    @Inject
    CatalogueSujets sujets;

    @Inject
    ImpactsDUnProjet impactsDuProjet;

    @Inject
    DepliageEntites depliageEntites;

    /** Signaux retenus par les abonnements donnés, pour l'appelant, avec leur résumé. */
    public Correspondances pour(List<SubscriptionService.Subscription> abonnements, Caller caller) {
        return pour(abonnements, caller, SignalQueries.Resume.COMPLET);
    }

    /**
     * Signaux retenus par les abonnements donnés, pour l'appelant, avec ou sans leur résumé : « Ma veille » n'en garde
     * que l'extrait du texte réduit et lit les signaux sans résumé (PRF-07-S4).
     */
    public Correspondances pour(List<SubscriptionService.Subscription> abonnements, Caller caller,
            SignalQueries.Resume resume) {
        Collecte collecte = new Collecte();
        for (SubscriptionService.Subscription abonnement : abonnements) {
            retenirPour(abonnement, caller, resume, collecte);
        }
        return collecte.correspondances();
    }

    /**
     * Éléments des seules entités que désignent les filtres {@code ENTITE} des abonnements donnés, chacun une fois avec ses
     * motifs : ni signaux ni critères d'un autre type ne sont lus (page « Actualités », PRF-16).
     */
    public List<ElementRetenu> entitesPour(List<SubscriptionService.Subscription> abonnements) {
        Collecte collecte = new Collecte();
        for (SubscriptionService.Subscription abonnement : abonnements) {
            for (SubscriptionRequest.Filter filtre : abonnement.filters()) {
                if (FILTRE_ENTITE.equals(filtre.type())) {
                    depliageEntites.deplier(filtre)
                            .forEach(retenu -> collecte.retenirEntite(retenu.element(), abonnement.id(), retenu.motif()));
                }
            }
        }
        return collecte.correspondances().entites();
    }

    /** Signaux retenus par les filtres d'un abonnement. */
    private void retenirPour(SubscriptionService.Subscription abonnement, Caller caller, SignalQueries.Resume resume,
            Collecte collecte) {
        MotifVeille motifAbonnement = MotifVeille.abonnement(abonnement.id(), libelle(abonnement));
        CriteresRecherche criteres = new CriteresRecherche(new HashSet<>(), new HashSet<>(), new HashSet<>());
        for (SubscriptionRequest.Filter filtre : abonnement.filters()) {
            if ("PROJECT".equals(filtre.type())) {
                signals.findAll(signauxDuProjet(filtre.value(), abonnement.id(), caller), resume).values()
                        .forEach(signal -> collecte.retenir(signal, abonnement.id(), motifAbonnement));
            } else if (FILTRE_SUJET.equals(filtre.type())) {
                retenirSujet(filtre.value(), abonnement.id(), resume, collecte);
            } else if (FILTRE_ENTITE.equals(filtre.type())) {
                depliageEntites.deplier(filtre)
                        .forEach(retenu -> collecte.retenirEntite(retenu.element(), abonnement.id(), retenu.motif()));
            } else if (!FILTRE_BAROMETRE.equals(filtre.type())) {
                criteres.ajouter(filtre);
            }
        }
        if (!criteres.vides()) {
            for (SignalQueries.SignalView signal : signals.search(criteres.enCriteres(), PAR_ABONNEMENT, resume)) {
                collecte.retenir(signal, abonnement.id(), motifAbonnement);
            }
        }
    }

    /**
     * Libellé du motif d'un abonnement : ses filtres autres que {@code SUJET} et {@code ENTITE}, qui ont leurs propres
     * motifs, et que {@code BAROMETRE}, qui ne retient aucun signal (EMP-08), sous la forme {@code TYPE=valeur}.
     */
    private static String libelle(SubscriptionService.Subscription abonnement) {
        return abonnement.filters().stream()
                .filter(filtre -> !FILTRE_SUJET.equals(filtre.type()) && !FILTRE_ENTITE.equals(filtre.type())
                        && !FILTRE_BAROMETRE.equals(filtre.type()))
                .map(filtre -> filtre.type() + "=" + filtre.value()).collect(Collectors.joining(", "));
    }

    /** Signaux d'un sujet, d'après sa fiche courante ; un sujet absent du catalogue ne retient rien (SUJ-08). */
    private void retenirSujet(String identifiant, UUID abonnementId, SignalQueries.Resume resume, Collecte collecte) {
        Optional<FicheSujet> fiche = sujets.trouver(identifiant);
        if (fiche.isEmpty()) {
            return;
        }
        MotifVeille motif = MotifVeille.sujet(identifiant, fiche.get().libelle());
        signauxDuSujet(fiche.get(), resume).forEach(signal -> collecte.retenir(signal, abonnementId, motif));
    }

    /**
     * Signaux publics que retiennent les critères de la fiche. Sans règle de sélection, les technologies, paquets et
     * sources forment une seule recherche, comme les filtres correspondants d'un abonnement (ABO-10-S3). Avec une
     * règle, les signaux venus des seules sources de la fiche passent par elle (SUJ-09) ; ceux que retiennent ses
     * technologies et ses paquets sont gardés tels quels. Au plus {@value #PAR_ABONNEMENT} signaux par recherche.
     */
    public List<SignalQueries.SignalView> signauxDuSujet(FicheSujet fiche, SignalQueries.Resume resume) {
        CriteresSujet criteres = fiche.criteres();
        RegleSelection regle = fiche.regleSelection();
        if (regle == null) {
            return rechercher(criteres.technologies(), criteres.paquets(), criteres.sources(), resume);
        }
        Map<UUID, SignalQueries.SignalView> retenus = new LinkedHashMap<>();
        rechercher(criteres.technologies(), criteres.paquets(), List.of(), resume)
                .forEach(signal -> retenus.putIfAbsent(signal.id(), signal));
        rechercher(List.of(), List.of(), criteres.sources(), resume).stream()
                .filter(signal -> regle.retient(rubrique(signal), signal.title()))
                .forEach(signal -> retenus.putIfAbsent(signal.id(), signal));
        return new ArrayList<>(retenus.values());
    }

    /**
     * Rubrique d'un signal pour la règle de sélection : sa source. Un signal ne porte pas d'autre rubrique de source
     * aujourd'hui ([QUESTION] Q-5 de {@code suivre-des-sujets}).
     */
    private static String rubrique(SignalQueries.SignalView signal) {
        return signal.source();
    }

    private List<SignalQueries.SignalView> rechercher(Collection<String> technologies, Collection<String> paquets,
            Collection<String> sources, SignalQueries.Resume resume) {
        if (technologies.isEmpty() && paquets.isEmpty() && sources.isEmpty()) {
            return List.of();
        }
        return signals.search(new SignalQueries.Criteria(new HashSet<>(technologies), new HashSet<>(paquets),
                new HashSet<>(sources)), PAR_ABONNEMENT, resume);
    }

    /** Signaux, abonnements et motifs retenus, accumulés dans l'ordre de première correspondance. */
    private static final class Collecte {

        private final Map<UUID, SignalQueries.SignalView> trouves = new LinkedHashMap<>();
        private final Map<UUID, Set<UUID>> retenusPar = new LinkedHashMap<>();
        private final Map<UUID, Map<String, MotifVeille>> motifs = new LinkedHashMap<>();
        private final Map<String, ElementEntite> elements = new LinkedHashMap<>();
        private final Map<String, Set<UUID>> elementsRetenusPar = new LinkedHashMap<>();
        private final Map<String, Map<String, MotifVeille>> elementsMotifs = new LinkedHashMap<>();

        /** Retient l'élément d'entité pour l'abonnement, avec son motif ; un élément n'est gardé qu'une fois. */
        void retenirEntite(ElementEntite element, UUID abonnementId, MotifVeille motif) {
            String cle = element.type() + ":" + element.id();
            elements.putIfAbsent(cle, element);
            elementsRetenusPar.computeIfAbsent(cle, nouvelle -> new LinkedHashSet<>()).add(abonnementId);
            elementsMotifs.computeIfAbsent(cle, nouvelle -> new LinkedHashMap<>()).putIfAbsent(motif.type() + ":" + motif.id(), motif);
        }

        /** Retient le signal pour l'abonnement, avec son motif. */
        void retenir(SignalQueries.SignalView signal, UUID abonnementId, MotifVeille motif) {
            trouves.putIfAbsent(signal.id(), signal);
            retenusPar.computeIfAbsent(signal.id(), cle -> new LinkedHashSet<>()).add(abonnementId);
            motifs.computeIfAbsent(signal.id(), cle -> new LinkedHashMap<>()).putIfAbsent(motif.type() + ":" + motif.id(), motif);
        }

        Correspondances correspondances() {
            Map<UUID, List<MotifVeille>> parSignal = new LinkedHashMap<>();
            motifs.forEach((signalId, motifsDuSignal) -> parSignal.put(signalId, List.copyOf(motifsDuSignal.values())));
            List<ElementRetenu> retenusEntites = new ArrayList<>();
            elements.forEach((cle, element) -> retenusEntites.add(new ElementRetenu(element, elementsRetenusPar.get(cle),
                    List.copyOf(elementsMotifs.get(cle).values()))));
            return new Correspondances(trouves, retenusPar, parSignal, retenusEntites);
        }
    }

    /** Critères d'un abonnement qui choisissent des signaux publics : technologies, paquets et sources. */
    private record CriteresRecherche(Set<String> technologies, Set<String> packages, Set<String> sources) {

        /** Range le filtre dans son critère ; VENDOR, THEME, DOMAIN et SEVERITY ne sont pas interprétés ici. */
        void ajouter(SubscriptionRequest.Filter filtre) {
            switch (filtre.type()) {
                case "TECHNOLOGY" -> technologies.add(filtre.value());
                case "PACKAGE" -> packages.add(filtre.value());
                case "SOURCE" -> sources.add(filtre.value());
                default -> {
                    // Sans taxonomie des signaux de sécurité pour ces critères.
                }
            }
        }

        boolean vides() {
            return technologies.isEmpty() && packages.isEmpty() && sources.isEmpty();
        }

        SignalQueries.Criteria enCriteres() {
            return new SignalQueries.Criteria(technologies, packages, sources);
        }
    }

    /**
     * Signaux qui impactent un projet désigné par un filtre, seulement s'il est dans le périmètre : au plus
     * {@value #PAR_ABONNEMENT}, les plus récemment modifiés d'abord (PERF-05).
     */
    private List<UUID> signauxDuProjet(String projet, UUID abonnementId, Caller caller) {
        UUID id;
        try {
            id = UUID.fromString(projet);
        } catch (IllegalArgumentException illisible) {
            LOG.warnf(illisible, "abonnement %s : filtre PROJECT sans identifiant de projet lisible, aucun signal retenu",
                    abonnementId);
            return List.of();
        }
        return impactsDuProjet.signauxImpactant(id, caller.accountId(), caller.espacesMembre(), PAR_ABONNEMENT);
    }
}
