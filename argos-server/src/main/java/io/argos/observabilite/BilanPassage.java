package io.argos.observabilite;

import java.util.List;

/**
 * Bilan d'un passage sur des unités indépendantes : résultats des unités traitées et erreurs imprévues retenues, que le
 * point d'entrée du passage relance (arc42 §8.5, règle 2).
 */
public record BilanPassage<T>(List<T> resultats, List<RuntimeException> erreursImprevues) {

    public BilanPassage {
        resultats = List.copyOf(resultats);
        erreursImprevues = List.copyOf(erreursImprevues);
    }

    /** Relance la première erreur imprévue du passage ; sans effet s'il n'y en a pas. */
    public void relancerErreurImprevue() {
        ErreursImprevues.relancer(erreursImprevues);
    }
}
