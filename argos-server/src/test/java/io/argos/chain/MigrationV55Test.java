package io.argos.chain;

import static io.argos.testsupport.BaseJetable.executer;
import static io.argos.testsupport.BaseJetable.valeur;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.BaseJetable;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Migration V55 (changement {@code suivre-des-sujets}, SUJ-12, ADR-0050) appliquée à une base à V54 peuplée : les sources
 * d'espace et personnelles et leurs actualités sont conservées ; la portée {@code CATALOGUE} est admise sans espace,
 * propriétaire ni créateur, avec sa clé et ses sujets, et ses actualités forment un périmètre sans espace ni propriétaire,
 * une ligne par empreinte.
 */
@QuarkusTest
class MigrationV55Test {

    private static final String SOURCE = """
            INSERT INTO source_web (id, portee, espace_id, proprietaire_id, type, adresse, libelle, cree_par, cle_catalogue,
                                    sujets)
            VALUES (gen_random_uuid(), ?, ?::uuid, ?::uuid, 'FLUX', ?, 'Flux', ?::uuid, ?, ?::text[])
            """;
    private static final String ACTUALITE = """
            INSERT INTO actualite (id, espace_id, proprietaire_id, empreinte, type, titre, texte, publie_le, recu_le)
            VALUES (gen_random_uuid(), ?::uuid, ?::uuid, ?, 'ARTICLE', 'Titre', '', now(), now())
            """;

    @Test
    void porteeCatalogueAdmiseDonneesConservees() throws SQLException {
        UUID compte = UUID.randomUUID();
        UUID espace = UUID.randomUUID();
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v55")) {
            jetable.migrer("54");
            try (Connection connexion = jetable.connecter()) {
                peuplerAvantV55(connexion, compte, espace);
                assertThrows(SQLException.class, () -> sourceCatalogue(connexion, "python-insider", "https://flux.test/python"));
                jetable.migrer("55");

                assertEquals("2", valeur(connexion, "SELECT count(*) FROM source_web WHERE portee IN ('ESPACE', 'PERSONNELLE')"));
                assertEquals("2", valeur(connexion, "SELECT count(*) FROM actualite"));

                sourceCatalogue(connexion, "python-insider", "https://flux.test/python");
                assertEquals("{python}", valeur(connexion, "SELECT sujets FROM source_web WHERE cle_catalogue = 'python-insider'"));
                assertThrows(SQLException.class, () -> sourceCatalogue(connexion, "python-insider", "https://flux.test/autre"));
                sourceCatalogue(connexion, "autre", "https://flux.test/python");
                assertEquals("2", valeur(connexion, "SELECT count(*) FROM source_web WHERE adresse = 'https://flux.test/python'"),
                        "l'unicité des adresses relève du validateur du catalogue : deux versions peuvent les échanger");
                assertThrows(SQLException.class, () -> sourceCatalogue(connexion, "Mal_Forme", "https://flux.test/mal"));
                refuserPorteesIncoherentes(connexion, compte, espace);

                executer(connexion, ACTUALITE, null, null, "empreinte-catalogue");
                assertThrows(SQLException.class, () -> executer(connexion, ACTUALITE, null, null, "empreinte-catalogue"));
                executer(connexion, ACTUALITE, espace.toString(), null, "empreinte-catalogue");
                assertThrows(SQLException.class,
                        () -> executer(connexion, ACTUALITE, espace.toString(), compte.toString(), "empreinte-double"));
                assertEquals("{}", valeur(connexion, "SELECT argos_sujets_suivis()"));
            }
        }
    }

    /** Une source d'espace, une source personnelle, et une actualité de chacune. */
    private static void peuplerAvantV55(Connection connexion, UUID compte, UUID espace) throws SQLException {
        executer(connexion, "INSERT INTO compte(id, sujet_oidc, nom_affiche, email) VALUES (?, 'sujet-v55', 'Compte V55',"
                + " 'v55@argos.test')", compte);
        executer(connexion, "INSERT INTO espace(id, nom, cree_par) VALUES (?, 'Espace V55', ?)", espace, compte);
        executer(connexion, """
                INSERT INTO source_web (id, portee, espace_id, type, adresse, libelle, cree_par)
                VALUES (gen_random_uuid(), 'ESPACE', ?, 'FLUX', 'https://flux.test/espace', 'Flux', ?)
                """, espace, compte);
        executer(connexion, """
                INSERT INTO source_web (id, portee, proprietaire_id, type, adresse, libelle, cree_par)
                VALUES (gen_random_uuid(), 'PERSONNELLE', ?, 'FLUX', 'https://flux.test/perso', 'Flux', ?)
                """, compte, compte);
        executer(connexion, """
                INSERT INTO actualite (id, espace_id, empreinte, type, titre, texte, publie_le, recu_le)
                VALUES (gen_random_uuid(), ?, 'empreinte-espace', 'ARTICLE', 'Titre', '', now(), now())
                """, espace);
        executer(connexion, """
                INSERT INTO actualite (id, proprietaire_id, empreinte, type, titre, texte, publie_le, recu_le)
                VALUES (gen_random_uuid(), ?, 'empreinte-perso', 'ARTICLE', 'Titre', '', now(), now())
                """, compte);
    }

    private static void sourceCatalogue(Connection connexion, String cle, String adresse) throws SQLException {
        executer(connexion, """
                INSERT INTO source_web (id, portee, type, adresse, libelle, cle_catalogue, sujets)
                VALUES (gen_random_uuid(), 'CATALOGUE', 'FLUX', ?, 'Flux', ?, '{python}')
                """, adresse, cle);
    }

    /** Portée et colonnes du catalogue indissociables : aucune combinaison mixte n'est admise. */
    private static void refuserPorteesIncoherentes(Connection connexion, UUID compte, UUID espace) {
        String compteTexte = compte.toString();
        String espaceTexte = espace.toString();
        assertThrows(SQLException.class, () -> executer(connexion, SOURCE, "CATALOGUE", espaceTexte, null,
                "https://flux.test/a", null, "a", "{python}"));
        assertThrows(SQLException.class, () -> executer(connexion, SOURCE, "CATALOGUE", null, null,
                "https://flux.test/b", compteTexte, "b", "{python}"));
        assertThrows(SQLException.class, () -> executer(connexion, SOURCE, "CATALOGUE", null, null,
                "https://flux.test/c", null, "c", null));
        assertThrows(SQLException.class, () -> executer(connexion, SOURCE, "ESPACE", espaceTexte, null,
                "https://flux.test/d", compteTexte, "d", null));
        assertThrows(SQLException.class, () -> executer(connexion, SOURCE, "PERSONNELLE", null, compteTexte,
                "https://flux.test/e", compteTexte, null, "{python}"));
        assertThrows(SQLException.class, () -> executer(connexion, SOURCE, "ESPACE", espaceTexte, null,
                "https://flux.test/f", null, null, null));
    }
}
