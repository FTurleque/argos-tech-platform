package io.argos.aigateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import jakarta.enterprise.inject.Vetoed;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.aigateway.heimdall.FournisseurHeimdall;
import io.argos.aigateway.ollama.FournisseurOllama;

/**
 * Choix du fournisseur par tâche : HEIMDALL, quand il est actif, ne sert que les trois tâches de résumé ; Ollama sert
 * toutes les autres, et toutes les tâches quand HEIMDALL est désactivé (retour arrière par la seule configuration, T10).
 */
class FournisseurModeleParTacheTest {

    private static final List<String> TACHES_RESUME = List.of(RegistrePrompts.RESUME_ALERTE, RegistrePrompts.RESUME_ACTUALITE,
            RegistrePrompts.RESUME_AVIS);
    private static final List<String> AUTRES_TACHES = List.of(RegistrePrompts.ANALYSE_CORRELATION,
            RegistrePrompts.FICHE_REGLEMENTAIRE, RegistrePrompts.DOMAINE_REGLEMENTAIRE, RegistrePrompts.SUGGESTION_STANDARD);

    private DoubleOllama ollama;
    private DoubleHeimdall heimdall;
    private FournisseurModeleParTache aiguillage;

    /** Ollama simulé : tâches reçues. Écarté de CDI : une doublure ne doit pas devenir un second bean du fournisseur. */
    @Vetoed
    private static final class DoubleOllama extends FournisseurOllama {

        private final List<String> recues = new ArrayList<>();

        @Override
        public Reponse executer(Requete requete) {
            recues.add(requete.tache());
            return reponse("OLLAMA");
        }
    }

    /** HEIMDALL simulé : activation réglable, tâches reçues, panne programmable. Écarté de CDI comme la doublure d'Ollama. */
    @Vetoed
    private static final class DoubleHeimdall extends FournisseurHeimdall {

        private final List<String> recues = new ArrayList<>();
        private boolean actif;
        private IOException panne;

        @Override
        public boolean actif() {
            return actif;
        }

        @Override
        public Reponse executer(Requete requete) throws IOException {
            recues.add(requete.tache());
            if (panne != null) {
                throw panne;
            }
            return reponse("HEIMDALL");
        }
    }

    private static FournisseurModele.Reponse reponse(String modele) {
        return new FournisseurModele.Reponse("{\"resume\": \"Résumé.\"}", modele, 0, 0, BigDecimal.ZERO);
    }

    private static FournisseurModele.Requete requete(String tache) {
        return new FournisseurModele.Requete(tache, "qwen2.5:1.5b", "Consignes.", "<donnees></donnees>", Map.of(), 400);
    }

    @BeforeEach
    void preparer() {
        ollama = new DoubleOllama();
        heimdall = new DoubleHeimdall();
        aiguillage = new FournisseurModeleParTache();
        aiguillage.ollama = ollama;
        aiguillage.heimdall = heimdall;
    }

    /** Par défaut HEIMDALL est désactivé : aucune tâche ne lui parvient. */
    @Test
    void heimdallDesactiveToutVaAOllama() throws Exception {
        for (String tache : List.of(TACHES_RESUME, AUTRES_TACHES).stream().flatMap(List::stream).toList()) {
            assertEquals("OLLAMA", aiguillage.executer(requete(tache)).modele(), tache);
            assertEquals("OLLAMA", aiguillage.nom(tache), tache);
        }
        assertTrue(heimdall.recues.isEmpty());
        assertEquals(TACHES_RESUME.size() + AUTRES_TACHES.size(), ollama.recues.size());
    }

    /** HEIMDALL actif : les trois résumés vont à HEIMDALL, les quatre autres tâches restent sur Ollama direct. */
    @Test
    void heimdallActifNeSertQueLesTroisResumes() throws Exception {
        heimdall.actif = true;

        for (String tache : TACHES_RESUME) {
            assertEquals("HEIMDALL", aiguillage.executer(requete(tache)).modele(), tache);
            assertEquals("HEIMDALL", aiguillage.nom(tache), tache);
        }
        for (String tache : AUTRES_TACHES) {
            assertEquals("OLLAMA", aiguillage.executer(requete(tache)).modele(), tache);
            assertEquals("OLLAMA", aiguillage.nom(tache), tache);
        }
        assertEquals(TACHES_RESUME, heimdall.recues);
        assertEquals(AUTRES_TACHES, ollama.recues);
    }

    /** T10 : le même aiguillage revient à Ollama dès que l'activation est retirée, sans autre changement. */
    @Test
    void retourArriereParLaSeuleActivation() throws Exception {
        heimdall.actif = true;
        aiguillage.executer(requete(RegistrePrompts.RESUME_AVIS));
        assertEquals(1, heimdall.recues.size());

        heimdall.actif = false;
        aiguillage.executer(requete(RegistrePrompts.RESUME_AVIS));

        assertEquals(1, heimdall.recues.size(), "HEIMDALL ne reçoit plus rien");
        assertEquals(List.of(RegistrePrompts.RESUME_AVIS), ollama.recues);
    }

    /** Aucun repli : une panne de HEIMDALL remonte telle quelle, Ollama ne reçoit rien. */
    @Test
    void aucunRepliVersOllamaApresUnePanneDeHeimdall() {
        heimdall.actif = true;
        IOException panne = new IOException("HEIMDALL a répondu 503");
        heimdall.panne = panne;

        assertSame(panne, assertThrows(IOException.class, () -> aiguillage.executer(requete(RegistrePrompts.RESUME_ALERTE))));

        assertTrue(ollama.recues.isEmpty());
        assertEquals(List.of(RegistrePrompts.RESUME_ALERTE), heimdall.recues);
    }
}
