package io.argos.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Contrôle commun des adresses de source (ENT-19, EMP-04) : https exigé, http admis vers la machine locale seulement, message
 * qui nomme la propriété sans reprendre l'adresse.
 */
class AdresseSourceTest {

    private static final String PROPRIETE = "argos.source.url";

    private static String refus(String adresse) {
        return assertThrows(IllegalArgumentException.class, () -> AdresseSource.exigerAdresseSure(PROPRIETE, adresse), adresse)
                .getMessage();
    }

    @Test
    void httpVersUnHoteDistantEstRefuse() {
        for (String adresse : List.of("http://api.exemple.test/3", "http://10.0.0.5/ws/2", "http://localhost.exemple.test/x",
                "http://127.0.0.2/x", "http://localhost@exemple.test/x", "http://exemple.test#@localhost",
                "http://exemple.test?@127.0.0.1", "http://LOCALHOST/x", "http://[0:0:0:0:0:0:0:1]/x")) {
            assertEquals(PROPRIETE + " : https attendu, http n'est admis que vers la machine locale", refus(adresse));
        }
    }

    @Test
    void uneAdresseSansSchemaWebSansHoteOuMalFormeeEstRefusee() {
        for (String adresse : List.of("ftp://exemple.test/x", "file:///etc/passwd", "exemple.test/api", "javascript:1",
                "https:///chemin", "https://exem ple.test/x", "", "HTTP://localhost/x")) {
            assertEquals(PROPRIETE + " : adresse http ou https attendue", refus(adresse));
        }
    }

    @Test
    void unRefusNeRattacheNiLAdresseNiSonErreurDAnalyse() {
        IllegalArgumentException refus = assertThrows(IllegalArgumentException.class,
                () -> AdresseSource.exigerAdresseSure(PROPRIETE, "https://exem ple.test/x"));
        assertNull(refus.getCause());
        assertFalse(refus.getMessage().contains("exem"), refus.getMessage());
    }

    @Test
    void httpsEtHttpVersLaMachineLocaleSontAdmis() {
        for (String adresse : List.of("https://api.exemple.test/3", "https://10.0.0.5:8443/ws/2", "http://localhost:8080/3",
                "http://127.0.0.1:9000/ws/2", "http://[::1]:9000/ws/2")) {
            assertEquals(adresse, AdresseSource.exigerAdresseSure(PROPRIETE, adresse));
        }
    }
}
