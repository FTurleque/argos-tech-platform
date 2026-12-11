package io.argos.aigateway;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.observabilite.EchecsAsynchrones;
import io.argos.observabilite.ErreursImprevues;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * Production asynchrone des résumés IA des éléments de veille (IAG-06, design D1) : la consultation d'une page ne fait
 * jamais d'appel au modèle, elle demande ici un résumé qui paraîtra à une consultation suivante.
 *
 * <p>Une demande est idempotente par sa clé (nature, élément, version du prompt) : une clé en
 * cours de production n'est pas redemandée, et la conservation ({@link ResumesConserves#conserver}) garde au plus un
 * résumé par clé, même entre deux instances. Le travail passe par {@link PasserelleIa} : quotas de l'espace et de
 * l'instance, validation de la sortie, journal des appels (IAG-01) ; un refus ou une panne laisse l'élément sans
 * résumé. Une clé en échec n'est pas redemandée avant {@code argos.ia.resumes.nouvel-essai} : une consultation
 * ultérieure la redemande sans qu'un modèle en panne soit sollicité à chaque page. Une clé dont la sortie est rejetée
 * (IAG-07, IAG-08) attend {@code argos.ia.resumes.nouvel-essai-sortie-invalide} : à température nulle, la même entrée
 * redonnerait la même sortie et userait le sous-budget des résumés. Un refus de quota ne retarde que
 * l'espace imputé : le résumé d'un avis, commun à tous les espaces, reste demandable par un espace dont le quota n'est
 * pas épuisé. Le plafond de l'instance, commun à tous les espaces, retarde la clé pour chacun d'eux.
 *
 * <p>Le modèle ne décide de rien et ne reçoit que des entrées classées publiques ; le résumé produit est un texte
 * conservé tel quel, rendu comme texte par les clients, qui n'écrit aucune donnée d'impact, de droit ni de préférence.
 * Compteurs {@code argos_ia_resumes_total{nature, issue}} ; échecs imprévus dans
 * {@code argos_traitements_fond_echecs_total{traitement="resume-ia"}}.
 */
@ApplicationScoped
public class ProductionResumes {

    /** Suite donnée à une demande. */
    public enum Declenchement {
        /** Production lancée en arrière-plan. */
        DEMANDEE,
        /** La même clé est déjà en cours de production. */
        DEJA_EN_COURS,
        /** La clé a échoué récemment : pas de nouvel essai avant le délai de reprise. */
        DIFFEREE,
        /** File d'attente pleine : l'élément reste sans résumé. */
        FILE_PLEINE,
        /** IA désactivée : aucune demande. */
        INACTIVE
    }

    private static final Logger LOG = Logger.getLogger(ProductionResumes.class);
    /** Valeur de l'étiquette {@code traitement} des échecs comptés. */
    static final String TRAITEMENT = "resume-ia";
    private static final int CLES_DIFFEREES_MAX = 1000;

    /**
     * Clé différée jusqu'au délai de reprise : échec de production, sortie rejetée, trace d'une demande reçue IA désactivée,
     * ou refus de quota d'un espace.
     */
    private sealed interface CleDifferee permits EchecProduction, SortieRejetee, CleDesactivee, CleEspace {
    }

    /**
     * Sortie du modèle rejetée pour une clé (schéma, borne de jetons, langue), valable pour tous les espaces : à température
     * nulle, la même entrée redonne la même sortie, la clé n'est redemandée qu'après le délai propre aux sorties rejetées.
     */
    private record SortieRejetee(CleResume cle) implements CleDifferee {
    }

    /** Échec de production du résumé d'une clé, valable pour tous les espaces. */
    private record EchecProduction(CleResume cle) implements CleDifferee {
    }

    /** Clé d'une demande reçue IA désactivée : tracée une fois par clé jusqu'au délai de reprise. */
    private record CleDesactivee(CleResume cle) implements CleDifferee {
    }

    /** Clé d'un refus de quota : la même clé de résumé, pour l'espace imputé (nul pour une actualité personnelle). */
    private record CleEspace(CleResume cle, UUID espace) implements CleDifferee {
    }

    @Inject
    PasserelleIa passerelle;

    @Inject
    RegistrePrompts registre;

    @Inject
    ResumesConserves conserves;

    @Inject
    ExecuteurResumesIa executeur;

    @Inject
    EchecsAsynchrones echecs;

    @Inject
    MeterRegistry metriques;

    @Inject
    Clock horloge;

    @ConfigProperty(name = "argos.ia.resumes.nouvel-essai")
    Duration nouvelEssai;

    @ConfigProperty(name = "argos.ia.resumes.nouvel-essai-sortie-invalide")
    Duration nouvelEssaiSortieInvalide;

    private final Set<CleResume> enCours = ConcurrentHashMap.newKeySet();

