package io.argos.observabilite;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import org.jboss.logging.Logger;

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
