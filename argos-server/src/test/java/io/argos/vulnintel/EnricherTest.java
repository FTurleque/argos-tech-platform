package io.argos.vulnintel;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.commun.ErreurBase;
import io.argos.testsupport.DataSourceEnPanne;

/** Enrichisseur (COL-04) : ses lectures échouent proprement sur une base injoignable, ses méthodes reçoivent l'instant. */
class EnricherTest {

    private static final Instant INSTANT_FIXE = Instant.parse("2026-12-08T10:15:30Z");

    /** File qui retient l'instant et les arguments reçus au lieu d'écrire en base. */
    private static final class FileEnregistreuse extends FileEnrichissement {
        UUID signalDemande;
        Instant instantDemande;
        Instant instantRattrapage;
        int limiteRattrapage;
        RuntimeException panne;

        @Override
        public void demander(UUID signalId, Instant maintenant) {
            if (panne != null) {
                throw panne;
            }
            signalDemande = signalId;
            instantDemande = maintenant;
        }

        @Override
        public int rattraper(Instant maintenant, int limite) {
            instantRattrapage = maintenant;
            limiteRattrapage = limite;
            return 3;
        }
    }

    @Test
    void lecturesDeLEnrichisseurEnEchecSurBaseInjoignable() {
        Enricher enrichisseur = new Enricher();
        enrichisseur.dataSource = DataSourceEnPanne.creer();

        assertThrows(ErreurBase.class, () -> enrichisseur.forSignal(UUID.randomUUID()));
    }

    @Test
    void laMiseEnFileTransmetLInstantRecu() {
        FileEnregistreuse file = new FileEnregistreuse();
        Enricher enrichisseur = new Enricher();
        enrichisseur.file = file;
        UUID signalId = UUID.randomUUID();

        enrichisseur.mettreEnFile(signalId, INSTANT_FIXE);

        assertEquals(signalId, file.signalDemande);
        assertEquals(INSTANT_FIXE, file.instantDemande);
    }

    @Test
    void uneMiseEnFileEnEchecNInterrompPasLEnregistrement() {
        FileEnregistreuse file = new FileEnregistreuse();
        file.panne = new ErreurBase("file indisponible", new IllegalStateException("base injoignable"));
        Enricher enrichisseur = new Enricher();
        enrichisseur.file = file;

        assertDoesNotThrow(() -> enrichisseur.mettreEnFile(UUID.randomUUID(), INSTANT_FIXE));
    }

    @Test
    void leRattrapageTransmetLInstantEtLaLimiteRecus() {
        FileEnregistreuse file = new FileEnregistreuse();
        Enricher enrichisseur = new Enricher();
        enrichisseur.file = file;

        assertEquals(3, enrichisseur.retryMissing(INSTANT_FIXE, 25));

        assertEquals(INSTANT_FIXE, file.instantRattrapage);
        assertEquals(25, file.limiteRattrapage);
    }
}
