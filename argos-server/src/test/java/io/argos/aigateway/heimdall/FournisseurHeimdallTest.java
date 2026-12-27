package io.argos.aigateway.heimdall;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.ServerSocket;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.aigateway.FournisseurModele;
import io.argos.aigateway.FournisseurModele.PanneComptee;
import io.argos.aigateway.FournisseurModele.RefusAvantInference;
import io.argos.commun.http.LectureTropLongue;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.ServeurCorpsInterrompu;
import io.argos.testsupport.ServeurHttpSimule;
import io.argos.testsupport.ServeurHttpSimule.Stub;

/**
 * Fournisseur HEIMDALL face à un faux HEIMDALL sur la boucle locale ({@code POST /v1/summaries}) : forme de la demande
 * (message, schéma, jeton porteur, corrélation), lecture de {@code output}, refus antérieurs à l'inférence distingués
 * des issues inconnues, aucune répétition, délai, et configuration refusée au démarrage. Corpus synthétique seulement.
 */
class FournisseurHeimdallTest {

    private static final String RESUMES = "/heimdall/v1/summaries";
    private static final String JETON = "jeton-factice-pour-les-tests";
    private static final String TEXTE_SENTINELLE = "sentinelle-metier-xyz";
    private static final Duration DELAI_LONG = Duration.ofSeconds(40);
    private static final Duration DELAI_COURT = Duration.ofMillis(300);
    private static final String REPONSE = "{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\","
            + "\"output\":{\"resume\":\"La bibliothèque ouvre samedi.\"}}";
    private static final List<Integer> REFUS_AVANT_INFERENCE = List.of(400, 401, 403, 413, 415, 422, 429);
    private static final List<Integer> ISSUES_INCONNUES = List.of(302, 404, 500, 502, 503, 504);
    private static final int TEXTE_MAX = 12_000;

    private final ObjectMapper json = new ObjectMapper();
    private ServeurHttpSimule serveur;
    private FournisseurHeimdall fournisseur;

    @BeforeEach
    void demarrer() {
        serveur = ServeurHttpSimule.demarrer();
        fournisseur = nouveau(serveur.base() + "/heimdall/", Optional.of(JETON), DELAI_LONG);
        fournisseur.initialiser();
    }

    @AfterEach
    void arreter() {
        serveur.close();
    }

    private FournisseurHeimdall nouveau(String url, Optional<String> jeton, Duration delai) {
        FournisseurHeimdall heimdall = new FournisseurHeimdall();
        heimdall.active = true;
        heimdall.url = url;
        heimdall.jeton = jeton;
        heimdall.delai = delai;
        heimdall.json = json;
        return heimdall;
    }

    private static FournisseurModele.Requete requete(String message) {
        return new FournisseurModele.Requete("resume-avis", "qwen2.5:1.5b", "Consignes d'ARGOS, non transmises.", message,
                Map.of("type", "object", "properties", Map.of("resume", Map.of("type", "string")),
                        "required", List.of("resume")), 400);
    }

    private static FournisseurModele.Requete requete() {
        return requete("<donnees>\n<donnee nom=\"titre\" classe=\"PUBLIC\">" + TEXTE_SENTINELLE + "</donnee>\n</donnees>");
    }

    private static String entete(ServeurHttpSimule.Received recue, String nom) {
        return recue.headers().entrySet().stream().filter(entree -> entree.getKey().equalsIgnoreCase(nom))
                .flatMap(entree -> entree.getValue().stream()).findFirst().orElse(null);
    }

    /** Demande : le message en {@code text}, le schéma en {@code responseSchema}, rien d'autre ; jeton porteur et corrélation. */
    @Test
    void demandeAuFormatDeHeimdall() throws Exception {
        serveur.programmer(RESUMES, Stub.succes(REPONSE));

        fournisseur.executer(requete());

        List<ServeurHttpSimule.Received> recues = serveur.received(RESUMES);
        assertEquals(1, recues.size());
        ServeurHttpSimule.Received recue = recues.get(0);
        assertEquals("POST", recue.method());
        assertEquals("Bearer " + JETON, entete(recue, "Authorization"));
        assertEquals("application/json", entete(recue, "Content-Type"));
        UUID.fromString(entete(recue, FournisseurHeimdall.ENTETE_CORRELATION));
        JsonNode corps = json.readTree(recue.body());
        assertEquals(2, corps.size(), "text et responseSchema seulement : ni modèle, ni consignes, ni borne de jetons");
        assertEquals(requete().message(), corps.path("text").asText());
        assertEquals("resume", corps.path("responseSchema").path("required").get(0).asText());
        assertFalse(recue.body().contains("Consignes d'ARGOS"));
    }

