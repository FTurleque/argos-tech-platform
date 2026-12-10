package io.argos.ingestion.francetravail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.Test;

/**
 * Configuration de la source France Travail (EMP-04) : adresses en http ou https, chemins des ressources contrôlés, aucun secret
 * dans la représentation.
 */
class ParametresMarcheTravailTest {

    private static final String JETON = "https://auth.exemple.test/jeton";
    private static final String BASE = "https://api.exemple.test/marche/";

    private static ParametresMarcheTravail parametres(String ressources) {
        return new ParametresMarcheTravail(Optional.of(JETON), Optional.of(BASE), Optional.empty(), Optional.of("identifiant"),
                Optional.of("secret-de-test"), Optional.ofNullable(ressources), Duration.ofSeconds(5), 1024, 8);
    }

    @Test
    void lesRessourcesSontLuesEtLAdresseEstFormee() {
        ParametresMarcheTravail parametres = parametres(" EMBAUCHES = /embauches/{rome}/{territoire} ;"
                + "DYNAMIQUE_EMPLOI=/dynamique/{territoire}/{rome}");

        assertTrue(parametres.configure());
        assertTrue(parametres.ressourceReglee(IndicateurMarche.EMBAUCHES));
        assertFalse(parametres.ressourceReglee(IndicateurMarche.SALAIRE_PROPOSE));
        assertEquals("https://api.exemple.test/marche/embauches/M1805/DEP-69",
                parametres.adresse(IndicateurMarche.EMBAUCHES, "M1805", "DEP-69"));
        assertEquals("https://api.exemple.test/marche/dynamique/FR/M1805",
                parametres.adresse(IndicateurMarche.DYNAMIQUE_EMPLOI, "M1805", "FR"));
    }

    @Test
    void sansAdresseNiIdentifiantLaSourceNEstPasConfiguree() {
        assertFalse(new ParametresMarcheTravail(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Duration.ofSeconds(5), 1024, 8).configure());
        assertFalse(new ParametresMarcheTravail(Optional.of(JETON), Optional.of(BASE), Optional.empty(), Optional.of("identifiant"),
                Optional.empty(), Optional.empty(), Duration.ofSeconds(5), 1024, 8).configure());
    }

    @Test
    void uneAdresseHorsHttpEstRefusee() {
        for (String adresse : new String[] {"ftp://exemple.test/x", "file:///etc/passwd", "exemple.test/api", "javascript:1"}) {
            assertThrows(IllegalArgumentException.class, () -> new ParametresMarcheTravail(Optional.of(adresse), Optional.of(BASE),
                    Optional.empty(), Optional.of("identifiant"), Optional.of("secret"), Optional.empty(),
                    Duration.ofSeconds(5), 1024, 8), adresse);
        }
    }

    /** Le secret du client part dans le corps de la demande de jeton : http n'est admis que vers la machine locale. */
    @Test
    void httpNEstAdmisQueVersLaMachineLocale() {
        for (String adresse : new String[] {"http://auth.exemple.test/jeton", "http://10.0.0.5/jeton"}) {
            assertThrows(IllegalArgumentException.class, () -> new ParametresMarcheTravail(Optional.of(adresse), Optional.of(BASE),
                    Optional.empty(), Optional.of("identifiant"), Optional.of("secret"), Optional.empty(),
                    Duration.ofSeconds(5), 1024, 8), adresse);
            assertThrows(IllegalArgumentException.class, () -> new ParametresMarcheTravail(Optional.of(JETON), Optional.of(adresse),
                    Optional.empty(), Optional.of("identifiant"), Optional.of("secret"), Optional.empty(),
                    Duration.ofSeconds(5), 1024, 8), adresse);
        }
        for (String adresse : new String[] {"http://localhost:8080/jeton", "http://127.0.0.1:9000/jeton"}) {
            assertTrue(new ParametresMarcheTravail(Optional.of(adresse), Optional.of(BASE), Optional.empty(),
                    Optional.of("identifiant"), Optional.of("secret"), Optional.empty(), Duration.ofSeconds(5), 1024, 8).configure());
        }
    }

    @Test
    void uneListeDeRessourcesInvalideEstRefusee() {
        for (String liste : new String[] {"EMBAUCHES", "INCONNU=/x", "EMBAUCHES=http://ailleurs.test/x", "EMBAUCHES=x/{rome}",
                "EMBAUCHES=/a/../b", "EMBAUCHES=/a?b=c", "EMBAUCHES=/a/{autre}", "EMBAUCHES=/a;EMBAUCHES=/b"}) {
            assertThrows(IllegalArgumentException.class, () -> parametres(liste), liste);
        }
    }

    @Test
    void laRepresentationNeContientNiIdentifiantNiSecret() {
        String texte = parametres("EMBAUCHES=/e/{rome}").toString();

        assertFalse(texte.contains("secret-de-test"));
        assertFalse(texte.contains("identifiant"));
        assertFalse(texte.contains("exemple.test"));
    }
}
