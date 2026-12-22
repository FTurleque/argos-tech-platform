package io.argos.alerting;

import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.impact.ImpactQueries;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Résumés quotidiens et hebdomadaires (ALR-04) : quotidien à 08:00, hebdomadaire le lundi à 08:00,
 * fuseau Europe/Paris, paramétrables (décision du 2026-11-16, Q-3).
 *
 * <p>Un résumé reprend, pour un destinataire et un canal, les éléments en attente de cette fréquence,
 * hors ceux qui lui ont été alertés immédiatement. Les projets cités sont relus sous le contexte du
 * destinataire au moment de la composition : un élément qu'il ne peut plus voir, ou dont tous les
 * impacts ont été écartés ou résolus depuis (ALR-07-S2), est retiré, de même qu'un élément que seuls retiennent des
 * abonnements dont le profil est devenu inactif (ALR-12). Sans
 * élément restant, aucun résumé n'est envoyé (ALR-04-S2). Un élément entre une seule fois dans un
 * résumé d'une fréquence et d'un canal donnés.
 */
@ApplicationScoped
public class ResumesPeriodiques {

    private static final Logger LOG = Logger.getLogger(ResumesPeriodiques.class);

    @Inject
    Clock horloge;

    @Inject
    DataSource dataSource;

    @Inject
    Jdbc jdbc;

    @Inject
    Destinataires destinataires;

    @Inject
    ImpactQueries impacts;

    @Inject
    AbonnementsDesProfils abonnements;

    @Inject
    EnvoiAlertes envoi;

    @ConfigProperty(name = "argos.alerting.lien-base")
    String lienBase;

    private record Element(UUID signalId, String titre, String gravite, String source, String externe) {
    }

    /** Destinataire et canal d'un résumé. */
    private record Boite(UUID compte, String canal) {
    }

    @TacheObservee
    @Scheduled(identity = "argos-resume-quotidien", cron = "{argos.alerting.resume-quotidien.cron}",
            timeZone = "{argos.alerting.fuseau}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void quotidien() {
        composer(RegleAlerte.DAILY, horloge.instant()).relancerErreurImprevue();
    }

    @TacheObservee
    @Scheduled(identity = "argos-resume-hebdomadaire", cron = "{argos.alerting.resume-hebdomadaire.cron}",
            timeZone = "{argos.alerting.fuseau}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void hebdomadaire() {
        composer(RegleAlerte.WEEKLY, horloge.instant()).relancerErreurImprevue();
    }

    /**
     * Compose et diffuse les résumés d'une fréquence à l'échéance donnée. Le bilan porte les résumés créés et les erreurs
     * imprévues retenues, un résumé en échec n'empêchant pas les suivants.
     */
    public BilanPassage<UUID> composer(String frequence, Instant echeance) {
        List<Boite> boites = QuarkusTransaction.requiringNew().call(() -> jdbc.lister("""
                SELECT DISTINCT compte_id, canal FROM resume_element
                WHERE frequence = ? AND alerte_id IS NULL AND enregistre_le <= ? ORDER BY compte_id, canal
                """, Jdbc.parametres(frequence, Conversions.utc(echeance)),
                resultat -> new Boite(resultat.getObject(1, UUID.class), resultat.getString(2))));
        List<UUID> crees = new ArrayList<>();
        ErreursImprevues imprevues = new ErreursImprevues();
        // Frontière d'erreur du résumé d'un destinataire sur un canal (arc42 §8.5).
        for (Boite boite : boites) {
            String designation = "résumé " + frequence + " du compte " + boite.compte() + " sur " + boite.canal();
            imprevues.isolerAvecRepli(LOG, designation,
                    () -> composerPour(boite.compte(), boite.canal(), frequence, echeance),
                    erreur -> Optional.<UUID>empty()).ifPresent(crees::add);
        }
        envoi.envoyer(crees, echeance);
        return new BilanPassage<>(crees, imprevues.retenues());
    }

    private Optional<UUID> composerPour(UUID compte, String canal, String frequence, Instant echeance) {
        Boite boite = new Boite(compte, canal);
        List<Element> elements = QuarkusTransaction.requiringNew()
                .call(() -> lireElementsEnAttente(boite, frequence, echeance));
        if (elements.isEmpty()) {
            return Optional.empty();
        }
        TriElements tri = trier(boite, frequence, elements);
        return QuarkusTransaction.requiringNew().call(() -> enregistrerResume(boite, frequence, echeance, tri));
    }

