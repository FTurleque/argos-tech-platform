package io.argos.catalog.sujet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.catalog.sujet.StatistiquesSujets.Statistique;
import io.argos.commun.ContexteBase;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Indicateurs d'une vignette (SUJ-06, tâche 5.1) : le nombre de comptes qui suivent un sujet est calculé et plafonné
 * par la base (seuil de 5, INV-3), la lecture sous le rôle applicatif ne révèle aucun nombre sous le seuil, et la table
 * ne s'écrit que par la fonction de recalcul.
 */
@QuarkusTest
class StatistiquesSujetsTest {

    private static final Instant CALCUL = Instant.parse("2026-12-08T05:30:00Z");
    private static final String PREFIXE = "stat-sujets-";

    @Inject
    TestDb baseDeTest;

    @Inject
    StatistiquesSujets statistiques;

    @Inject
    ContexteBase base;

    @Inject
    javax.sql.DataSource dataSource;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        supprimerComptes();
    }

    @AfterEach
    void nettoyer() {
        baseDeTest.exec("DELETE FROM subscription");
        supprimerComptes();
    }

    private void supprimerComptes() {
        baseDeTest.exec("DELETE FROM compte WHERE sujet_oidc LIKE '" + PREFIXE + "%'");
    }

    /** {@code nombre} comptes, chacun avec un abonnement personnel actif au filtre unique SUJET du sujet. */
    private void suiveurs(String sujet, int nombre) {
        baseDeTest.exec("INSERT INTO compte(id, sujet_oidc, nom_affiche) SELECT gen_random_uuid(), '" + PREFIXE + sujet
                + "-' || n, 'Suiveur ' || n FROM generate_series(1, " + nombre + ") AS n");
        baseDeTest.exec("INSERT INTO subscription(id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)"
                + " SELECT gen_random_uuid(), 'PERSONAL', id, '[{\"type\":\"SUJET\",\"value\":\"" + sujet + "\"}]'::jsonb,"
                + " 'IN_APP', 'DAILY', false, 'ACTIVE', now(), 'developpeur' FROM compte WHERE sujet_oidc LIKE '" + PREFIXE + sujet + "-%'");
    }

    private static Map<String, Integer> elements(Object... sujetsEtNombres) {
        Map<String, Integer> elements = new LinkedHashMap<>();
        for (int rang = 0; rang < sujetsEtNombres.length; rang += 2) {
            elements.put((String) sujetsEtNombres[rang], (Integer) sujetsEtNombres[rang + 1]);
        }
        return elements;
    }

    private Map<String, Statistique> lire() {
        return statistiques.lire(Api.compte("ines"));
    }

    /** SUJ-06-S1 : 41 comptes suivent python, la statistique restitue 41, avec les éléments et la date du calcul. */
    @Test
    void suj06S1SeuilAtteint() {
        suiveurs("python", 41);

        assertEquals(1, statistiques.recalculer(elements("python", 12), CALCUL));

        Statistique python = lire().get("python");
        assertEquals(41, python.comptes());
        assertEquals(12, python.elements30j());
        assertEquals(CALCUL, python.calculeLe());
    }

    /** SUJ-06-S2 : 4 comptes suivent kotlin, aucun nombre n'est restitué, ni en base ; 5 comptes atteignent le seuil. */
    @Test
    void suj06S2SeuilNonAtteint() {
        suiveurs("kotlin", 4);
        suiveurs("docker", 5);

        statistiques.recalculer(elements("kotlin", 3, "docker", 0, "node-js", 9), CALCUL);

        Map<String, Statistique> lues = lire();
        assertNull(lues.get("kotlin").comptes(), "sous le seuil : aucun nombre");
        assertEquals(3, lues.get("kotlin").elements30j());
        assertEquals(5, lues.get("docker").comptes(), "le seuil est atteint à 5");
        assertNull(lues.get("node-js").comptes(), "aucun suiveur");
        assertEquals(0L, baseDeTest.count("SELECT count(*) FROM sujet_statistique WHERE comptes BETWEEN 1 AND 4"),
                "la base n'écrit jamais un nombre sous le seuil");
        assertEquals(0L, baseDeTest.count("SELECT comptes FROM sujet_statistique WHERE sujet = 'kotlin'"));
    }

    /**
     * Seuls comptent les abonnements personnels actifs dont le filtre unique est le sujet : un abonnement suspendu et un
     * abonnement à plusieurs filtres ne comptent pas en plus. Un doublon du même compte est refusé par la base
     * (index {@code subscription_suivi_sujet_uk}, {@code UniciteSuiviSujetTest}) : le comptage par compte distinct reste une
     * garde de la fonction.
     */
    @Test
    void seulsLesAbonnementsPersonnelsActifsAFiltreUniqueComptent() {
        suiveurs("python", 6);
        baseDeTest.exec("UPDATE subscription SET state = 'SUSPENDED' WHERE id = (SELECT id FROM subscription LIMIT 1)");
        baseDeTest.exec("INSERT INTO subscription(id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)"
                + " SELECT gen_random_uuid(), 'PERSONAL', owner_user_id, filters || '[{\"type\":\"TECHNOLOGY\",\"value\":\"x\"}]'::jsonb,"
                + " 'IN_APP', 'DAILY', false, 'ACTIVE', now(), profil FROM subscription WHERE state = 'ACTIVE'");

        statistiques.recalculer(elements("python", 0), CALCUL);

        assertEquals(5, lire().get("python").comptes(), "5 comptes actifs sur 6, le suspendu et le multi-filtre ne comptent pas");
    }

    /** Un recalcul remplace tout : un sujet retiré du catalogue disparaît, un sujet de plus apparaît. */
    @Test
    void unRecalculRemplaceLesStatistiques() {
        statistiques.recalculer(elements("python", 1, "kotlin", 2), CALCUL);
        statistiques.recalculer(elements("python", 4, "docker", 5), CALCUL.plusSeconds(60));

        Map<String, Statistique> lues = lire();
        assertEquals(java.util.Set.of("python", "docker"), lues.keySet());
        assertEquals(4, lues.get("python").elements30j());
        assertEquals(CALCUL.plusSeconds(60), lues.get("docker").calculeLe());
    }

    /** Un recalcul plus ancien, terminé après un plus récent, ne supprime pas non plus les lignes que celui-ci a écrites. */
    @Test
    void unRecalculPlusAncienNeSupprimePasLesLignesDUnPlusRecent() {
        statistiques.recalculer(elements("python", 8, "kotlin", 2), CALCUL.plusSeconds(60));

        statistiques.recalculer(elements("python", 3), CALCUL);

        Map<String, Statistique> lues = lire();
        assertEquals(java.util.Set.of("python", "kotlin"), lues.keySet(), "kotlin vient d'un calcul plus récent");
        assertEquals(8, lues.get("python").elements30j());

        statistiques.recalculer(elements("python", 4), CALCUL.plusSeconds(120));

        assertEquals(java.util.Set.of("python"), lire().keySet(), "un calcul plus récent retire kotlin");
    }

    /** Un recalcul refusé garde les valeurs précédentes. */
    @Test
    void unRecalculInvalideGardeLesValeursPrecedentes() {
        statistiques.recalculer(elements("python", 8), CALCUL);

        assertThrows(ErreurBase.class, () -> statistiques.recalculer(elements("python", -1), CALCUL.plusSeconds(60)));

        Statistique python = lire().get("python");
        assertEquals(8, python.elements30j());
        assertEquals(CALCUL, python.calculeLe());
    }

    /** Une liste vide viendrait d'un chargement défaillant du catalogue : elle est refusée et ne vide pas la table. */
    @Test
    void uneListeVideNeVidePasLaTable() {
        statistiques.recalculer(elements("python", 8), CALCUL);

        assertThrows(ErreurBase.class, () -> statistiques.recalculer(Map.of(), CALCUL.plusSeconds(60)));

        assertEquals(8, lire().get("python").elements30j());
    }

    /** Un recalcul plus ancien, terminé après un plus récent, n'écrase pas ses valeurs. */
    @Test
    void unRecalculPlusAncienNEcrasePasLePlusRecent() {
        statistiques.recalculer(elements("python", 8), CALCUL.plusSeconds(60));

        statistiques.recalculer(elements("python", 3), CALCUL);

        Statistique python = lire().get("python");
        assertEquals(8, python.elements30j());
        assertEquals(CALCUL.plusSeconds(60), python.calculeLe());
    }

    /** La table ne s'écrit pas sous le rôle applicatif, et la fonction de recalcul ne lui est pas ouverte. */
    @Test
    void leRoleApplicatifNeFaitQueLire() {
        ContexteBase.Contexte contexte = ContexteBase.Contexte.duCompte(Api.compte("ines"));

        ErreurBase ecriture = assertThrows(ErreurBase.class, () -> base.executer(contexte, connexion -> Jdbc.modifier(connexion,
                "INSERT INTO sujet_statistique(sujet, elements_30j, comptes, calcule_le) VALUES ('pirate', 1, 0, now())",
                Jdbc.sansParametre())));
        assertTrue(ecriture.droitRefuse(), ecriture.getMessage());

        ErreurBase fonction = assertThrows(ErreurBase.class, () -> base.executer(contexte, connexion -> Jdbc.lister(connexion,
                "SELECT argos_recalculer_statistiques_sujets(ARRAY['pirate'], ARRAY[1], now())", Jdbc.sansParametre(),
                resultat -> resultat.getInt(1))));
        assertTrue(fonction.droitRefuse(), fonction.getMessage());
        assertEquals(0L, baseDeTest.count("SELECT count(*) FROM sujet_statistique"));
    }

    /**
     * Le rôle de connexion du serveur, hors contexte utilisateur (tâches planifiées, droits d'argos_technique), ne
     * peut pas écrire la table directement : seule la fonction de recalcul l'écrit.
     */
    @Test
    void leRoleTechniqueNEcritQueParLaFonction() {
        ErreurBase ecriture = assertThrows(ErreurBase.class, () -> Jdbc.surConnexion(dataSource, "essai", connexion ->
                Jdbc.modifier(connexion, "INSERT INTO sujet_statistique(sujet, elements_30j, comptes, calcule_le)"
                        + " VALUES ('pirate', 1, 0, now())", Jdbc.sansParametre())));
        assertTrue(ecriture.droitRefuse(), ecriture.getMessage());
        assertEquals(1, statistiques.recalculer(elements("python", 1), CALCUL));
    }

    /** Un sujet qui repasse sous le seuil n'a plus de nombre au recalcul suivant. */
    @Test
    void unSujetQuiRepasseSousLeSeuilPerdSonNombre() {
        suiveurs("python", 5);
        statistiques.recalculer(elements("python", 1), CALCUL);
        assertEquals(5, lire().get("python").comptes());

        baseDeTest.exec("DELETE FROM subscription WHERE id = (SELECT id FROM subscription LIMIT 1)");
        statistiques.recalculer(elements("python", 1), CALCUL.plusSeconds(60));

        assertNull(lire().get("python").comptes());
    }

    /** Même sous le propriétaire, la base refuse un nombre de comptes de 1 à 4 (contrainte du seuil). */
    @Test
    void laContrainteRefuseUnNombreSousLeSeuil() {
        assertThrows(RuntimeException.class, () -> baseDeTest.exec(
                "INSERT INTO sujet_statistique(sujet, elements_30j, comptes, calcule_le) VALUES ('python', 1, 4, now())"));
    }
}
