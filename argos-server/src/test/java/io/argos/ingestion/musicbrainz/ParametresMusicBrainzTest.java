package io.argos.ingestion.musicbrainz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

/**
 * Configuration de la source MusicBrainz : adresse en https, http admis vers la machine locale seulement (ENT-19) ; une
 * adresse refusée arrête la création des paramètres, donc le démarrage ({@code @Startup}), avec un message qui nomme la
 * propriété sans reprendre l'adresse. Le contrôle vaut avec ou sans contact.
 */
class ParametresMusicBrainzTest {

    private static final String PROPRIETE = "argos.entites.musicbrainz.url";
    private static final Optional<String> CONTACT = Optional.of("exploitation@exemple.test");

    private static ParametresMusicBrainz parametres(String adresse, Optional<String> contact) {
        return new ParametresMusicBrainz(adresse, contact, "1.2.3", Duration.ofSeconds(1), 1024, Duration.ofSeconds(1),
                Duration.ofSeconds(3), 10);
    }

    private static void refusee(String adresse) {
        for (Optional<String> contact : List.of(CONTACT, Optional.<String>empty())) {
            IllegalArgumentException refus = assertThrows(IllegalArgumentException.class, () -> parametres(adresse, contact),
                    adresse);
            assertTrue(refus.getMessage().startsWith(PROPRIETE + " : "), refus.getMessage());
            assertFalse(refus.getMessage().contains(adresse), refus.getMessage());
        }
    }

    /** ENT-19-S2 : une adresse en http vers un hôte distant est refusée, y compris un hôte qui commence par localhost. */
    @Test
    void ent19S2UneAdresseHttpDistanteEstRefusee() {
        refusee("http://10.0.0.5/ws/2");
        refusee("http://localhost.exemple.test/ws/2");
    }

    /** ENT-19-S3 : une adresse sans schéma web ou sans hôte est refusée. */
    @Test
    void ent19S3UneAdresseSansSchemaWebOuSansHoteEstRefusee() {
        for (String adresse : List.of("ftp://exemple.test/x", "file:///etc/passwd", "musicbrainz.org/ws/2")) {
            refusee(adresse);
        }
    }

    /** ENT-19-S4 et S5 : http vers la machine locale et l'adresse livrée sont admis, avec ou sans contact. */
    @Test
    void ent19S4S5LaMachineLocaleEtLAdresseLivreeSontAdmises() {
        for (String adresse : List.of("http://localhost:8080/ws/2", "http://127.0.0.1:9000/ws/2", "http://[::1]:9000/ws/2",
                "https://musicbrainz.org/ws/2")) {
            assertTrue(parametres(adresse, CONTACT).configure(), adresse);
            assertFalse(parametres(adresse, Optional.empty()).configure(), adresse);
        }
        assertEquals("https://musicbrainz.org/ws/2", parametres("https://musicbrainz.org/ws/2//", CONTACT).base());
    }

    @Test
    void unContactAvecParentheseEstRefuse() {
        assertThrows(IllegalArgumentException.class, () -> parametres("https://musicbrainz.org/ws/2", Optional.of("a(b)")));
    }
}
