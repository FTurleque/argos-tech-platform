package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.eclipse.microprofile.config.Config;
import org.junit.jupiter.api.Test;

import io.smallrye.config.SmallRyeConfigBuilder;

/** Lecture de la limite de débit d'une ressource : clé propre à la ressource, soixante requêtes par minute à défaut. */
class RessourceLimiteeParCompteTest {

    private static final String CLE = "argos.essai.debit.requetes-par-minute";

    private static final class RessourceEssai extends RessourceLimiteeParCompte {

        RessourceEssai(Config configuration) {
            super(CLE);
            this.configuration = configuration;
        }
    }

    private static RessourceEssai ressource(String cle, String valeur) {
        SmallRyeConfigBuilder constructeur = new SmallRyeConfigBuilder();
        if (valeur != null) {
            constructeur.withDefaultValue(cle, valeur);
        }
        return new RessourceEssai(constructeur.build());
    }

    /** Sans réglage, la limite est celle par défaut. */
    @Test
    void sansReglageLaLimiteEstCelleParDefaut() {
        assertDoesNotThrow(() -> ressource(CLE, null).initialiserLimite());
    }

    /** Une valeur entière de la clé de la ressource est admise. */
    @Test
    void uneValeurEntiereEstAdmise() {
        assertDoesNotThrow(() -> ressource(CLE, "7").initialiserLimite());
    }

    /** Une valeur non entière est refusée, nommant la clé en cause : au démarrage, la ressource étant chargée à l'amorçage. */
    @Test
    void uneValeurNonEntiereEstRefusee() {
        IllegalArgumentException refus = assertThrows(IllegalArgumentException.class,
                () -> ressource(CLE, "abc").initialiserLimite());
        org.junit.jupiter.api.Assertions.assertTrue(refus.getMessage().contains(CLE), refus.getMessage());
    }

    /** Une limite nulle est refusée : aucune requête ne passerait. */
    @Test
    void uneLimiteNulleEstRefusee() {
        assertThrows(IllegalArgumentException.class, () -> ressource(CLE, "0").initialiserLimite());
    }
}
