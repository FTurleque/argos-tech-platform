package io.argos.api.comptes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Matrice d'isolation par objet ({@code securite/matrice-isolation.tsv}) : des lignes d'appels, et des exclusions
 * motivées pour les opérations dont l'objet n'appartient à aucun espace ni à aucun compte.
 *
 * @param lignes     appels à prouver
 * @param exclusions motif d'exclusion par opération
 */
record MatriceIsolation(List<Ligne> lignes, Map<String, String> exclusions) {

    private static final String RESSOURCE = "/securite/matrice-isolation.tsv";
    private static final String SEPARATEUR = "\t";
    private static final String ABSENT = "-";
    private static final String EXCLUSION = "EXCLUE";
    private static final int COLONNES_EXCLUSION = 3;
    private static final int COLONNES_APPEL = 8;

    /**
     * Appel d'une opération sur un objet réel.
     *
     * @param operation « MÉTHODE /chemin » du document OpenAPI
     * @param sorteObjet sorte d'objet visé
     * @param chemin    chemin et paramètres de requête, avec les repères du jeu
     * @param corps     corps JSON avec les repères du jeu, vide sans corps
     * @param temoin    rôle autorisé qui rejoue le même appel, vide pour un chemin croisé entre deux espaces
     * @param codeTemoin code attendu du rôle autorisé
     * @param refuses   rôles qui ne doivent pas atteindre l'objet
     * @param code      code attendu pour ces rôles
     */
    record Ligne(String operation, String sorteObjet, String chemin, String corps, String temoin, int codeTemoin,
            List<String> refuses, int code) {

        String methode() {
            return operation.substring(0, operation.indexOf(' '));
        }

        boolean aEffet() {
            return !"GET".equals(methode());
        }

        String intitule() {
            return operation + " [" + sorteObjet + "] " + chemin;
        }
    }

    static MatriceIsolation lire() throws IOException {
        try (InputStream flux = MatriceIsolation.class.getResourceAsStream(RESSOURCE)) {
            assertTrue(flux != null, "matrice d'isolation absente : " + RESSOURCE);
            List<Ligne> lignes = new ArrayList<>();
            Map<String, String> exclusions = new LinkedHashMap<>();
            new String(flux.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(texte -> !texte.isBlank() && !texte.startsWith("#") && !texte.startsWith("operation"))
                    .map(texte -> texte.split(SEPARATEUR, -1))
                    .forEach(cellules -> {
                        if (EXCLUSION.equals(cellules[1])) {
                            assertEquals(COLONNES_EXCLUSION, cellules.length, "colonnes de l'exclusion " + cellules[0]);
                            exclusions.put(cellules[0], cellules[2]);
                        } else {
                            lignes.add(ligne(cellules));
                        }
                    });
            return new MatriceIsolation(lignes, exclusions);
        }
    }

    /** Opérations décrites, par un appel ou par une exclusion. */
    Set<String> operations() {
        Set<String> operations = new LinkedHashSet<>(exclusions.keySet());
        lignes.forEach(ligne -> operations.add(ligne.operation()));
        return operations;
    }

    private static Ligne ligne(String[] cellules) {
        assertEquals(COLONNES_APPEL, cellules.length, "colonnes de la ligne " + String.join(" ", cellules));
        String temoin = facultatif(cellules[4]);
        return new Ligne(cellules[0], cellules[1], cellules[2], facultatif(cellules[3]), temoin,
                temoin.isEmpty() ? 0 : Integer.parseInt(cellules[5]), List.of(cellules[6].split(",")),
                Integer.parseInt(cellules[7].strip()));
    }

    private static String facultatif(String cellule) {
        return ABSENT.equals(cellule) ? "" : cellule;
    }
}
