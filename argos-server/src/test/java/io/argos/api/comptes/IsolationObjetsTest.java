package io.argos.api.comptes;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.observabilite.Correlation;
import io.argos.testsupport.Api;
import io.argos.testsupport.EmpreinteBase;
import io.argos.testsupport.JeuIsolation;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.arc.Arc;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

/**
 * Isolation par objet de l'API REST (ACC-04, RCH-04, ABO-08) : chaque ligne de {@code securite/matrice-isolation.tsv}
 * appelle une opération sur un objet réel par chaque rôle qui ne doit pas l'atteindre. La réponse porte le code
 * attendu et aucune donnée de l'objet, et un appel à effet laisse la base inchangée. Le rôle témoin rejoue ensuite le
 * même appel avec succès : le refus vient des droits, ni d'un objet absent ni d'une saisie invalide. Chaque refus est
 * aussi comparé, code, en-têtes et corps, à la réponse du même appel sur un objet inexistant : rien ne dit au rôle refusé
 * que l'objet existe.
 *
 * <p>Rôles : {@code LECTEUR} (jules, lecteur de l'espace E et propriétaire des objets personnels) ;
 * {@code ADMIN_ESPACE} (hugo, administrateur de E) ; {@code EXPERT} (ines, contributrice de E et experte) ;
 * {@code EXPLOITANT} (alice, administratrice plateforme, membre d'aucun des deux espaces) ; {@code AUTRE_ESPACE}
 * (karim, administrateur de l'espace F) ; {@code INVITE} (frank, destinataire de l'invitation).
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class IsolationObjetsTest {

    private static final Map<String, String> UTILISATEURS = Map.of("LECTEUR", "jules", "ADMIN_ESPACE", "hugo",
            "EXPERT", "ines", "EXPLOITANT", "alice", "AUTRE_ESPACE", "karim", "INVITE", "frank");

    private static final int SUCCES = 200;

    /** Repères qui ne désignent pas un objet à protéger : objets de l'espace F du rôle refusé, valeurs de saisie. */
    private static final Set<String> HORS_COMPARAISON = Set.of("espaceF", "projetF", "paquet", "dateRevue", "adresseFluxNouveau");

    /** En-têtes propres à chaque réponse : heure et identifiant de la requête, tiré au hasard. */
    private static final Set<String> ENTETES_VARIABLES = Set.of("date", Correlation.EN_TETE_REPONSE.toLowerCase(Locale.ROOT));

    /** Jeu courant, partagé par les lignes tant qu'aucun appel ne l'a modifié. */
    private static Map<String, String> objets;

    @Inject
    JeuIsolation jeu;

    @Inject
    TestDb baseDeTest;

    @AfterAll
    static void retirerLeJeu() {
        Arc.container().instance(JeuIsolation.class).get().retirer();
        objets = null;
    }

    /** Toute opération sur objet est décrite, et la matrice ne décrit aucune opération disparue. */
    @Test
    void touteOperationSurObjetFigureDansLaMatrice() throws IOException {
        MatriceIsolation matrice = MatriceIsolation.lire();
        JsonNode document = documentOpenApi();
        OperationsSurObjet regle = new OperationsSurObjet(document);
        assertEquals(Set.of(), regle.sansLigne(matrice.operations()),
                "opérations sur objet absentes de la matrice d'isolation");

        Set<String> disparues = new LinkedHashSet<>(matrice.operations());
        disparues.removeIf(operation -> {
            String[] parties = operation.split(" ", 2);
            return document.path("paths").path(parties[1]).has(parties[0].toLowerCase(Locale.ROOT));
        });
        assertEquals(Set.of(), disparues, "lignes de la matrice d'isolation sans opération");

        Set<String> sansTemoin = new LinkedHashSet<>();
        matrice.lignes().forEach(ligne -> sansTemoin.add(ligne.operation()));
        matrice.lignes().stream().filter(ligne -> !ligne.temoin().isEmpty())
                .forEach(ligne -> sansTemoin.remove(ligne.operation()));
        assertEquals(Set.of(), sansTemoin, "opérations dont aucune ligne ne prouve, par un témoin, que l'objet est réel");
    }

    /** Un test par ligne : refus des rôles étrangers, puis succès du témoin. */
    @TestFactory
    Stream<DynamicTest> aucunRoleEtrangerNAtteintLObjet() throws IOException {
        return MatriceIsolation.lire().lignes().stream()
                .map(ligne -> DynamicTest.dynamicTest(ligne.intitule(), () -> prouver(ligne)));
    }

    private void prouver(MatriceIsolation.Ligne ligne) {
        if (objets == null) {
            objets = jeu.recreer();
        }
        Map<String, String> courants = objets;
        try {
            refuserAuxRolesEtrangers(ligne, courants);
            if (!ligne.temoin().isEmpty()) {
                confirmerAvecLeTemoin(ligne, courants);
            }
        } finally {
            if (ligne.aEffet()) {
                objets = null;
            }
        }
    }

    private void refuserAuxRolesEtrangers(MatriceIsolation.Ligne ligne, Map<String, String> courants) {
        Map<String, String> avant = ligne.aEffet() ? EmpreinteBase.lire(baseDeTest) : Map.of();
        for (String role : ligne.refuses()) {
            Response reponse = appeler(ligne, courants, role);
            String contexte = ligne.intitule() + " par " + role + " : " + reponse.asString();
            assertEquals(ligne.code(), reponse.statusCode(), contexte);
            assertAucuneDonnee(ligne, courants, reponse.asString(), contexte);
            if (ligne.code() != SUCCES) {
                comparerAUnObjetInexistant(ligne, courants, role, reponse);
            }
        }
        if (ligne.aEffet()) {
            assertEquals(Set.of(), EmpreinteBase.tablesModifiees(avant, EmpreinteBase.lire(baseDeTest)),
                    "tables modifiées par un appel refusé : " + ligne.intitule());
        }
    }

    /** Le même appel, un identifiant à la fois remplacé par celui d'un objet inexistant, reçoit la même réponse complète. */
    private static void comparerAUnObjetInexistant(MatriceIsolation.Ligne ligne, Map<String, String> courants, String role,
            Response refus) {
        List<String> reperes = courants.keySet().stream().filter(nom -> !HORS_COMPARAISON.contains(nom))
                .filter(nom -> (ligne.chemin() + ligne.corps()).contains("${" + nom + "}")).toList();
        assertFalse(reperes.isEmpty(), "aucun objet à comparer : " + ligne.intitule());
        for (String repere : reperes) {
            Map<String, String> inexistant = new HashMap<>(courants);
            inexistant.put(repere, "domaine".equals(repere) ? "absent" : UUID.randomUUID().toString());
            Response absent = appeler(ligne, inexistant, role);
            assertEquals(reponseComplete(absent), reponseComplete(refus),
                    "réponse qui révèle l'existence de « " + repere + " » à " + role + " : " + ligne.intitule());
        }
    }

    /** Code, en-têtes hors {@link #ENTETES_VARIABLES}, et corps. */
    private static String reponseComplete(Response reponse) {
        String entetes = reponse.headers().asList().stream()
                .filter(entete -> !ENTETES_VARIABLES.contains(entete.getName().toLowerCase(Locale.ROOT)))
                .map(entete -> entete.getName().toLowerCase(Locale.ROOT) + ": " + entete.getValue()).sorted()
                .collect(Collectors.joining("\n"));
        return reponse.statusCode() + "\n" + entetes + "\n\n" + reponse.asString();
    }

    /** Une lecture filtrée répond 200 à tous : la réponse du témoin doit alors porter les données du jeu. */
    private void confirmerAvecLeTemoin(MatriceIsolation.Ligne ligne, Map<String, String> courants) {
        Response reponse = appeler(ligne, courants, ligne.temoin());
        String contexte = ligne.intitule() + " par le témoin " + ligne.temoin() + " : " + reponse.asString();
        assertEquals(ligne.codeTemoin(), reponse.statusCode(), contexte);
        if (ligne.code() == SUCCES) {
            assertTrue(reponse.asString().contains(JeuIsolation.MARQUE), contexte);
        }
    }

    /** Ni libellé du jeu, ni identifiant d'objet que la requête ne portait pas. */
    private static void assertAucuneDonnee(MatriceIsolation.Ligne ligne, Map<String, String> courants, String reponse,
            String contexte) {
        assertFalse(reponse.contains(JeuIsolation.MARQUE), contexte);
        String requete = JeuIsolation.substituer(ligne.chemin() + ligne.corps(), courants);
        List<String> identifiants = Stream.of("projet", "impact", "depot", "invitation", "vue", "alerte",
                "abonnementPerso", "abonnementEquipe", "sourceEspace", "sourcePerso", "actualiteEspace",
                "actualitePerso", "sourceCatalogue", "actualiteCatalogue", "suggestion", "ficheEnAttente", "ficheValidee", "ficheImpact")
                .map(courants::get).filter(identifiant -> !requete.contains(identifiant)).toList();
        for (String identifiant : identifiants) {
            assertFalse(reponse.contains(identifiant), contexte);
        }
    }

    private static Response appeler(MatriceIsolation.Ligne ligne, Map<String, String> courants, String role) {
        RequestSpecification requete = given().auth().oauth2(Api.jeton(UTILISATEURS.get(role)));
        if (!ligne.corps().isEmpty()) {
            requete = requete.contentType(ContentType.JSON).body(JeuIsolation.substituer(ligne.corps(), courants));
        } else if (ligne.aEffet()) {
            requete = requete.contentType(ContentType.JSON);
        }
        return requete.when().request(ligne.methode(), JeuIsolation.substituer(ligne.chemin(), courants))
                .then().extract().response();
    }

    private static JsonNode documentOpenApi() throws IOException {
        String json = given().auth().oauth2(Api.jeton("alice")).when().get("/q/openapi?format=json")
                .then().statusCode(SUCCES).extract().asString();
        return new ObjectMapper().readTree(json);
    }
}
