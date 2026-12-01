package io.argos.api.comptes;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Règle de complétude de la matrice d'isolation : une opération du document OpenAPI désigne un objet quand son chemin
 * porte un paramètre, ou quand un paramètre de requête ou une propriété du corps est un identifiant (format
 * {@code uuid}). Chacune figure dans la matrice, par une ligne d'appels ou par une exclusion motivée.
 */
final class OperationsSurObjet {

    private static final String FORMAT_IDENTIFIANT = "uuid";
    private static final String SCHEMA = "schema";

    private final JsonNode document;

    OperationsSurObjet(JsonNode document) {
        this.document = document;
    }

    /** Opérations « MÉTHODE /chemin » qui désignent un objet, dans l'ordre du document. */
    Set<String> toutes() {
        Set<String> operations = new LinkedHashSet<>();
        for (Iterator<Map.Entry<String, JsonNode>> chemins = document.path("paths").fields(); chemins.hasNext();) {
            Map.Entry<String, JsonNode> chemin = chemins.next();
            chemin.getValue().fields().forEachRemaining(methode -> {
                if (chemin.getKey().contains("{") || designeUnObjet(methode.getValue())) {
                    operations.add(methode.getKey().toUpperCase(Locale.ROOT) + " " + chemin.getKey());
                }
            });
        }
        return operations;
    }

    /** Opérations qui désignent un objet sans figurer parmi les opérations couvertes. */
    Set<String> sansLigne(Set<String> couvertes) {
        Set<String> manquantes = toutes();
        manquantes.removeAll(couvertes);
        return manquantes;
    }

    private boolean designeUnObjet(JsonNode operation) {
        for (JsonNode parametre : operation.path("parameters")) {
            if (porteUnIdentifiant(parametre.path(SCHEMA), new HashSet<>())) {
                return true;
            }
        }
        for (JsonNode contenu : operation.path("requestBody").path("content")) {
            if (porteUnIdentifiant(contenu.path(SCHEMA), new HashSet<>())) {
                return true;
            }
        }
        return false;
    }

    /** Vrai si le schéma, ses éléments ou ses propriétés sont des identifiants ; les références sont suivies. */
    private boolean porteUnIdentifiant(JsonNode schema, Set<String> referencesVues) {
        if (schema.has("$ref")) {
            String reference = schema.get("$ref").asText();
            return referencesVues.add(reference)
                    && porteUnIdentifiant(document.at(reference.substring(1)), referencesVues);
        }
        if (FORMAT_IDENTIFIANT.equals(schema.path("format").asText())) {
            return true;
        }
        if (schema.has("items") && porteUnIdentifiant(schema.get("items"), referencesVues)) {
            return true;
        }
        for (JsonNode propriete : schema.path("properties")) {
            if (porteUnIdentifiant(propriete, referencesVues)) {
                return true;
            }
        }
        return false;
    }
}