    /** Deux demandes portent deux corrélations différentes, sans lien avec le contenu. */
    @Test
    void correlationOpaqueEtDifferenteParDemande() throws Exception {
        serveur.programmer(RESUMES, Stub.succes(REPONSE));

        fournisseur.executer(requete());
        fournisseur.executer(requete());

        List<ServeurHttpSimule.Received> recues = serveur.received(RESUMES);
        String premiere = entete(recues.get(0), FournisseurHeimdall.ENTETE_CORRELATION);
        assertNotEquals(premiere, entete(recues.get(1), FournisseurHeimdall.ENTETE_CORRELATION));
        assertFalse(premiere.contains(TEXTE_SENTINELLE));
    }

    /** Réponse : {@code output} est resérialisé en texte JSON pour la validation de la passerelle ; aucun coût ni jeton. */
    @Test
    void sortieResérialiseeEnTexteJson() throws Exception {
        serveur.programmer(RESUMES, Stub.succes(REPONSE));

        FournisseurModele.Reponse reponse = fournisseur.executer(requete());

        assertEquals("{\"resume\":\"La bibliothèque ouvre samedi.\"}", reponse.texte());
        assertEquals("heimdall", reponse.modele());
        assertEquals(0, reponse.jetonsEntree());
        assertEquals(0, reponse.jetonsSortie());
        assertEquals(0, BigDecimal.ZERO.compareTo(reponse.coutEur()));
        assertEquals("HEIMDALL", fournisseur.nom("resume-avis"));
    }

    /** Un refus antérieur à l'inférence (400, 401, 403, 413, 415, 422, 429) est typé : la passerelle rend le quota. */
    @Test
    void refusAvantInferenceTypeParStatut() {
        for (int statut : REFUS_AVANT_INFERENCE) {
            serveur.programmer(RESUMES, Stub.status(statut));

            IOException refus = assertThrows(IOException.class, () -> fournisseur.executer(requete()), "statut " + statut);

            assertInstanceOf(RefusAvantInference.class, refus, "statut " + statut);
            assertTrue(refus.getMessage().contains(Integer.toString(statut)), refus.getMessage());
        }
    }

    /** Statut 429 avec son corps JSON, ou 413 sans corps : même refus typé, le corps n'est pas lu. */
    @Test
    void refusAvecOuSansCorpsReconnuParLeStatut() {
        serveur.programmer(RESUMES, new Stub(429,
                "{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\",\"code\":\"BUSY\"}", Map.of()));
        assertThrows(RefusAvantInference.class, () -> fournisseur.executer(requete()));
        serveur.programmer(RESUMES, Stub.status(413));
        assertThrows(RefusAvantInference.class, () -> fournisseur.executer(requete()));
    }

    /** Toute autre issue (500, 502, 503, 504, redirection, route absente) reste une panne ordinaire : le quota reste compté. */
    @Test
    void autresStatutsSontDesPannesOrdinaires() {
        for (int statut : ISSUES_INCONNUES) {
            serveur.programmer(RESUMES, Stub.status(statut));

            IOException panne = assertThrows(IOException.class, () -> fournisseur.executer(requete()), "statut " + statut);

            assertFalse(panne instanceof RefusAvantInference, "statut " + statut);
        }
    }

    /** Réponse 200 illisible, sans {@code output}, avec un {@code summary} seul ou dont {@code output} n'est pas un objet. */
    @Test
    void reponseIllisibleOuSansOutputEstUnePanne() {
        for (String corps : List.of("pas du JSON", "{}", "{\"requestId\":\"x\",\"summary\":\"Texte.\"}",
                "{\"requestId\":\"x\",\"output\":\"texte\"}", "{\"requestId\":\"x\",\"output\":null}")) {
            serveur.programmer(RESUMES, Stub.succes(corps));

            IOException panne = assertThrows(IOException.class, () -> fournisseur.executer(requete()), corps);

            assertFalse(panne instanceof RefusAvantInference, corps);
        }
    }

    /** Une réponse de plus de 1 Mio est refusée à la lecture. */
    @Test
    void reponseTropVolumineuseRefusee() {
        serveur.programmer(RESUMES, Stub.succes("{\"output\":{\"resume\":\"" + "x".repeat(1024 * 1024) + "\"}}"));

        assertThrows(IOException.class, () -> fournisseur.executer(requete()));
    }

