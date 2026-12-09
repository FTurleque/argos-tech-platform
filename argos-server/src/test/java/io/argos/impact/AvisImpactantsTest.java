package io.argos.impact;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.commun.ContexteBase;
import io.argos.commun.Jdbc;
import io.argos.testsupport.Api;
import io.argos.testsupport.JeuImpacts;
import io.argos.testsupport.JeuImpacts.Rangs;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Avis impactants de « Ma veille » (PRF-10) sur plusieurs espaces : un avis compté une fois, les seuls impacts actifs
 * des espaces lisibles par le compte, et un coût qui suit le nombre d'avis impactants, jamais le nombre d'impacts
 * (PRF-07) : la politique RLS de {@code project_impact} est évaluée sur les lignes examinées.
 */
@QuarkusTest
class AvisImpactantsTest {

    private static final String PREFIXE = "GHSA-AVIS";
    private static final String AUTRES = "GHSA-AUTRES";
    private static final int AVIS = 40;
    private static final int PROJETS = 12;
    private static final int TOUS = 200;
    private static final ObjectMapper JSON = new ObjectMapper();

    @Inject
    AvisImpactants avisImpactants;

    @Inject
    ContexteBase contexteBase;

    @Inject
    JeuImpacts jeu;

    @Inject
    TestDb baseDeTest;

