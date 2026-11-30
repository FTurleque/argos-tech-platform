package io.argos.alerting;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.commun.ErreurBase;
import io.argos.horloge.LectureHeure;
import io.argos.impact.RapprochementOpportunites;
import io.argos.impact.ResumeOpportunite;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.argos.regintel.EcheancesReglementaires;
import io.argos.workspace.suivi.SuivisProfil;
import io.quarkus.scheduler.Scheduled;

/**
 * Rappels de date limite du profil {@code artiste} (ART-04, Q-4).
 *
 * <p>Tâche quotidienne ({@link #executer}) : pour chaque compte dont le profil {@code artiste} est actif
 * et qui a enregistré ses suivis, les opportunités qui lui sont restituées (stratégie discipline +
 * territoire + date limite, {@link RapprochementOpportunites}) produisent un rappel chaque jour de rappel
 * du compte (J-30, J-7 et J-1 par défaut, {@code argos.profil-artiste.rappels-jours}, réglables par le
 * compte). Une opportunité « date à confirmer » ne produit aucun rappel.
 *
 * <p>Le rappel porte la date limite, le lien vers l'appel officiel et la mention « aucun avis
 * d'éligibilité » (ART-06). Il part sur le canal {@code EMAIL} quand le compte a une adresse, sinon sur
 * le canal {@code DESKTOP}, et reste consultable dans Argos ; sa clé d'idempotence (opportunité, date
 * limite et jour de rappel) empêche tout second message pour le même rappel.
 */
@ApplicationScoped
public class RappelsOpportunites {

    private static final Logger LOG = Logger.getLogger(RappelsOpportunites.class);

    @Inject
    Clock horloge;

    @Inject
    SuivisProfil suivis;

    @Inject
    RapprochementOpportunites rapprochement;

    @Inject
    RappelsRadar messages;

    @Inject
    EnvoiAlertes envoi;

    @ConfigProperty(name = "argos.profil-artiste.rappels-jours")
    List<Integer> rappelsParDefaut;

    @ConfigProperty(name = "argos.alerting.lien-base")
    String lienBase;

    @ConfigProperty(name = "argos.alerting.fuseau")
    String fuseau;

    @TacheObservee
    @Scheduled(identity = "rappels-profil-artiste", cron = "{argos.profil-artiste.rappels.cron}",
            timeZone = "{argos.alerting.fuseau}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void quotidien() {
        executer(LectureHeure.jour(horloge), horloge.instant()).relancerErreurImprevue();
    }

    /** Jours de rappel par défaut (Q-4). */
    public List<Integer> rappelsParDefaut() {
        return List.copyOf(rappelsParDefaut);
    }

    /**
     * Envoie les rappels du jour. Le bilan porte les messages créés et les erreurs imprévues retenues, un compte en échec
     * n'interrompant pas les autres.
     */
    public BilanPassage<UUID> executer(LocalDate aujourdhui, Instant maintenant) {
        List<UUID> crees = new ArrayList<>();
        ErreursImprevues imprevues = new ErreursImprevues();
        if (!rapprochement.actif()) {
            return new BilanPassage<>(crees, imprevues.retenues());
        }
        for (SuivisProfil.Suiveur suiveur : lireSuiveursOuJournaliser(imprevues)) {
            rappelerOuJournaliser(suiveur, aujourdhui, maintenant, crees, imprevues);
        }
        envoi.envoyer(crees, maintenant);
        return new BilanPassage<>(crees, imprevues.retenues());
    }

