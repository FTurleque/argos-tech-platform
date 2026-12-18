package io.argos.ingestion.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.ReglagesDeSources;

/**
 * Adresse de la source TMDB (ENT-19) : https exigé, http admis vers la machine locale seulement ; une adresse refusée arrête
 * la création du client, donc le démarrage ({@code @Startup}), avec un message qui nomme la propriété sans reprendre
 * l'adresse. Le contrôle vaut avec ou sans clé d'API : le jeton de lecture ne part jamais en clair vers un hôte distant.
 */
class AdresseTmdbTest {

    private static final String PROPRIETE = "argos.entites.tmdb.url";
    private static final Optional<String> CLE = Optional.of("cle-secrete-de-test-0123456789");

    private static ClientTmdb client(String adresse, Optional<String> cle) {
        return new ClientTmdb(ReglagesDeSources.tmdb(adresse, cle).configuration(),
                new HorlogeReglable(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC), new EtatTmdb());
    }

    private static void refusee(String adresse) {
        for (Optional<String> cle : List.of(CLE, Optional.<String>empty())) {
            IllegalArgumentException refus = assertThrows(IllegalArgumentException.class, () -> client(adresse, cle), adresse);
            assertTrue(refus.getMessage().startsWith(PROPRIETE + " : "), refus.getMessage());
            assertFalse(refus.getMessage().contains(adresse), refus.getMessage());
        }
    }

    /** ENT-19-S1 : une adresse en http vers un hôte distant est refusée, avec ou sans clé. */
    @Test
    void ent19S1UneAdresseHttpDistanteEstRefusee() {
        refusee("http://api.themoviedb.org/3");
        refusee("http://localhost.exemple.test/3");
    }

    /** ENT-19-S3 : une adresse sans schéma web ou sans hôte est refusée. */
    @Test
    void ent19S3UneAdresseSansSchemaWebOuSansHoteEstRefusee() {
        for (String adresse : List.of("ftp://exemple.test/x", "file:///etc/passwd", "api.themoviedb.org/3", "https:///3",
                "https://exem ple.test/3")) {
            refusee(adresse);
        }
    }

    /** ENT-19-S4 et S5 : http vers la machine locale et l'adresse livrée sont admis. */
    @Test
    void ent19S4S5LaMachineLocaleEtLAdresseLivreeSontAdmises() {
        for (String adresse : List.of("http://localhost:8080/3", "http://127.0.0.1:9000/3", "http://[::1]:9000/3",
                "https://api.themoviedb.org/3")) {
            assertTrue(client(adresse, CLE).configure(), adresse);
            assertFalse(client(adresse, Optional.empty()).configure(), adresse);
        }
        assertEquals("ClientTmdb[configure=true]", client("https://api.themoviedb.org/3/", CLE).toString());
    }
}