    /** Aucune répétition : une demande en erreur, trop lente ou sans réponse exploitable n'est envoyée qu'une fois. */
    @Test
    void aucuneRepetitionAutomatique() throws Exception {
        for (int statut : List.of(500, 503, 504, 429)) {
            serveur.reset();
            serveur.programmer(RESUMES, Stub.status(statut));
            assertThrows(IOException.class, () -> fournisseur.executer(requete()));
            assertEquals(1, serveur.received(RESUMES).size(), "statut " + statut);
        }
        serveur.reset();
        fournisseur.delai = DELAI_COURT;
        serveur.programmer(RESUMES, Stub.retenue(200, REPONSE, Map.of()));

        assertInstanceOf(HttpTimeoutException.class,
                assertThrows(PanneComptee.class, () -> fournisseur.executer(requete())).getCause());
        serveur.liberer();

        assertEquals(1, serveur.received(RESUMES).size(), "un délai dépassé n'est pas rejoué : HEIMDALL a pu commencer");
    }

    /**
     * Un serveur qui se fige après ses en-têtes ne bloque pas ARGOS : la lecture du corps est interrompue au délai de la
     * demande, comme une panne ordinaire (aucun refus antérieur à l'inférence : HEIMDALL a pu commencer), sans répétition.
     */
    @Test
    @Timeout(30)
    void corpsInterrompuApresLesEnTetesAbandonneAuDelai() throws Exception {
        try (ServeurCorpsInterrompu fige = ServeurCorpsInterrompu.demarrer("{\"output\":{\"resume\":\"La")) {
            FournisseurHeimdall bloque = nouveau(fige.base(), Optional.of(JETON), DELAI_LONG);
            bloque.initialiser();
            bloque.delai = Duration.ofSeconds(1);
            long debut = System.nanoTime();

            IOException erreur = assertThrows(LectureTropLongue.class, () -> bloque.executer(requete()));

            assertFalse(erreur instanceof RefusAvantInference);
            assertTrue(Duration.ofNanos(System.nanoTime() - debut).compareTo(Duration.ofSeconds(10)) < 0);
            assertTrue(fige.connexionFermeeParLeClient(Duration.ofSeconds(10)), "la connexion est fermée");
            assertEquals(1, fige.demandes(), "aucune répétition");
        }
    }

    /** Une redirection n'est jamais suivie : le jeton ne part qu'à l'adresse configurée. */
    @Test
    void redirectionJamaisSuivie() {
        serveur.programmer(RESUMES, new Stub(302, "", Map.of("Location", serveur.base() + "/ailleurs")));

        assertThrows(IOException.class, () -> fournisseur.executer(requete()));

        assertTrue(serveur.received("/ailleurs").isEmpty());
    }

    /** HEIMDALL arrêté : connexion refusée, panne comptée (aucun refus prononcé) dont la cause reste lisible. */
    @Test
    void heimdallArreteDonneUneConnexionRefusee() throws Exception {
        int portFerme;
        try (ServerSocket libre = new ServerSocket(0)) {
            portFerme = libre.getLocalPort();
        }
        FournisseurHeimdall arrete = nouveau("http://127.0.0.1:" + portFerme, Optional.of(JETON), DELAI_LONG);
        arrete.initialiser();

        PanneComptee panne = assertThrows(PanneComptee.class, () -> arrete.executer(requete()));

        assertInstanceOf(ConnectException.class, panne.getCause());
        assertFalse(panne.toString().contains(JETON), panne.toString());
        assertFalse(panne.toString().contains(TEXTE_SENTINELLE), panne.toString());
    }

    /** Un message au-delà du texte maximal de HEIMDALL est refusé sans rien envoyer : le quota est rendu. */
    @Test
    void messageTropLongRefuseSansEnvoi() {
        RefusAvantInference refus = assertThrows(RefusAvantInference.class,
                () -> fournisseur.executer(requete("x".repeat(TEXTE_MAX + 1))));

        assertTrue(serveur.received(RESUMES).isEmpty());
        assertFalse(refus.getMessage().contains("xxxx"), "le message n'est pas recopié dans l'erreur");
        serveur.programmer(RESUMES, Stub.succes(REPONSE));
        assertEquals("{\"resume\":\"La bibliothèque ouvre samedi.\"}",
                assertDoesNotThrow(() -> fournisseur.executer(requete("x".repeat(TEXTE_MAX)))).texte());
    }