    /**
     * Frontière d'erreur de la lecture des suiveurs (arc42 §8.5) : illisibles, l'exécution s'achève sans rappel et la
     * suivante reprend les rappels de son jour ; l'erreur imprévue est retenue.
     */
    private List<SuivisProfil.Suiveur> lireSuiveursOuJournaliser(ErreursImprevues imprevues) {
        try {
            return suivis.suiveurs(RapprochementOpportunites.PROFIL);
        } catch (ErreurBase erreur) {
            LOG.errorf(erreur, "lecture des suiveurs du profil artiste impossible");
            return List.of();
        } catch (RuntimeException imprevue) {
            LOG.errorf(imprevue, "lecture des suiveurs du profil artiste interrompue par une erreur imprévue");
            imprevues.retenir(imprevue);
            return List.of();
        }
    }

    /**
     * Frontière d'erreur d'un compte (arc42 §8.5) : la panne d'accès aux données ou l'erreur imprévue est journalisée avec
     * sa cause et n'interrompt pas les rappels des autres comptes ; l'erreur imprévue est retenue.
     */
    private void rappelerOuJournaliser(SuivisProfil.Suiveur suiveur, LocalDate aujourdhui, Instant maintenant, List<UUID> crees,
            ErreursImprevues imprevues) {
        try {
            crees.addAll(rappeler(suiveur, aujourdhui, maintenant));
        } catch (ErreurBase erreur) {
            LOG.errorf(erreur, "rappels de date limite du compte %s en échec", suiveur.compteId());
        } catch (RuntimeException imprevue) {
            LOG.errorf(imprevue, "rappels de date limite du compte %s interrompus par une erreur imprévue", suiveur.compteId());
            imprevues.retenir(imprevue);
        }
    }

    private List<UUID> rappeler(SuivisProfil.Suiveur suiveur, LocalDate aujourdhui, Instant maintenant) {
        List<UUID> crees = new ArrayList<>();
        Set<Integer> jours = new LinkedHashSet<>(suiveur.suivis().rappelsJours().orElse(rappelsParDefaut));
        Set<String> disciplines = Set.copyOf(suiveur.suivis().valeurs("discipline"));
        Set<String> territoires = Set.copyOf(suiveur.suivis().valeurs("territoire"));
        String canal = suiveur.email() == null || suiveur.email().isBlank() ? "DESKTOP" : "EMAIL";
        for (RapprochementOpportunites.Restitution restitution : rapprochement.restituer(disciplines, territoires, aujourdhui)) {
            LocalDate limite = restitution.dateLimite();
            if (limite == null) {
                continue;
            }
            int restant = (int) ChronoUnit.DAYS.between(aujourdhui, limite);
            if (!jours.contains(restant)) {
                continue;
            }
            String quand = restant == 0 ? "aujourd'hui" : restant == 1 ? "demain" : "dans " + restant + " jours";
            String titre = "Date limite " + quand + " (" + limite + ") : " + restitution.titre();
            String cle = "OPPORTUNITE|" + restitution.id() + "|" + limite + "|J-" + restant;
            RappelsRadar.Message message = new RappelsRadar.Message("RAPPEL", cle, titre, contenu(restitution, titre));
            messages.creer(message, suiveur.compteId(), canal, maintenant).ifPresent(crees::add);
        }
        return crees;
    }

    private ContenuAlerte contenu(RapprochementOpportunites.Restitution restitution, String titre) {
        String officiel = restitution.lien();
        String lien = officiel != null ? officiel
                : LiensIhm.lien(lienBase, LiensIhm.OPPORTUNITE, restitution.id());
        return new ContenuAlerte(List.of(new ContenuAlerte.Element(null, titre + ". " + ResumeOpportunite.MENTION, null,
                List.of(), List.of(new ContenuAlerte.Source(restitution.sourceLibelle(), restitution.organisme(), officiel)),
                lien)), null, "SANS_OBJET");
    }

    /**
     * Valide des jours de rappel : de 1 à 10 valeurs distinctes entre 0 (jour même) et 365, décroissantes. Règle
     * commune à tous les rappels, tenue par {@link EcheancesReglementaires#valider}.
     */
    public static List<Integer> valider(List<Integer> jours) {
        return EcheancesReglementaires.valider(jours);
    }
}