    /** Éléments en attente du résumé, hors signaux déjà alertés immédiatement au destinataire. */
    private List<Element> lireElementsEnAttente(Boite boite, String frequence, Instant echeance)
            throws java.sql.SQLException {
        try (Connection connexion = dataSource.getConnection()) {
            retirerDejaAlertes(connexion, boite, frequence);
            return lireEnAttente(connexion, boite, frequence, echeance);
        }
    }

    private static void retirerDejaAlertes(Connection connexion, Boite boite, String frequence) {
        Jdbc.modifier(connexion, """
                DELETE FROM resume_element e WHERE e.compte_id = ? AND e.canal = ? AND e.frequence = ?
                  AND e.alerte_id IS NULL AND EXISTS (SELECT 1 FROM alerte a WHERE a.nature = 'IMMEDIATE'
                      AND a.etat <> 'ANNULEE' AND a.signal_id = e.signal_id AND a.compte_id = e.compte_id)
                """, Jdbc.parametres(boite.compte(), boite.canal(), frequence));
    }

    private static List<Element> lireEnAttente(Connection connexion, Boite boite, String frequence, Instant echeance) {
        return Jdbc.lister(connexion, """
                SELECT signal_id, titre, gravite, source, identifiant_externe FROM resume_element
                WHERE compte_id = ? AND canal = ? AND frequence = ? AND alerte_id IS NULL AND enregistre_le <= ?
                ORDER BY enregistre_le, signal_id
                """, Jdbc.parametres(boite.compte(), boite.canal(), frequence, Conversions.utc(echeance)),
                resultat -> new Element(resultat.getObject(1, UUID.class), resultat.getString(2),
                        resultat.getString(3), resultat.getString(4), resultat.getString(5)));
    }

    /**
     * Éléments répartis selon ce que le destinataire voit et suit au moment de la composition : contenus des éléments
     * retenus, signaux retenus et signaux retirés (plus aucun impact visible ouvert ou confirmé, ALR-07-S2, ou profil
     * devenu inactif, ALR-12).
     */
    private record TriElements(List<ContenuAlerte.Element> contenus, List<UUID> retenus, List<UUID> retires) {
    }

    /**
     * Règles d'un destinataire pour un résumé (canal et fréquence) : celles qui s'appliquent et celles que l'inactivité de
     * leur profil masque.
     */
    private record ReglesDuResume(List<RegleAlerte> appliquees, List<RegleAlerte> masquees) {

        static ReglesDuResume depuis(AbonnementsDesProfils.Repartition repartition, String canal, String frequence) {
            return new ReglesDuResume(duResume(repartition.appliques(), canal, frequence),
                    duResume(repartition.masques(), canal, frequence));
        }

        private static List<RegleAlerte> duResume(List<SubscriptionService.Subscription> abonnements, String canal,
                String frequence) {
            return RegleAlerte.toutes(abonnements).stream()
                    .filter(regle -> regle.canal().equals(canal) && regle.frequenceResume().equals(frequence)).toList();
        }

        /** Vrai si l'élément est retenu par une règle masquée et par aucune règle appliquée (ALR-12). */
        boolean masquent(Element element, List<ImpactQueries.ImpactView> vues) {
            return concernent(masquees, element, vues) && !concernent(appliquees, element, vues);
        }

        private static boolean concernent(List<RegleAlerte> regles, Element element, List<ImpactQueries.ImpactView> vues) {
            return regles.stream().anyMatch(regle -> vues.stream()
                    .anyMatch(vue -> regle.concerne(vue, element.source())));
        }
    }