    /** Instant où chaque clé a été différée, les moins récemment lues évincées au-delà de {@value #CLES_DIFFEREES_MAX}. */
    private final Map<CleDifferee, Instant> differeesDepuis = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<CleDifferee, Instant> plusAncienne) {
            return size() > CLES_DIFFEREES_MAX;
        }
    };

    /** Version courante du prompt de la tâche : celle de la clé des résumés qu'elle produit. */
    public int version(String tache) {
        return registre.prompt(tache).orElseThrow(() -> new IllegalArgumentException("tâche IA inconnue : " + tache)).version();
    }

    /** Demande le résumé sans attendre le modèle ; la demande est sans effet si la clé est en cours ou récemment échouée. */
    public Declenchement demander(DemandeResume demande) {
        CleResume cle = new CleResume(demande.nature(), demande.elementId(), version(demande.tache()));
        if (!passerelle.active()) {
            compter(demande.nature(), "DESACTIVEE");
            tracerDesactivee(demande, cle);
            return Declenchement.INACTIVE;
        }
        if (differee(new EchecProduction(cle)) || differee(new SortieRejetee(cle))) {
            compter(demande.nature(), "DIFFEREE");
            return Declenchement.DIFFEREE;
        }
        if (!enCours.add(cle)) {
            return Declenchement.DEJA_EN_COURS;
        }
        if (!executeur.lancer(() -> isoler(cle, new EchecProduction(cle), () -> produire(demande, cle)))) {
            enCours.remove(cle);
            compter(demande.nature(), "FILE_PLEINE");
            return Declenchement.FILE_PLEINE;
        }
        return Declenchement.DEMANDEE;
    }

    /** Fait tracer la demande reçue IA désactivée, en arrière-plan et une fois par clé jusqu'au délai de reprise (IAG-06-S3). */
    private void tracerDesactivee(DemandeResume demande, CleResume cle) {
        CleDesactivee cleDesactivee = new CleDesactivee(cle);
        if (differee(cleDesactivee) || !enCours.add(cle)) {
            return;
        }
        differer(cleDesactivee);
        if (!executeur.lancer(() -> isoler(cle, cleDesactivee, () -> passerelle.tracerDesactivee(demande.tache())))) {
            annulerReport(cleDesactivee);
            enCours.remove(cle);
        }
    }

    /** File pleine : la trace n'a pas été confiée, la prochaine demande de la clé la redemande. */
    private synchronized void annulerReport(CleDifferee cle) {
        differeesDepuis.remove(cle);
    }

    /** Vrai si la clé a été différée il y a moins du délai de reprise ; une clé dont le délai est passé est oubliée. */
    private synchronized boolean differee(CleDifferee cle) {
        Instant differeeLe = differeesDepuis.get(cle);
        if (differeeLe != null && differeeLe.plus(delaiDeReprise(cle)).isAfter(horloge.instant())) {
            return true;
        }
        differeesDepuis.remove(cle);
        return false;
    }

    private Duration delaiDeReprise(CleDifferee cle) {
        return cle instanceof SortieRejetee ? nouvelEssaiSortieInvalide : nouvelEssai;
    }

    private synchronized void differer(CleDifferee cle) {
        differeesDepuis.put(cle, horloge.instant());
    }

    /** Travail de fond d'une clé (production ou trace) : frontière d'erreur d'un traitement sans appelant (arc42 §8.5). */
    private void isoler(CleResume cle, CleDifferee cleADifferer, Runnable travail) {
        try {
            travail.run();
        } catch (RuntimeException imprevue) {
            differer(cleADifferer);
            compter(cle.nature(), "ECHEC");
            ErreursImprevues.journaliser(LOG, imprevue, "résumé %s de l'élément %s interrompu par une erreur imprévue",
                    cle.nature(), cle.element());
            echecs.compterTraitement(TRAITEMENT);
        } finally {
            enCours.remove(cle);
        }
    }

    private void produire(DemandeResume demande, CleResume cle) {
        if (conserves.existe(cle)) {
            compter(cle.nature(), "DEJA_CONSERVE");
            return;
        }
        UUID espace = demande.espaceImpute().get();
        CleEspace refusPossible = new CleEspace(cle, espace);
        if (differee(refusPossible)) {
            compter(cle.nature(), "DIFFEREE");
            return;
        }
        ReponseIa reponse = passerelle.demander(new DemandeIa(demande.tache(), espace, demande.entrees(),
                demande.sources(), null, DemandeIa.SousBudget.RESUMES_VEILLE));
        if (reponse.produit()) {
            boolean conserve = conserves.conserver(cle, reponse.champ("resume"), reponse.modele(), horloge.instant());
            compter(cle.nature(), conserve ? "PRODUIT" : "DEJA_CONSERVE");
        } else {
            differer(cleADifferer(reponse, cle, espace));
            compter(cle.nature(), "REFUSE");
            LOG.debugf("résumé %s de l'élément %s non produit : %s", cle.nature(), cle.element(), reponse.issue());
        }
    }

    /** Report d'un refus : pour la portée imputée, pour la clé dont la sortie est rejetée, ou pour la clé en échec. */
    private static CleDifferee cleADifferer(ReponseIa reponse, CleResume cle, UUID espace) {
        if (refusPropreALaPortee(reponse, espace)) {
            return new CleEspace(cle, espace);
        }
        return reponse.issue() == ReponseIa.Issue.SORTIE_INVALIDE ? new SortieRejetee(cle) : new EchecProduction(cle);
    }

    /**
     * Vrai si le refus ne vaut que pour la portée imputée : quota de l'espace ou du compte, ou, sans espace, le sous-budget
     * des éléments sans espace, rendu comme plafond de l'instance. Les autres espaces gardent la clé demandable. Le plafond
     * de l'instance refusé à un espace, commun à tous, diffère la clé elle-même.
     */
    private static boolean refusPropreALaPortee(ReponseIa reponse, UUID espace) {
        return switch (reponse.issue()) {
            case QUOTA_ESPACE, QUOTA_COMPTE -> true;
            case PLAFOND_INSTANCE -> espace == null;
            case PRODUIT, REFUS_CLASSE, REFUS_DONNEE_SENSIBLE, SORTIE_INVALIDE, INDISPONIBLE, DESACTIVEE -> false;
        };
    }

    private void compter(NatureResume nature, String issue) {
        metriques.counter("argos.ia.resumes", "nature", nature.name(), "issue", issue).increment();
    }
}
