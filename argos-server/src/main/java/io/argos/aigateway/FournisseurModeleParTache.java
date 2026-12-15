package io.argos.aigateway;

import java.io.IOException;
import java.util.Set;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Alternative;
import jakarta.inject.Inject;

import io.argos.aigateway.heimdall.FournisseurHeimdall;
import io.argos.aigateway.ollama.FournisseurOllama;

/**
 * Fournisseur injecté dans {@link PasserelleIa} : il choisit, pour chaque requête, le fournisseur qui la sert. Les trois
 * tâches de résumé ({@code resume-alerte}, {@code resume-actualite}, {@code resume-avis}) passent par HEIMDALL quand
 * {@code argos.ia.heimdall.active} vaut {@code true} ; toutes les autres tâches, et toutes les tâches tant que HEIMDALL
 * est désactivé (valeur par défaut), passent par Ollama direct. Le retour à Ollama ne demande donc que la
 * configuration. Aucun repli d'un fournisseur sur l'autre : une panne de HEIMDALL reste une panne.
 */
@Alternative
@Priority(1)
@ApplicationScoped
public class FournisseurModeleParTache implements FournisseurModele {

    /** Tâches servies par HEIMDALL quand il est actif : ses résumés sont les seuls qu'il sait produire. */
    static final Set<String> TACHES_HEIMDALL = Set.of(RegistrePrompts.RESUME_ALERTE, RegistrePrompts.RESUME_ACTUALITE,
            RegistrePrompts.RESUME_AVIS);

    @Inject
    FournisseurOllama ollama;

    @Inject
    FournisseurHeimdall heimdall;

    @Override
    public String nom(String tache) {
        return choisir(tache).nom(tache);
    }

    @Override
    public Reponse executer(Requete requete) throws IOException, InterruptedException {
        return choisir(requete.tache()).executer(requete);
    }

    private FournisseurModele choisir(String tache) {
        return heimdall.actif() && TACHES_HEIMDALL.contains(tache) ? heimdall : ollama;
    }
}
