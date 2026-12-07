package io.argos.architecture.exemples.api;

import java.util.Optional;

import io.argos.impact.MatchRules;
import io.argos.signal.AffectedPackage;

/** Exemple refusé par la règle RM-2 : une classe d'API qui applique elle-même la règle de rapprochement. */
public final class ApiAppelantLaRegleDeRapprochement {

    private ApiAppelantLaRegleDeRapprochement() {
    }

    public static Optional<Boolean> touchee(AffectedPackage paquet, String version) {
        return MatchRules.versionAffected(paquet, version);
    }
}
