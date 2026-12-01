package io.argos.observabilite;

import java.lang.reflect.Method;
import java.time.Duration;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;

import org.jboss.logging.Logger;
import org.jboss.logging.MDC;

import io.quarkus.scheduler.Scheduled;

/**
 * Observe chaque exécution d'une tâche planifiée (design.md DC-1) : identifiant de corrélation propre à
 * l'exécution et nom de la tâche dans le MDC, chronométrage, résultat transmis à {@link EtatTaches}. L'intercepteur
 * ne retient aucune erreur : l'échec d'une exécution est journalisé sous sa corrélation, avec l'identité de la tâche,
 * puis l'erreur est relancée au planificateur. La pile est écrite une seule fois (EXP-25) : par la frontière qui a
 * isolé l'unité fautive ({@link ErreursImprevues}), sinon par l'intercepteur.
 */
@TacheObservee
@Interceptor
@Priority(Interceptor.Priority.PLATFORM_BEFORE + 100)
public class IntercepteurTaches {

    private static final Logger LOG = Logger.getLogger(IntercepteurTaches.class);

    @Inject
    EtatTaches etat;

    @AroundInvoke
    Object observer(InvocationContext invocation) throws Exception {
        String tache = nomDeTache(invocation.getMethod());
        Object correlationPrecedente = MDC.get(Correlation.CLE_CORRELATION);
        Object tachePrecedente = MDC.get(Correlation.CLE_TACHE);
        MDC.put(Correlation.CLE_CORRELATION, Correlation.nouvelIdentifiant());
        MDC.put(Correlation.CLE_TACHE, tache);
        long debut = System.nanoTime();
        boolean reussie = false;
        try {
            Object retour = invocation.proceed();
            reussie = true;
            return retour;
        } catch (RuntimeException erreur) {
            journaliserEchec(tache, erreur);
            throw erreur;
        } finally {
            etat.enregistrer(tache, reussie, Duration.ofNanos(System.nanoTime() - debut));
            retablir(Correlation.CLE_CORRELATION, correlationPrecedente);
            retablir(Correlation.CLE_TACHE, tachePrecedente);
        }
    }

    private static void journaliserEchec(String tache, RuntimeException erreur) {
        ErreursImprevues.journaliser(LOG, erreur, "exécution de la tâche planifiée %s en échec", tache);
        ErreursImprevues.signalerJournalisee(erreur);
    }

    /** Nom de la tâche : identité de {@code @Scheduled}, sinon classe et méthode. */
    static String nomDeTache(Method methode) {
        Scheduled planification = methode.getAnnotation(Scheduled.class);
        if (planification != null && !planification.identity().isBlank()) {
            return planification.identity();
        }
        return methode.getDeclaringClass().getSimpleName() + "." + methode.getName();
    }

    private static void retablir(String cle, Object valeur) {
        if (valeur == null) {
            MDC.remove(cle);
        } else {
            MDC.put(cle, valeur);
        }
    }
}
