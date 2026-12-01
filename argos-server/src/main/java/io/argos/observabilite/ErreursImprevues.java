package io.argos.observabilite;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jboss.logging.Logger;

import io.argos.commun.ErreurBase;
import io.quarkus.narayana.jta.QuarkusTransactionException;

/**
 * Erreurs imprévues retenues pendant un passage sur des unités indépendantes (sources, projets, espaces, produits,
 * textes), règle des frontières d'erreur d'arc42 §8.5 ([DÉCISION] du porteur du projet, 2026-11-24 : isoler puis
 * relancer). À la frontière, l'unité fautive est journalisée avec sa cause et comptée en échec, les unités suivantes
 * sont traitées, puis {@link #relancer()} relance la première erreur, les suivantes en erreurs supprimées : le
 * passage se termine en échec visible et aucune erreur n'est absorbée.
 *
 * <p>Une erreur relancée est signalée comme déjà journalisée (EXP-25) : ni une frontière extérieure, ni
 * l'intercepteur des tâches planifiées, ni le planificateur n'écrivent sa pile une seconde fois.
 *
 * <p>Instance propre à un passage, non partagée entre fils.
 */
public final class ErreursImprevues {

    /** Erreurs dont la pile est déjà journalisée, par identité ; une erreur oubliée par le programme en sort. */
    private static final Set<Throwable> JOURNALISEES = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private final List<RuntimeException> retenues = new ArrayList<>();

    /** Retient une erreur imprévue d'une unité ; elle doit déjà être journalisée avec sa cause. */
    public void retenir(RuntimeException erreur) {
        retenues.add(erreur);
    }

    /**
     * Isole l'unité d'une frontière qui tient une transaction et rend le résultat de son action, ou celui du repli quand
     * elle échoue. La panne d'accès aux données ou de transaction, comme l'erreur imprévue, est journalisée au niveau
     * erreur avec sa cause puis remise au repli ; l'erreur imprévue est en outre retenue, pour être relancée en fin de
     * passage.
     *
     * @param designationUnite désignation de l'unité dans le journal, par exemple « enrichissement du signal 42 »
     * @param actionSurLUnite action menée sur l'unité, qui en rend le résultat
     * @param repliSurEchec résultat de l'unité en échec, calculé à partir de son erreur
     */
    public <T> T isolerAvecRepli(Logger journal, String designationUnite, Supplier<T> actionSurLUnite,
            Function<RuntimeException, T> repliSurEchec) {
        Signalement signalement = new Signalement(journal, designationUnite, Logger.Level.ERROR,
                ErreursImprevues::panneDeBaseOuDeTransaction);
        return isoler(signalement, actionSurLUnite, repliSurEchec);
    }

    /**
     * Isole l'unité d'une frontière sans transaction propre : seule la panne d'accès aux données est prévue, une panne
     * de transaction est une erreur imprévue. Les deux sont journalisées au niveau erreur avec leur cause.
     *
     * @param resultatEnEchec résultat de l'unité en échec
     */
    public <T> T isolerHorsTransaction(Logger journal, String designationUnite, Supplier<T> actionSurLUnite,
            T resultatEnEchec) {
        Signalement signalement = new Signalement(journal, designationUnite, Logger.Level.ERROR,
                ErreurBase.class::isInstance);
        return isoler(signalement, actionSurLUnite, erreur -> resultatEnEchec);
    }

    /**
     * {@link #isolerHorsTransaction(Logger, String, Supplier, Object)} pour une action sans résultat.
     *
     * @return vrai si l'action a abouti
     */
    public boolean isolerHorsTransaction(Logger journal, String designationUnite, Runnable actionSurLUnite) {
        return isolerHorsTransaction(journal, designationUnite, () -> {
            actionSurLUnite.run();
            return true;
        }, false);
    }

    /**
     * Isole un traitement repris d'une autre façon quand il échoue : le résultat est alors celui de la reprise. La panne
     * d'accès aux données ou de transaction est journalisée en avertissement, l'erreur imprévue au niveau erreur et
     * retenue.
     *
     * @param reprise traitement de remplacement, dont les erreurs ne sont pas capturées ici
     */
    public <T> T isolerAvantReprise(Logger journal, String designationUnite, Supplier<T> actionSurLUnite,
            Supplier<T> reprise) {
        Signalement signalement = new Signalement(journal, designationUnite, Logger.Level.WARN,
                ErreursImprevues::panneDeBaseOuDeTransaction);
        return isoler(signalement, actionSurLUnite, erreur -> reprise.get());
    }

    /** Façon dont une frontière signale l'échec de son unité : la panne qu'elle prévoit et le niveau de son journal. */
    private record Signalement(Logger journal, String designationUnite, Logger.Level niveauDeLaPanne,
            Predicate<RuntimeException> pannePrevue) {
    }

    /** Capture large commune aux méthodes {@code isoler…} (arc42 §8.5) : journalise, retient l'imprévu, remet au repli. */
    private <T> T isoler(Signalement signalement, Supplier<T> actionSurLUnite, Function<RuntimeException, T> repliSurEchec) {
        try {
            return actionSurLUnite.get();
        } catch (RuntimeException erreur) {
            if (signalement.pannePrevue().test(erreur)) {
                signalement.journal().logf(signalement.niveauDeLaPanne(), erreur, "%s en échec",
                        signalement.designationUnite());
            } else {
                journaliser(signalement.journal(), erreur, "%s : erreur imprévue", signalement.designationUnite());
                retenir(erreur);
            }
            return repliSurEchec.apply(erreur);
        }
    }

    private static boolean panneDeBaseOuDeTransaction(RuntimeException erreur) {
        return erreur instanceof ErreurBase || erreur instanceof QuarkusTransactionException;
    }

    /** Erreurs retenues, dans l'ordre du passage. */
    public List<RuntimeException> retenues() {
        return List.copyOf(retenues);
    }

    /** Relance la première erreur retenue, les suivantes attachées comme erreurs supprimées ; sans effet sinon. */
    public void relancer() {
        relancer(retenues);
    }

    /** Relance la première erreur de la liste, les suivantes attachées comme erreurs supprimées ; sans effet si vide. */
    public static void relancer(List<RuntimeException> erreurs) {
        if (erreurs.isEmpty()) {
            return;
        }
        RuntimeException premiere = erreurs.get(0);
        erreurs.subList(1, erreurs.size()).forEach(premiere::addSuppressed);
        signalerJournalisee(premiere);
        throw premiere;
    }

    /** Signale qu'une erreur est journalisée avec sa pile : elle ne l'est pas une seconde fois. */
    public static void signalerJournalisee(Throwable erreur) {
        JOURNALISEES.add(erreur);
    }

    /** Vrai si la pile de cette erreur est déjà journalisée. */
    public static boolean dejaJournalisee(Throwable erreur) {
        return JOURNALISEES.contains(erreur);
    }

    /**
     * Journalise au niveau erreur l'échec d'une unité : avec la pile, sauf si une frontière intérieure l'a déjà
     * écrite ; seuls le contexte et le type de l'erreur le sont alors.
     *
     * @param contexte description de l'échec, au format {@link String#format}
     */
    public static void journaliser(Logger journal, RuntimeException erreur, String contexte, Object... parametres) {
        if (dejaJournalisee(erreur)) {
            journal.errorf("%s : %s", String.format(contexte, parametres), erreur.getClass().getName());
        } else {
            journal.errorf(erreur, contexte, parametres);
        }
    }
}
