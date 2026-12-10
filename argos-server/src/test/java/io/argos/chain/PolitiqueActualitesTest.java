package io.argos.chain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.commun.ContexteBase;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.testsupport.Api;
import io.argos.testsupport.JeuRecherche;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Politiques de lecture des actualités (migration V48, {@code enrichir-ma-veille} tâche 3.4, PRF-07) : elles
 * restituent exactement les lignes de leur définition d'origine (V10), mais calculent une fois par requête les espaces
 * et les sources lisibles, au lieu d'appeler des fonctions {@code SECURITY DEFINER} pour chaque ligne lue.
 *
 * <p>La définition d'origine est écrite ici en SQL sans fonction, exécutée par le propriétaire des tables (que la RLS
 * ne touche pas) avec le compte et l'espace courant en paramètres : c'est la spécification que la base doit tenir sous
 * {@code argos_app}.
 */
@QuarkusTest
class PolitiqueActualitesTest {

    private static final Instant JOUR = Instant.parse("2026-11-20T10:00:00Z");

    /** Fonctions {@code SECURITY DEFINER} (V2 et V10) que le plan d'une lecture sous {@code argos_app} n'appelle pas par ligne. */
    private static final List<String> FONCTIONS_PAR_LIGNE = List.of("argos_actualite_lisible",
            "argos_source_web_lisible", "argos_espace_lisible");

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuRecherche jeu;

    @Inject
    ContexteBase base;

    private UUID lina;
    private UUID hugo;
    private UUID nina;
    private UUID sansEspace;
    private UUID espaceA;
    private UUID espaceB;
    private UUID actualiteEspaceA;
    private UUID actualiteEspaceB;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        lina = Api.compte("lina");
        hugo = Api.compte("hugo");
        nina = Api.compte("nina");
        sansEspace = Api.compte("oscar");
        espaceA = Api.nouvelEspace("lina", "Espace A des politiques");
        espaceB = Api.nouvelEspace("hugo", "Espace B des politiques");
        Api.ajouterMembre("lina", espaceA.toString(), "nina", "LECTEUR");
        Api.ajouterMembre("hugo", espaceB.toString(), "nina", "LECTEUR");

