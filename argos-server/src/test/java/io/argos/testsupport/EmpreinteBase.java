package io.argos.testsupport;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Empreinte du contenu de chaque table, lue sous le propriétaire de la base (hors RLS) : une modification invisible du
 * rôle appelant est détectée. Les journaux qu'un refus écrit lui-même sont ignorés.
 */
public final class EmpreinteBase {

    /** Tables qu'un appel refusé alimente : le journal des refus d'accès (ACC-06). */
    private static final Set<String> JOURNAUX_DES_REFUS = Set.of("refus_acces");

    private static final String SEPARATEUR_TABLES = ";";
    private static final String SEPARATEUR_EMPREINTE = "=";

    private EmpreinteBase() {
    }

    /** Empreinte par table, journaux des refus exclus. */
    public static Map<String, String> lire(TestDb base) {
        List<String> tables = base.tablesDuSchema().stream()
                .filter(table -> !JOURNAUX_DES_REFUS.contains(table)).toList();
        String requetes = tables.stream()
                .map(table -> "SELECT '" + table + "' AS nom, md5(coalesce(string_agg(ligne::text, '|' ORDER BY ligne::text), '')) "
                        + "AS empreinte FROM " + table + " AS ligne")
                .collect(Collectors.joining(" UNION ALL "));
        String lues = base.string("SELECT string_agg(nom || '=' || empreinte, '" + SEPARATEUR_TABLES + "') FROM ("
                + requetes + ") AS contenu");
        return Arrays.stream(lues.split(SEPARATEUR_TABLES))
                .map(entree -> entree.split(SEPARATEUR_EMPREINTE, 2))
                .collect(Collectors.toMap(entree -> entree[0], entree -> entree[1]));
    }

    /** Tables dont le contenu diffère entre deux empreintes. */
    public static Set<String> tablesModifiees(Map<String, String> avant, Map<String, String> apres) {
        Set<String> modifiees = new TreeSet<>();
        avant.forEach((table, empreinte) -> {
            if (!empreinte.equals(apres.get(table))) {
                modifiees.add(table);
            }
        });
        return modifiees;
    }
}