    /** Ni le jeton ni le texte métier n'apparaissent dans un message d'erreur ni dans un journal, succès ou échec. */
    @Test
    void niJetonNiTexteDansLesErreursEtLesJournaux() throws Exception {
        try (JournalCapture trace = JournalCapture.demarrer()) {
            for (int statut : List.of(401, 429, 500, 504)) {
                serveur.programmer(RESUMES, Stub.status(statut));
                IOException erreur = assertThrows(IOException.class, () -> fournisseur.executer(requete()));
                assertFalse(erreur.toString().contains(JETON), erreur.toString());
                assertFalse(erreur.toString().contains(TEXTE_SENTINELLE), erreur.toString());
            }
            serveur.programmer(RESUMES, Stub.succes(REPONSE));
            fournisseur.executer(requete());

            assertFalse(trace.contient(JETON), trace.texte());
            assertFalse(trace.contient(TEXTE_SENTINELLE), trace.texte());
        }
    }

    /** Désactivé (valeur par défaut), le fournisseur ne vérifie rien et refuse toute demande qui lui parviendrait. */
    @Test
    void desactiveNeVerifieRienEtRefuseToutAppel() {
        FournisseurHeimdall inactif = nouveau("pas une adresse", Optional.empty(), Duration.ZERO);
        inactif.active = false;

        inactif.initialiser();

        assertFalse(inactif.actif());
        assertThrows(IllegalStateException.class, () -> inactif.executer(requete()));
    }

