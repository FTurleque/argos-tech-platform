package io.argos.impact;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import io.argos.impact.ActionMiseAJour.Atteinte;
import io.argos.impact.ActionMiseAJour.Utilisation;
import io.argos.impact.MatchRules.Level;
import io.argos.signal.AffectedPackage;
import io.argos.signal.AffectedPackage.VersionRange;

/**
 * Action de mise à jour d'un avis pour un paquet utilisé (PRF-11-S8, S10, S11) et cohérence avec le niveau de l'impact
 * enregistré (RM-3) : fonction pure, sans base.
 */
class ActionMiseAJourTest {

    private static final int BORNE = 10;
    /** Version d'un composant impacté que l'inventaire ne donne pas. */
    private static final String INCONNUE = "";

    private static VersionRange plage(String introduite, String corrigee) {
        return new VersionRange("ECOSYSTEM", introduite, corrigee, null);
    }

    private static AffectedPackage paquet(boolean purlDeclare, VersionRange... plages) {
        return new AffectedPackage("pkg:maven/org.exemple/veille", purlDeclare, "Maven", "org.exemple:veille",
                List.of(plages), List.of());
    }

    private static Optional<String> consigne(List<Utilisation> utilisations, VersionRange... plages) {
        return ActionMiseAJour.consigne("org.exemple:veille", List.of(paquet(true, plages)), utilisations, BORNE);
    }

    private static List<Utilisation> versions(Level niveau, String... versions) {
        return Arrays.stream(versions).map(version -> new Utilisation(niveau, version)).toList();
    }

    @Test
    void prf11S11VersionUtiliseeInconnueConsigneDeVerification() {
        assertEquals(Optional.of("Vérifier la version de org.exemple:veille : corrigée en 1.3.0."),
                consigne(versions(Level.A_VERIFIER, INCONNUE), plage("0", "1.3.0")));
    }

    @Test
    void prf11S11VersionUtiliseeIllisibleConsigneDeVerification() {
        assertEquals(Optional.of("Vérifier la version de org.exemple:veille : corrigée en 1.3.0."),
                consigne(versions(Level.A_VERIFIER, "release-candidate"), plage("0", "1.3.0")));
    }

    @Test
    void prf11S11PlusieursVersionsCorrigeesAVerifier() {
        assertEquals(Optional.of(
                "Vérifier la version de org.exemple:veille : corrigée en 2.12.4 ou 2.15.0, selon la branche."),
                consigne(versions(Level.A_VERIFIER, INCONNUE), plage("2.0.0", "2.12.4"), plage("2.13.0", "2.15.0")));
    }

    @Test
    void prf11S11VersionsCorrigeesNonDetailleesComptees() {
        VersionRange[] branches = IntStream.rangeClosed(1, 12).mapToObj(rang -> plage(rang + ".0", rang + ".9"))
                .toArray(VersionRange[]::new);

        assertEquals(Optional.of("Vérifier la version de org.exemple:veille : corrigée en 3.9 ou 4.9 ou 5.9 ou 6.9 ou 7.9"
                + " ou 8.9 ou 9.9 ou 10.9 ou 11.9 ou 12.9, ou l'une de 2 autres, selon la branche."),
                consigne(versions(Level.A_VERIFIER, INCONNUE), branches));
    }

    @Test
    void versionsLisiblesToutesHorsDAtteinteSansAction() {
        assertEquals(Optional.empty(), consigne(versions(Level.A_VERIFIER, "2.0.0"), plage("0", "1.3.0")));
    }

    @Test
    void versionInconnueACoteDUneVersionHorsDAtteinteAVerifier() {
        assertEquals(Optional.of("Vérifier la version de org.exemple:veille : corrigée en 1.3.0."),
                consigne(versions(Level.A_VERIFIER, INCONNUE, "2.0.0"), plage("0", "1.3.0")));
    }

    @Test
    void uneVersionToucheeParmiPlusieursSuffitALaMiseAJour() {
        assertEquals(Optional.of("Mettre org.exemple:veille à la version 1.3.0."),
                consigne(versions(Level.A_VERIFIER, "release-candidate", "1.2.0"), plage("0", "1.3.0")));
    }

    /** RM-3 : un impact EXACT dit la version touchée, même si l'avis modifié depuis ne la touche plus. */
    @Test
    void rm3ImpactExactConsigneDeMiseAJourMemeSiLAvisAChange() {
        assertEquals(Optional.of("Mettre org.exemple:veille à la version 1.7.0."),
                consigne(versions(Level.EXACT, "1.2.0"), plage("1.5.0", "1.7.0")));
    }

    @Test
    void rm3ImpactProbableConsigneDeMiseAJour() {
        assertEquals(Optional.of("Mettre org.exemple:veille à la version 1.3.0."),
                consigne(versions(Level.PROBABLE, "1.2.0"), plage("0", "1.3.0")));
    }

    /** RM-3 : A_VERIFIER à plage non concluante (version inconnue) : consigne de vérification. */
    @Test
    void rm3ImpactAVerifierAPlageNonConcluanteConsigneDeVerification() {
        assertEquals(Atteinte.INDETERMINEE,
                ActionMiseAJour.atteinte(List.of(paquet(true, plage("0", "1.3.0"))), versions(Level.A_VERIFIER, INCONNUE)));
        assertTrue(consigne(versions(Level.A_VERIFIER, INCONNUE), plage("0", "1.3.0")).orElseThrow().startsWith("Vérifier"));
    }

    /** RM-3 : A_VERIFIER parce que le PURL n'est pas déclaré, version dans la plage : établie touchée, mise à jour. */
    @Test
    void rm3ImpactAVerifierDontLaVersionEstDansLaPlageSansPurlDeclare() {
        List<AffectedPackage> entrees = List.of(paquet(false, plage("0", "1.3.0")));

        assertEquals(Atteinte.TOUCHEE, ActionMiseAJour.atteinte(entrees, versions(Level.A_VERIFIER, "1.2.0")));
        assertEquals(Optional.of("Mettre org.exemple:veille à la version 1.3.0."),
                ActionMiseAJour.consigne("org.exemple:veille", entrees, versions(Level.A_VERIFIER, "1.2.0"), BORNE));
    }

    /** Une plage de révisions n'est pas une version, quelle que soit la casse de son type. */
    @Test
    void plageDeRevisionsEnMinusculesSansConsigne() {
        assertEquals(Optional.empty(),
                consigne(versions(Level.EXACT, "1.2.0"), new VersionRange("git", "0", "3f2a9c1", null)));
    }

    @Test
    void sansVersionCorrigeeAucuneConsigne() {
        assertEquals(Optional.empty(), consigne(versions(Level.EXACT, "1.2.0"), plage("1.0.0", null)));
    }
}
