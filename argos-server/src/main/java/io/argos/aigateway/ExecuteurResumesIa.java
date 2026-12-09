package io.argos.aigateway;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.execution.ExecuteurBorne;

/**
 * Exécuteur des résumés d'éléments de veille produits en arrière-plan (IAG-06, arc42 §8.5) : hors du pool commun, un fil
 * et une file de soixante-quatre demandes par défaut ({@code argos.ia.resumes.fils}, {@code .fils-max}, {@code .file}) ;
 * une file pleine laisse l'élément sans résumé jusqu'à une consultation ultérieure.
 */
@ApplicationScoped
public class ExecuteurResumesIa extends ExecuteurBorne {

    public ExecuteurResumesIa() {
        super("argos-resumes-veille", "argos.ia.resumes");
    }
}
