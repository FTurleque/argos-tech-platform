package io.argos.aigateway;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.quarkus.runtime.StartupEvent;

/**
 * Borne de sortie de chaque tâche (IAG-07) : nombre maximal de jetons que le modèle peut produire pour une demande,
 * {@code argos.ia.jetons-sortie-max.<tâche>} s'il est défini, sinon {@code argos.ia.jetons-sortie-max}. Ollama lit une
 * borne négative comme « sans limite » : une borne nulle ou négative empêche le démarrage.
 */
@ApplicationScoped
public class BornesSortieIa {

    @ConfigProperty(name = "argos.ia.jetons-sortie-max")
    int jetonsSortieMaxParDefaut;

    @Inject
    Config config;

    @Inject
    RegistrePrompts registre;

    /** Nombre maximal de jetons de sortie de la tâche. */
    int jetonsSortieMax(String tache) {
        return config.getOptionalValue("argos.ia.jetons-sortie-max." + tache, Integer.class).orElse(jetonsSortieMaxParDefaut);
    }

    void verifierAuDemarrage(@Observes StartupEvent demarrage) {
        exigerBornesPositives();
    }

    /** Refuse une borne nulle ou négative, globale ou d'une tâche du registre. */
    void exigerBornesPositives() {
        for (PromptIa prompt : registre.tous()) {
            int borne = jetonsSortieMax(prompt.tache());
            if (borne < 1) {
                throw new IllegalStateException("argos.ia.jetons-sortie-max invalide pour la tâche " + prompt.tache()
                        + " : " + borne + ", un entier positif est attendu");
            }
        }
    }
}
