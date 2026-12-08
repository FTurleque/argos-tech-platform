package io.argos.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/** Lecture d'une ressource JSON du catalogue et copie tolérante des listes d'une fiche ou d'un manifeste. */
class LectureCatalogueTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void uneRessourcePresenteEstLueSelonLeTypeDemande() throws IOException {
        Map<?, ?> fiche = LectureCatalogue.ressource(MAPPER, "catalog/sujets/java.json", Map.class);

        assertEquals("java", fiche.get("identifiant"));
    }

    @Test
    void uneRessourceAbsenteLeveUneAbsenceDeFichier() {
        FileNotFoundException absente = assertThrows(FileNotFoundException.class,
                () -> LectureCatalogue.ressource(MAPPER, "catalog/sujets/inexistant.json", Map.class));

        assertTrue(absente.getMessage().contains("catalog/sujets/inexistant.json"));
    }

    @Test
    void uneListeAbsenteDonneUneListeVide() {
        assertTrue(LectureCatalogue.copie(null).isEmpty());
    }

    @Test
    void uneListeAvecUnElementNulEstCopieeSansLeRefuser() {
        List<String> source = new ArrayList<>(Arrays.asList("a", null));

        List<String> copie = LectureCatalogue.copie(source);
        source.add("ajoutee apres la copie");

        assertEquals(Arrays.asList("a", null), copie);
        assertThrows(UnsupportedOperationException.class, () -> copie.add("refusee"));
        assertNotNull(LectureCatalogue.copie(List.of()));
    }
}