    private TriElements trier(Boite boite, String frequence, List<Element> elements) {
        UUID compte = boite.compte();
        Set<UUID> espaces = QuarkusTransaction.requiringNew().call(() -> destinataires.espacesDe(compte));
        Map<UUID, List<ImpactQueries.ImpactView>> visibles = QuarkusTransaction.requiringNew()
                .call(() -> impacts.forSignals(elements.stream().map(Element::signalId).toList(), compte, espaces))
                .stream().collect(Collectors.groupingBy(ImpactQueries.ImpactView::signalId, LinkedHashMap::new,
                        Collectors.toList()));
        ReglesDuResume regles = ReglesDuResume.depuis(QuarkusTransaction.requiringNew()
                .call(() -> abonnements.repartir(Map.of(compte, espaces)).get(compte)), boite.canal(), frequence);
        TriElements tri = new TriElements(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (Element element : elements) {
            List<ImpactQueries.ImpactView> vues = visibles.get(element.signalId());
            if (vues == null || regles.masquent(element, vues)) {
                tri.retires().add(element.signalId());
                continue;
            }
            tri.retenus().add(element.signalId());
            tri.contenus().add(MoteurAlertes.element(new MoteurAlertes.SignalCite(element.signalId(), element.titre(),
                    element.gravite(), element.source(), element.externe()), vues, lienBase));
        }
        return tri;
    }

    /** Retire les éléments sans objet, crée l'alerte de résumé et y rattache les éléments retenus. */
    private Optional<UUID> enregistrerResume(Boite boite, String frequence, Instant echeance,
            TriElements tri) throws java.sql.SQLException {
        try (Connection connexion = dataSource.getConnection()) {
            supprimer(connexion, boite.compte(), boite.canal(), frequence, tri.retires());
            if (tri.contenus().isEmpty()) {
                return Optional.<UUID>empty();
            }
            Optional<UUID> alerte = creerAlerteResume(connexion, boite, frequence, echeance, tri.contenus());
            if (alerte.isPresent()) {
                rattacher(connexion, alerte.get(), boite, frequence, tri.retenus());
            }
            return alerte;
        }
    }

    /** Crée l'alerte de résumé de la période et renvoie son identifiant ; vide si elle existe déjà (ALR-03). */
    private static Optional<UUID> creerAlerteResume(Connection connexion, Boite boite, String frequence,
            Instant echeance, List<ContenuAlerte.Element> contenus) {
        UUID id = UUID.randomUUID();
        String titre = contenus.size() + (contenus.size() == 1 ? " élément" : " éléments")
                + (RegleAlerte.WEEKLY.equals(frequence) ? " cette semaine" : " depuis le dernier résumé");
        return Jdbc.unique(connexion, """
                INSERT INTO alerte(id, nature, compte_id, canal, fin_periode, titre, gravite, contenu, resume_ia,
                                   etat_resume_ia, etat, cree_le)
                VALUES (?, ?, ?, ?, ?, ?, NULL, ?::jsonb, NULL, 'SANS_OBJET', 'EN_ATTENTE', ?)
                ON CONFLICT (compte_id, canal, nature, fin_periode) WHERE nature <> 'IMMEDIATE' DO NOTHING
                RETURNING id
                """, requete -> Jdbc.parametres(id, frequence, boite.compte(), boite.canal(), Conversions.utc(echeance), titre,
                        MoteurAlertes.json(new ContenuAlerte(contenus, null, "SANS_OBJET")), Conversions.utc(echeance))
                        .lier(requete),
                resultat -> resultat.getObject(1, UUID.class));
    }

    /** Rattache les éléments retenus à l'alerte de résumé créée. */
    private static void rattacher(Connection connexion, UUID alerteId, Boite boite, String frequence,
            List<UUID> retenus) {
        Jdbc.modifier(connexion, """
                UPDATE resume_element SET alerte_id = ?
                WHERE compte_id = ? AND canal = ? AND frequence = ? AND signal_id = ANY (?) AND alerte_id IS NULL
                """, Jdbc.parametres(alerteId, boite.compte(), boite.canal(), frequence, new Jdbc.Tableau("uuid", retenus)));
    }

    private static void supprimer(Connection connexion, UUID compte, String canal, String frequence, List<UUID> signaux) {
        if (signaux.isEmpty()) {
            return;
        }
        Jdbc.modifier(connexion, """
                DELETE FROM resume_element
                WHERE compte_id = ? AND canal = ? AND frequence = ? AND signal_id = ANY (?) AND alerte_id IS NULL
                """, Jdbc.parametres(compte, canal, frequence, new Jdbc.Tableau("uuid", signaux)));
    }
}