    /** Actif, HEIMDALL exige une adresse http(s) sans identifiants, un jeton et un délai supérieur à son échéance. */
    @Test
    void configurationIncompleteOuDangereuseRefuseeAuDemarrage() {
        for (String adresse : List.of("ftp://heimdall.test", "http://utilisateur:secret@heimdall.test", "heimdall.test",
                "http://heimdall.test?cle=1", "http://heimdall.test#x")) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> nouveau(adresse, Optional.of(JETON), DELAI_LONG).initialiser(), adresse);
            assertTrue(refus.getMessage().contains("argos.ia.heimdall.url invalide"), refus.getMessage());
        }
        for (Optional<String> jeton : List.of(Optional.<String>empty(), Optional.of(""), Optional.of("   "))) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> nouveau("http://127.0.0.1:8085", jeton, DELAI_LONG).initialiser());
            assertTrue(refus.getMessage().contains("argos.ia.heimdall.jeton"), refus.getMessage());
        }
        for (Duration delai : List.of(DELAI_COURT, Duration.ofSeconds(30))) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> nouveau("http://127.0.0.1:8085", Optional.of(JETON), delai).initialiser());
            assertTrue(refus.getMessage().contains("argos.ia.heimdall.delai"), refus.getMessage());
        }
    }

    /** Un jeton qui ferait échouer l'en-tête (retour à la ligne, espace, accent) est refusé au démarrage sans être cité. */
    @Test
    void jetonAvecCaractereInvisibleRefuseAuDemarrageSansEtreCite() {
        for (String jeton : List.of("ab\ncd", "ab cd", "abé", "ab\tcd")) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> nouveau("http://127.0.0.1:8085", Optional.of(jeton), DELAI_LONG).initialiser());
            assertTrue(refus.getMessage().contains("argos.ia.heimdall.jeton"), refus.getMessage());
            assertFalse(refus.getMessage().contains(jeton), "le jeton n'est pas cité");
        }
        assertDoesNotThrow(() -> nouveau("http://127.0.0.1:8085", Optional.of("  " + JETON + "\n"), DELAI_LONG).initialiser());
    }

    private FournisseurHeimdall avecHotesEnClair(String adresse, String... hotes) {
        FournisseurHeimdall heimdall = nouveau(adresse, Optional.of(JETON), DELAI_LONG);
        heimdall.hotesHttp = Optional.of(List.of(hotes));
        return heimdall;
    }

    /**
     * Un hôte déclaré par l'exploitant (nom de service d'un réseau interne, ou l'alias de l'hôte Docker) est joint en
     * clair ; la casse et les espaces ne comptent pas.
     */
    @Test
    void httpVersUnHoteDeclareAccepte() {
        assertDoesNotThrow(() -> avecHotesEnClair("http://heimdall:8085", "heimdall").initialiser());
        assertDoesNotThrow(() -> avecHotesEnClair("http://HEIMDALL:8085", " Heimdall ").initialiser());
        assertDoesNotThrow(() -> avecHotesEnClair("http://host.docker.internal:8085", "host.docker.internal").initialiser());
        assertDoesNotThrow(() -> avecHotesEnClair("http://heimdall:8085", "autre", "heimdall").initialiser());
    }

    /** La déclaration n'ouvre que les hôtes nommés : un autre hôte, ou aucune déclaration, reste refusé en clair. */
    @Test
    void httpVersUnHoteNonDeclareRefuse() {
        for (FournisseurHeimdall heimdall : List.of(avecHotesEnClair("http://autre:8085", "heimdall"),
                avecHotesEnClair("http://heimdall.test:8085", "heimdall"),
                avecHotesEnClair("http://host.docker.internal:8085", "heimdall"), avecHotesEnClair("http://heimdall:8085"),
                avecHotesEnClair("http://heimdall:8085", " ", ""))) {
            IllegalStateException refus = assertThrows(IllegalStateException.class, heimdall::initialiser, heimdall.url);
            assertTrue(refus.getMessage().contains("argos.ia.heimdall.hotes-http"), refus.getMessage());
        }
    }

    /**
     * Une déclaration qui ouvrirait plus qu'un nom de service (motif, adresse IP, nom pointé, schéma, port) est refusée, y
     * compris une adresse IPv4 écrite en un seul nombre, décimal ou hexadécimal, sans point (IAG-13-S3).
     */
    @Test
    void declarationTropLargeRefuseeAuDemarrage() {
        for (String declaration : List.of("*", "*.test", "heimdall.test", "192.168.1.20", "10.0.0.5", "[::1]", "http://heimdall",
                "heimdall:8085", "heimdall/", "-heimdall", "heimdall-", "he imdall", "3232235796", "2130706433", "0xC0A80114",
                "0x7f000001")) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> avecHotesEnClair("http://127.0.0.1:8085", declaration).initialiser(), declaration);
            assertTrue(refus.getMessage().contains("argos.ia.heimdall.hotes-http"), refus.getMessage());
        }
    }

    /** Un nom de service qui contient des chiffres, même en tête, reste déclarable et joint en clair. */
    @Test
    void nomDeServiceAvecDesChiffresAccepte() {
        for (String hote : List.of("heimdall2", "2nas", "0xygene", "10-heimdall")) {
            assertDoesNotThrow(() -> avecHotesEnClair("http://" + hote + ":8085", hote).initialiser(), hote);
        }
    }

    /** L'adresse réglée suit la même règle : une IPv4 en un seul nombre n'est jamais jointe en http, déclarée ou non. */
    @Test
    void adresseReseauEnUnSeulNombreRefuseeEnHttp() {
        for (String hote : List.of("3232235796", "2130706433", "0xC0A80114", "0x7f000001")) {
            for (String declaration : List.of("heimdall", hote)) {
                IllegalStateException refus = assertThrows(IllegalStateException.class,
                        () -> avecHotesEnClair("http://" + hote + ":8085", declaration).initialiser(), hote);
                assertTrue(refus.getMessage().contains("argos.ia.heimdall.hotes-http"), refus.getMessage());
            }
        }
    }

    /** Désactivé, HEIMDALL ne vérifie pas non plus la déclaration. */
    @Test
    void declarationIgnoreeTantQueHeimdallEstDesactive() {
        FournisseurHeimdall inactif = avecHotesEnClair("pas une adresse", "*");
        inactif.active = false;

        assertDoesNotThrow(inactif::initialiser);
    }

    /** Le jeton et les textes ne partent en clair que vers la boucle locale ; https reste admis ailleurs. */
    @Test
    void httpHorsBoucleLocaleRefuseEtHttpsAccepte() {
        for (String adresse : List.of("http://heimdall.test:8085", "http://192.168.1.20:8085", "http://host.docker.internal:8085")) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> nouveau(adresse, Optional.of(JETON), DELAI_LONG).initialiser(), adresse);
            assertTrue(refus.getMessage().contains("boucle locale"), refus.getMessage());
        }
        for (String adresse : List.of("http://127.0.0.1:8085", "http://localhost:8085", "http://[::1]:8085",
                "https://heimdall.test:8085")) {
            assertDoesNotThrow(() -> nouveau(adresse, Optional.of(JETON), DELAI_LONG).initialiser(), adresse);
        }
    }

    /** Un corps 200 non JSON est une panne ordinaire dont ni l'erreur ni le journal ne citent un fragment du corps. */
    @Test
    void corpsIllisibleNonCiteDansLErreur() throws Exception {
        try (JournalCapture trace = JournalCapture.demarrer()) {
            serveur.programmer(RESUMES, Stub.succes("texte-sentinelle pas du JSON"));

            IOException erreur = assertThrows(IOException.class, () -> fournisseur.executer(requete()));

            assertFalse(erreur instanceof RefusAvantInference);
            assertNull(erreur.getCause());
            assertFalse(erreur.toString().contains("sentinelle"), erreur.toString());
            assertFalse(trace.contient("sentinelle"), trace.texte());
        }
    }
}
