package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.junit.jupiter.api.Test;

import io.argos.entites.TypeEntite;

/** ENT-24 : la description OpenAPI du paramètre « type » de la recherche d'entités suit les types acceptés. */
class DescriptionTypeEntiteTest {

    @Test
    void laDescriptionDuTypeNommeChaqueTypeDEntite() throws NoSuchFieldException {
        String description = EntitesResource.DemandeEntites.class.getDeclaredField("type")
                .getAnnotation(Parameter.class).description();

        for (TypeEntite type : TypeEntite.values()) {
            assertTrue(description.contains(type.name()), "type absent de la description : " + type);
        }
    }
}
