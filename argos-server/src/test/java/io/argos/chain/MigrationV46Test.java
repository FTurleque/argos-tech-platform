package io.argos.chain;

import static io.argos.testsupport.BaseJetable.executer;
import static io.argos.testsupport.BaseJetable.valeur;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.argos.alerting.Gravite;
import io.argos.testsupport.BaseJetable;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Migration V46 (changement {@code enrichir-ma-veille}, PRF-14) appliquée à une base à V44 peuplée : les avis existants
 * restent lisibles par {@code signal_public} et chacun porte le rang de sa gravité, celui de {@link Gravite#rang}, pour
 * chaque forme de gravité que la collecte écrit (casse, blancs, vecteur CVSS brut, absence).
 */
@QuarkusTest
class MigrationV46Test {

    private static final List<String> GRAVITES = Arrays.asList("CRITICAL", "HIGH", "MODERATE", "MEDIUM", "LOW", "critical",
            " High ", "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H", "", null);

    @Test
    void rangDeGraviteDeLaVueEgalAGraviteRang() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v46")) {
            jetable.migrer("44");
            try (Connection connexion = jetable.connecter()) {
                connexion.setAutoCommit(false);
                for (int numero = 0; numero < GRAVITES.size(); numero++) {
                    executer(connexion, """
                            INSERT INTO signal(id, source, external_id, severity, modified_at, collected_at, updated_at,
                                               content_hash, affected, current_version_id)
                            VALUES (md5('v46-s-' || ?::text)::uuid, 'OSV', 'V46-' || ?::text, ?, now(), now(), now(), repeat('a', 64),
                                    '[]', md5('v46-v-' || ?::text)::uuid)
                            """, numero, numero, GRAVITES.get(numero), numero);
                    executer(connexion, """
                            INSERT INTO signal_version(id, signal_id, version_no, content_hash, source_modified_at,
                                                       collected_at, raw_content)
                            VALUES (md5('v46-v-' || ?::text)::uuid, md5('v46-s-' || ?::text)::uuid, 1, repeat('a', 64), now(), now(),
                                    '{}')
                            """, numero, numero);
                }
                connexion.commit();
                connexion.setAutoCommit(true);
                jetable.migrer("46");

                List<Integer> attendus = new ArrayList<>();
                List<Integer> lus = new ArrayList<>();
                for (int numero = 0; numero < GRAVITES.size(); numero++) {
                    attendus.add(Gravite.rang(GRAVITES.get(numero)));
                    lus.add(Integer.valueOf(valeur(connexion,
                            "SELECT gravite_rang FROM signal_public WHERE external_id = ?", "V46-" + numero)));
                }
                assertEquals(attendus, lus);
                assertEquals("4", valeur(connexion, "SELECT max(gravite_rang) FROM signal_public"));
                assertEquals(String.valueOf(GRAVITES.size()), valeur(connexion, "SELECT count(*) FROM signal_public"));
            }
        }
    }
}
