package io.argos.alerting;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.commun.ErreurBase;
import io.argos.horloge.LectureHeure;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.argos.regintel.EcheancesReglementaires;
import io.argos.regintel.FicheAnalyse;
import io.quarkus.scheduler.Scheduled;

/**
 * Rappels des entrées en vigueur réglementaires (REG-07, Q-2 : J-90, J-30 et J-7 par défaut, réglables
 * par espace).
 *
 * <p>Tâche quotidienne ({@link #executer}) : chaque fiche validée dont l'entrée en vigueur tombe un jour
 * de rappel de son espace, ou dans les jours de rattrapage qui le suivent, produit un rappel pour les
 * utilisateurs du domaine : les experts de ses domaines et les membres de l'espace dont le profil
 * {@code expert-metier} est actif (PRF-06). Le rappel porte la date d'effet, le lien vers le texte officiel
 * et la mention « aucun avis juridique ». Il part sur le canal {@code EMAIL} quand le compte a une adresse,
 * sinon sur le canal {@code DESKTOP}, et reste consultable dans Argos ; sa clé d'idempotence (fiche, date
 * d'effet, jour de rappel) empêche tout second message pour le même rappel.
 */
@ApplicationScoped
public class RappelsReglementaires {

    private static final Logger LOG = Logger.getLogger(RappelsReglementaires.class);

    /** Profil dont les utilisateurs reçoivent les rappels de leur espace. */
    static final String PROFIL = "expert-metier";

    /** Longueur maximale, en caractères, du titre de la fiche repris dans le titre du rappel. */
    private static final int TITRE_FICHE_MAX = 300;

    @Inject
    Clock horloge;

    @Inject
    EcheancesReglementaires echeances;

    @Inject
    Destinataires destinataires;

    @Inject
    RappelsRadar messages;

    @Inject
    EnvoiAlertes envoi;

    @ConfigProperty(name = "argos.alerting.fuseau")
    String fuseau;

    @TacheObservee
    @Scheduled(identity = "rappels-reglementaires", cron = "{argos.reglementaire.rappels.cron}",
            timeZone = "{argos.alerting.fuseau}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void quotidien() {
        executer(LectureHeure.jour(horloge), horloge.instant()).relancerErreurImprevue();
    }

    /**
     * Envoie les rappels du jour. Le bilan porte les messages créés et les erreurs imprévues retenues, une échéance en
     * échec n'interrompant pas les autres.
     */
    public BilanPassage<UUID> executer(LocalDate aujourdhui, Instant maintenant) {
        List<UUID> crees = new ArrayList<>();
        ErreursImprevues imprevues = new ErreursImprevues();
        for (EcheancesReglementaires.Echeance echeance : lireEcheancesOuJournaliser(aujourdhui, imprevues)) {
            rappelerOuJournaliser(echeance, maintenant, crees, imprevues);
        }
        envoi.envoyer(crees, maintenant);
        return new BilanPassage<>(crees, imprevues.retenues());
    }

    /**
     * Frontière d'erreur de la lecture des échéances (arc42 §8.5) : illisibles, l'exécution s'achève sans rappel et les
     * jours de rattrapage couvrent la suivante ; l'erreur imprévue est retenue.
     */
    private List<EcheancesReglementaires.Echeance> lireEcheancesOuJournaliser(LocalDate aujourdhui, ErreursImprevues imprevues) {
        try {
            return echeances.echeancesDuJour(aujourdhui);
        } catch (ErreurBase erreur) {
            LOG.errorf(erreur, "lecture des échéances réglementaires impossible");
            return List.of();
        } catch (RuntimeException imprevue) {
            LOG.errorf(imprevue, "lecture des échéances réglementaires interrompue par une erreur imprévue");
            imprevues.retenir(imprevue);
            return List.of();
        }
    }

    /**
     * Frontière d'erreur d'une échéance (arc42 §8.5) : la panne d'accès aux données ou l'erreur imprévue est journalisée
     * avec sa cause et n'interrompt pas les rappels des autres échéances ; l'erreur imprévue est retenue.
     */
    private void rappelerOuJournaliser(EcheancesReglementaires.Echeance echeance, Instant maintenant, List<UUID> crees,
            ErreursImprevues imprevues) {
        try {
            crees.addAll(rappeler(echeance, maintenant));
        } catch (ErreurBase erreur) {
            LOG.errorf(erreur, "rappel de la fiche réglementaire %s en échec", echeance.ficheId());
        } catch (RuntimeException imprevue) {
            LOG.errorf(imprevue, "rappel de la fiche réglementaire %s interrompu par une erreur imprévue", echeance.ficheId());
            imprevues.retenir(imprevue);
        }
    }

    private List<UUID> rappeler(EcheancesReglementaires.Echeance echeance, Instant maintenant) {
        Map<UUID, String> comptes = new LinkedHashMap<>();
        for (EcheancesReglementaires.Expert expert : echeance.experts()) {
            comptes.putIfAbsent(expert.compteId(), expert.email());
        }
        for (Destinataires.Destinataire destinataire : destinataires.membresAvecProfil(echeance.espaceId(), PROFIL)) {
            comptes.putIfAbsent(destinataire.compteId(), destinataire.email());
        }
        String quand = echeance.joursRestants() == 0 ? "aujourd'hui" : echeance.joursRestants() == 1 ? "demain"
                : "dans " + echeance.joursRestants() + " jours";
        String titre = "Entrée en vigueur " + quand + " (" + echeance.dateEffet() + ") : " + borne(echeance.titre(), TITRE_FICHE_MAX);
        String cle = "REGLEMENTAIRE|" + echeance.ficheId() + "|" + echeance.dateEffet() + "|J-" + echeance.jourRappel();
        // L'IHM n'a pas encore d'écran réglementaire : le lien ouvre le texte officiel (comme les rappels
        // d'opportunités) ; la fiche reste consultable par l'API.
        String lien = echeance.lienOfficiel();
        ContenuAlerte contenu = new ContenuAlerte(List.of(new ContenuAlerte.Element(null,
                titre + ". Domaines : " + String.join(", ", echeance.domaines()) + ". " + FicheAnalyse.AVIS_JURIDIQUE, null,
                List.of(), List.of(new ContenuAlerte.Source("Journal officiel (DILA, Licence Ouverte)", echeance.identifiant(),
                        echeance.lienOfficiel())), lien)), null, "SANS_OBJET");
        RappelsRadar.Message message = new RappelsRadar.Message("RAPPEL", cle, titre, contenu);
        List<UUID> crees = new ArrayList<>();
        comptes.forEach((compte, email) -> {
            String canal = email == null || email.isBlank() ? "DESKTOP" : "EMAIL";
            messages.creer(message, compte, canal, maintenant).ifPresent(crees::add);
        });
        return crees;
    }

    private static String borne(String texte, int max) {
        return texte == null || texte.length() <= max ? texte : texte.substring(0, max) + "…";
    }
}