        UUID sourceLina = jeu.sourcePersonnelle(lina);
        UUID sourceHugo = jeu.sourcePersonnelle(hugo);
        UUID sourceA = jeu.sourceEspace(espaceA, lina);
        UUID sourceB = jeu.sourceEspace(espaceB, hugo);
        UUID actualiteLina = jeu.actualite(sourceLina, "Personnelle de lina", "texte", null, JOUR);
        jeu.actualite(sourceHugo, "Personnelle de hugo", "texte", null, JOUR);
        actualiteEspaceA = jeu.actualite(sourceA, "Espace A", "texte", null, JOUR);
        actualiteEspaceB = jeu.actualite(sourceB, "Espace B", "texte", null, JOUR);
        // Citations croisées : l'actualité d'un espace citée par la source d'un autre périmètre, et l'actualité
        // personnelle de lina citée aussi par la source personnelle de hugo.
        baseDeTest.exec("INSERT INTO actualite_source (actualite_id, source_id, lien, recu_le) VALUES (?, ?, NULL, now())",
                actualiteEspaceA, sourceB);
        baseDeTest.exec("INSERT INTO actualite_source (actualite_id, source_id, lien, recu_le) VALUES (?, ?, NULL, now())",
                actualiteLina, sourceHugo);
        // Une actualité qu'aucune source ne cite n'est lisible de personne.
        baseDeTest.exec("""
                INSERT INTO actualite (id, espace_id, empreinte, type, titre, recu_le)
                VALUES (gen_random_uuid(), ?, md5('orpheline'), 'ARTICLE', 'Orpheline', now())""", espaceA);
        jeu.rapprochement(actualiteEspaceA, jeu.projet(espaceA, "Projet A"), "technologie");
        jeu.rapprochement(actualiteEspaceB, jeu.projet(espaceB, "Projet B"), "technologie");
    }

    /** Lecture d'un compte sous {@code argos_app}, avec l'espace courant éventuel : première colonne de chaque ligne. */
    private Set<String> lireSousRls(UUID compte, UUID espaceCourant, String sql) {
        return base.executer(new Contexte(compte, null, null, espaceCourant), connexion -> {
            Set<String> valeurs = new TreeSet<>();
            try (Statement instruction = connexion.createStatement(); ResultSet resultat = instruction.executeQuery(sql)) {
                while (resultat.next()) {
                    valeurs.add(resultat.getString(1));
                }
            }
            return valeurs;
        });
    }

    /**
     * Lignes de la définition d'origine : {@code requete} reçoit le prédicat « espace lisible » (membre de l'espace, et
     * espace égal à l'espace courant s'il est transmis) sous la forme d'une fonction SQL {@code lisible(colonne)} de la
     * clause {@code WITH} qui précède.
     */
    private Set<String> lireSpecification(UUID compte, UUID espaceCourant, String requete) {
        String espace = espaceCourant == null ? "" : espaceCourant.toString();
        String sql = "WITH contexte AS (SELECT ?::uuid AS compte, NULLIF(?, '')::uuid AS espace) " + requete;
        return new TreeSet<>(baseDeTest.strings(sql, compte.toString(), espace));
    }

    private static String espaceLisible(String colonne) {
        return "(" + colonne + " IS NOT NULL"
                + " AND ((SELECT espace FROM contexte) IS NULL OR " + colonne + " = (SELECT espace FROM contexte))"
                + " AND EXISTS (SELECT 1 FROM appartenance m WHERE m.espace_id = " + colonne
                + " AND m.compte_id = (SELECT compte FROM contexte)))";
    }

    private static final String SOURCE_LISIBLE = "(s.portee = 'PERSONNELLE' AND s.proprietaire_id = (SELECT compte FROM contexte)"
            + " OR s.portee = 'ESPACE' AND " + espaceLisible("s.espace_id") + ")";

    private List<UUID> espacesCourants() {
        List<UUID> espaces = new ArrayList<>();
        espaces.add(null);
        espaces.add(espaceA);
        espaces.add(espaceB);
        return espaces;
    }

    private List<UUID> comptes() {
        return List.of(lina, hugo, nina, sansEspace);
    }

    @Test
    void actualitesLisiblesSontCellesDeLaDefinitionDOrigine() {
        String requete = "SELECT a.id::text FROM actualite a WHERE (a.proprietaire_id = (SELECT compte FROM contexte) OR "
                + espaceLisible("a.espace_id") + ") AND EXISTS (SELECT 1 FROM actualite_source x"
                + " JOIN source_web s ON s.id = x.source_id WHERE x.actualite_id = a.id AND " + SOURCE_LISIBLE + ")";
        Set<String> toutesLesLignes = new TreeSet<>();
        for (UUID compte : comptes()) {
            for (UUID espaceCourant : espacesCourants()) {
                Set<String> attendues = lireSpecification(compte, espaceCourant, requete);
                assertEquals(attendues, lireSousRls(compte, espaceCourant, "SELECT id::text FROM actualite"),
                        "actualités lues par le compte " + compte + " avec l'espace courant " + espaceCourant);
                toutesLesLignes.addAll(attendues);
            }
        }
        assertTrue(toutesLesLignes.contains(actualiteEspaceA.toString()) && toutesLesLignes.contains(actualiteEspaceB.toString()),
                "le jeu contient des actualités lisibles, la comparaison ne porte pas sur des ensembles vides");
        assertEquals(Set.of(), lireSousRls(sansEspace, null, "SELECT id::text FROM actualite"),
                "un compte sans espace ni source ne lit rien");
        assertEquals(Set.of(), lireSousRls(nina, null,
                "SELECT id::text FROM actualite WHERE titre = 'Orpheline'"), "une actualité sans source est illisible");
    }

    @Test
    void citationsLisiblesSontCellesDeLaDefinitionDOrigine() {
        String requete = "SELECT x.actualite_id::text || '/' || x.source_id::text FROM actualite_source x"
                + " JOIN source_web s ON s.id = x.source_id WHERE " + SOURCE_LISIBLE;
        String lecture = "SELECT actualite_id::text || '/' || source_id::text FROM actualite_source";
        Set<String> toutes = new TreeSet<>();
        for (UUID compte : comptes()) {
            for (UUID espaceCourant : espacesCourants()) {
                Set<String> attendues = lireSpecification(compte, espaceCourant, requete);
                assertEquals(attendues, lireSousRls(compte, espaceCourant, lecture),
                        "citations lues par le compte " + compte + " avec l'espace courant " + espaceCourant);
                toutes.addAll(attendues);
            }
        }
        assertFalse(toutes.isEmpty());
    }

    @Test
    void rapprochementsLisiblesSontCeuxDeLaDefinitionDOrigine() {
        String requete = "SELECT i.id::text FROM actualite_impact i WHERE " + espaceLisible("i.workspace_id");
        Set<String> tous = new TreeSet<>();
        for (UUID compte : comptes()) {
            for (UUID espaceCourant : espacesCourants()) {
                Set<String> attendus = lireSpecification(compte, espaceCourant, requete);
                assertEquals(attendus, lireSousRls(compte, espaceCourant, "SELECT id::text FROM actualite_impact"),
                        "rapprochements lus par le compte " + compte + " avec l'espace courant " + espaceCourant);
                tous.addAll(attendus);
            }
        }
        assertFalse(tous.isEmpty());
    }

    /** Sans compte courant, aucune ligne : les tableaux de lisibilité sont vides, avec ou sans espace courant. */
    @Test
    void sansCompteCourantAucuneLigneNEstLisible() {
        for (UUID espaceCourant : espacesCourants()) {
            for (String lecture : List.of("SELECT id::text FROM actualite", "SELECT source_id::text FROM actualite_source",
                    "SELECT id::text FROM actualite_impact")) {
                assertEquals(Set.of(), lireSousRls(null, espaceCourant, lecture),
                        lecture + " sans compte courant, espace courant " + espaceCourant);
            }
        }
    }

    /**
     * Le plan d'une lecture sous {@code argos_app} calcule les espaces et les sources lisibles une fois ({@code InitPlan}) :
     * il n'appelle plus, pour chaque ligne, une fonction {@code SECURITY DEFINER} (PRF-07, environ 80 µs par ligne).
     */
    @Test
    void laLectureNAppellePasDeFonctionParLigne() {
        for (String lecture : List.of("SELECT id FROM actualite", "SELECT source_id FROM actualite_source",
                "SELECT id FROM actualite_impact")) {
            String plan = planSousRls(lina, lecture, "VERBOSE, COSTS OFF");
            for (String fonction : FONCTIONS_PAR_LIGNE) {
                assertFalse(plan.contains(fonction), lecture + " : le plan appelle " + fonction + "\n" + plan);
            }
            assertTrue(plan.contains("InitPlan"), lecture + " : la politique ne calcule pas ses espaces une fois par requête\n" + plan);
        }
    }

    /**
     * Le coût estimé du plan reste sous le seuil de compilation JIT ({@code jit_above_cost}) : une condition de source écrite
     * par un {@code EXISTS} corrélé est facturée à chaque ligne et déclenche, dès quelques milliers d'actualités, une
     * compilation de plus de 100 ms à chaque requête.
     */
    @Test
    void leCoutDuPlanResteSousLeSeuilDeCompilationJit() {
        UUID sourceVolumineuse = jeu.sourceEspace(espaceA, lina);
        baseDeTest.exec("""
                INSERT INTO actualite (id, espace_id, empreinte, type, titre, recu_le)
                SELECT md5('volume' || n)::uuid, ?, md5('empreinte' || n), 'ARTICLE', 'Titre ' || n, now()
                FROM generate_series(1, 3000) n""", espaceA);
        baseDeTest.exec("""
                INSERT INTO actualite_source (actualite_id, source_id, recu_le)
                SELECT md5('volume' || n)::uuid, ?, now() FROM generate_series(1, 3000) n""", sourceVolumineuse);
        baseDeTest.exec("ANALYZE actualite");
        baseDeTest.exec("ANALYZE actualite_source");

        String plan = planSousRls(lina, "SELECT id FROM actualite", "COSTS ON");
        Matcher cout = Pattern.compile("cost=[0-9.]+\\.\\.([0-9.]+)").matcher(plan);
        assertTrue(cout.find(), plan);
        double seuil = Double.parseDouble(baseDeTest.string("SHOW jit_above_cost"));
        assertTrue(Double.parseDouble(cout.group(1)) < seuil,
                "coût estimé " + cout.group(1) + " au-dessus de jit_above_cost " + seuil + "\n" + plan);
    }

    private String planSousRls(UUID compte, String requete, String options) {
        return base.executer(Contexte.duCompte(compte), connexion -> {
            StringBuilder plan = new StringBuilder();
            try (Statement instruction = connexion.createStatement();
                    ResultSet resultat = instruction.executeQuery("EXPLAIN (" + options + ") " + requete)) {
                while (resultat.next()) {
                    plan.append(resultat.getString(1)).append('\n');
                }
            } catch (SQLException erreur) {
                throw new IllegalStateException(erreur);
            }
            return plan.toString();
        });
    }

    /** Les fonctions de V10 ne servent plus : elles sont retirées ; les deux nouvelles gardent le modèle des autres. */
    @Test
    void fonctionsDeVisibiliteRetireesEtRemplacees() {
        assertEquals(0L, baseDeTest.count("SELECT count(*) FROM pg_proc WHERE proname IN ('argos_actualite_lisible',"
                + " 'argos_source_web_lisible')"));
        assertEquals(List.of("argos_espaces_lisibles|true|true|false|true", "argos_sources_web_lisibles|true|true|false|true"),
                baseDeTest.strings("SELECT p.proname || '|' || p.prosecdef"
                        + " || '|' || ('search_path=public, pg_temp' = ANY (p.proconfig))"
                        + " || '|' || EXISTS (SELECT 1 FROM aclexplode(p.proacl) droit WHERE droit.grantee = 0)"
                        + " || '|' || has_function_privilege('argos_app', p.oid, 'EXECUTE')"
                        + " FROM pg_proc p WHERE p.proname IN ('argos_espaces_lisibles', 'argos_sources_web_lisibles')"
                        + " ORDER BY p.proname"));
    }
}
