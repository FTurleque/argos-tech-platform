package io.argos.vulnintel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.JeuImpacts;
import io.argos.testsupport.JeuImpacts.Rangs;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Rattrapage d'enrichissement sur plus d'une page de signaux à alias CVE : la limite demandée est respectée à travers
 * les pages lues au module {@code signal}, et un signal sans alias CVE n'est jamais placé en file.
 */
@QuarkusTest
class RattrapageEnrichissementTest {

    private static final int AVEC_CVE = FileEnrichissement.PAGE_CANDIDATS + 5;
    private static final int LIMITE = FileEnrichissement.PAGE_CANDIDATS + 2;

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuImpacts jeu;

    @Inject
    FileEnrichissement file;

    @Test
    void rattrapageParPagesJusquALaLimite() {
        baseDeTest.reset();
        jeu.avis("GHSA-RATTRAPAGE", new Rangs(1, AVEC_CVE));
        jeu.avis("GHSA-SANS-CVE", new Rangs(1, 3));
        baseDeTest.exec("INSERT INTO signal_alias (signal_id, alias) SELECT id, 'CVE-2099-' || row_number() OVER ()"
                + " FROM signal WHERE external_id LIKE 'GHSA-RATTRAPAGE-%'");

        assertEquals(LIMITE, file.rattraper(Instant.now(), LIMITE));
        assertEquals(AVEC_CVE - LIMITE, file.rattraper(Instant.now(), LIMITE), "le reste au passage suivant");

        assertEquals(AVEC_CVE, baseDeTest.count("SELECT count(*) FROM enrichissement_attente"));
        assertEquals(0, file.rattraper(Instant.now(), LIMITE));
    }
}
