package io.argos.api.comptes;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** La règle de complétude de la matrice d'isolation détecte une opération sur objet qui n'y figure pas. */
class OperationsSurObjetTest {

    private static final String DOCUMENT = """
            {"paths": {
              "/api/v1/fictif/{id}": {"get": {}},
              "/api/v1/fictif": {
                "get": {"parameters": [{"in": "query", "name": "page", "schema": {"type": "integer"}}]},
                "put": {"parameters": [{"in": "query", "name": "espace", "schema": {"type": "string", "format": "uuid"}}]},
                "post": {"requestBody": {"content": {"application/json": {"schema": {"$ref": "#/components/schemas/Fictif"}}}}}
              }
            },
            "components": {"schemas": {
              "Fictif": {"type": "object", "properties": {
                "suivant": {"$ref": "#/components/schemas/Fictif"},
                "comptes": {"type": "array", "items": {"$ref": "#/components/schemas/Identifiant"}}}},
              "Identifiant": {"type": "string", "format": "uuid"}
            }}}
            """;

    @Test
    void operationSurObjetAbsenteDeLaMatriceDetectee() throws JsonProcessingException {
        OperationsSurObjet regle = new OperationsSurObjet(new ObjectMapper().readTree(DOCUMENT));

        assertEquals(Set.of("GET /api/v1/fictif/{id}", "PUT /api/v1/fictif", "POST /api/v1/fictif"), regle.toutes(),
                "paramètre de chemin, identifiant en requête et identifiant du corps ; la pagination seule ne compte pas");
        assertEquals(Set.of("PUT /api/v1/fictif", "POST /api/v1/fictif"),
                regle.sansLigne(Set.of("GET /api/v1/fictif/{id}")));
        assertEquals(Set.of(), regle.sansLigne(regle.toutes()));
    }
}