    private UUID ines;
    private UUID premierEspace;
    private UUID secondEspace;
    private UUID espaceEtranger;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        ines = Api.compte("ines");
        premierEspace = Api.nouvelEspace("ines", "Avis impactants un");
        secondEspace = Api.nouvelEspace("ines", "Avis impactants deux");
        espaceEtranger = Api.nouvelEspace("karim", "Avis impactants étranger");
    }

    /** Un avis impactant plusieurs espaces est restitué et compté une fois ; résolus, écartés et étrangers sont exclus. */
    @Test
    void unAvisParEspaceLisibleCompteUneFois() {
        jeu.avis(PREFIXE, new Rangs(1, 7));
        UUID premier = jeu.projet(premierEspace, "Portail", 1);
        UUID second = jeu.projet(secondEspace, "Boutique", 1);
        UUID etranger = jeu.projet(espaceEtranger, "Secret", 1);
        jeu.impacts(premier, 1, PREFIXE, new Rangs(1, 3), "OUVERT");
        jeu.impacts(second, 1, PREFIXE, new Rangs(2, 4), "CONFIRME");
        jeu.impacts(premier, 1, PREFIXE, new Rangs(4, 4), "RESOLU");
        jeu.impacts(premier, 1, PREFIXE, new Rangs(5, 5), "RESOLU");
        jeu.impacts(second, 1, PREFIXE, new Rangs(6, 6), "ECARTE");
        jeu.impacts(etranger, 1, PREFIXE, new Rangs(7, 7), "OUVERT");
        Set<UUID> espaces = Set.of(premierEspace, secondEspace, espaceEtranger);

        assertEquals(avis(1, 4), identifiants(avisImpactants.premiers(ines, espaces, TOUS, AvisImpactants.Tri.DATE)));
        assertEquals(avis(1, 2), identifiants(avisImpactants.premiers(ines, espaces, 2, AvisImpactants.Tri.DATE)));
        assertEquals(4, avisImpactants.compter(ines, espaces, Set.of()).horsExclus());
        assertEquals(new AvisImpactants.Nombres(4, 2), avisImpactants.compter(ines, espaces,
                Set.of(jeu.avisId(PREFIXE, 1), jeu.avisId(PREFIXE, 3), jeu.avisId(PREFIXE, 7))));
        assertEquals(avis(2, 4), identifiants(avisImpactants.premiers(ines, Set.of(secondEspace), TOUS, AvisImpactants.Tri.DATE)));
        assertEquals(List.of(), avisImpactants.premiers(ines, Set.of(), TOUS, AvisImpactants.Tri.DATE));
        assertEquals(new AvisImpactants.Nombres(0, 0), avisImpactants.compter(ines, Set.of(), Set.of()));
    }

    /** Les lectures examinent au plus une ligne d'impact par couple (espace, avis), quel que soit le nombre de projets. */
    @Test
    void lesImpactsExaminesSuiventLeNombreDAvis() {
        jeu.avis(PREFIXE, new Rangs(1, AVIS));
        jeu.avis(AUTRES, new Rangs(1, AVIS));
        UUID etranger = jeu.projet(espaceEtranger, "Secret", 1);
        for (int numero = 0; numero < PROJETS; numero++) {
            jeu.impacts(jeu.projet(premierEspace, "Projet " + numero, 1), 1, PREFIXE, new Rangs(1, AVIS), "OUVERT");
            jeu.impacts(jeu.projet(secondEspace, "Projet " + numero, 1), 1, PREFIXE, new Rangs(1, AVIS), "CONFIRME");
        }
        jeu.impacts(etranger, 1, AUTRES, new Rangs(1, AVIS), "OUVERT");
        baseDeTest.exec("ANALYZE project_impact");
        Set<UUID> espaces = Set.of(premierEspace, secondEspace);
        int couples = 2 * AVIS;

        assertEquals(AVIS, avisImpactants.compter(ines, espaces, Set.of()).horsExclus());
        long pourLesPremiers = impactsExamines(AvisImpactants.PREMIERS_PAR_DATE, espaces, (long) TOUS);
        long pourLesPlusGraves = impactsExamines(AvisImpactants.PREMIERS_PAR_GRAVITE, espaces, (long) TOUS);
        long pourLeNombre = impactsExamines(AvisImpactants.NOMBRES, espaces,
                new Jdbc.Tableau("uuid", Set.of()));

        assertTrue(pourLesPremiers <= couples, "impacts examinés pour les premiers avis : " + pourLesPremiers);
        assertTrue(pourLesPlusGraves <= couples, "impacts examinés pour les avis les plus graves : " + pourLesPlusGraves);
        assertTrue(pourLeNombre <= couples, "impacts examinés pour le nombre d'avis : " + pourLeNombre);
    }

    private List<UUID> avis(int premier, int dernier) {
        List<UUID> ids = new ArrayList<>();
        for (int rang = premier; rang <= dernier; rang++) {
            ids.add(jeu.avisId(PREFIXE, rang));
        }
        return ids;
    }

    private static List<UUID> identifiants(List<AvisImpactants.Avis> lus) {
        return lus.stream().map(AvisImpactants.Avis::signalId).toList();
    }

    /** Lignes de {@code project_impact} lues, retenues ou filtrées, par la requête exécutée sous le rôle applicatif. */
    private long impactsExamines(String requete, Set<UUID> espaces, Object dernierParametre) {
        String plan = contexteBase.executer(ContexteBase.Contexte.duCompte(ines), connexion -> {
            try (Statement instruction = connexion.createStatement()) {
                // Sur un jeu de quelques centaines de lignes, un parcours séquentiel coûte moins qu'un index.
                instruction.execute("SET LOCAL enable_seqscan = off");
            }
            try (PreparedStatement explication = connexion.prepareStatement("EXPLAIN (ANALYZE, FORMAT JSON) " + requete)) {
                Jdbc.parametres(new Jdbc.Tableau("uuid", espaces), dernierParametre).lier(explication);
                try (var resultat = explication.executeQuery()) {
                    resultat.next();
                    return resultat.getString(1);
                }
            }
        });
        try {
            return lignesLues(JSON.readTree(plan));
        } catch (JsonProcessingException erreur) {
            throw new IllegalStateException("plan d'exécution illisible : " + plan, erreur);
        }
    }

    private static long lignesLues(JsonNode noeud) {
        long lues = 0;
        if ("project_impact".equals(noeud.path("Relation Name").asText())) {
            double parBoucle = noeud.path("Actual Rows").asDouble() + noeud.path("Rows Removed by Filter").asDouble();
            lues = Math.round(parBoucle * noeud.path("Actual Loops").asDouble());
        }
        for (JsonNode enfant : noeud) {
            lues += lignesLues(enfant);
        }
        return lues;
    }
}
