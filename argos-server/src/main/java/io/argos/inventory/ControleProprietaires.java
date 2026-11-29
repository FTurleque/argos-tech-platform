package io.argos.inventory;

import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.scm.ProprietaireNonAdmis;
import io.argos.scm.ProprietairesAdmis;

/**
 * Contrôle, à la saisie d'un dépôt, que son propriétaire est admis par l'exploitant (INV-15) : même règle que celle
 * appliquée par le module {@code scm} avant toute lecture, sans requête vers la forge.
 */
@ApplicationScoped
public class ControleProprietaires {

    private final ProprietairesAdmis proprietairesAdmis;

    @Inject
    public ControleProprietaires(ProprietairesAdmis proprietairesAdmis) {
        this.proprietairesAdmis = proprietairesAdmis;
    }

    /**
     * Propriétaire refusé du dépôt saisi : celui extrait de l'identifiant, ou l'identifiant entier s'il ne s'en déduit
     * pas (identifiant GitLab numérique) ; vide si le dépôt est admis.
     */
    public Optional<String> proprietaireRefuse(DepotProjet depot) {
        try {
            proprietairesAdmis.verifier(depot.forge(), depot.depot());
            return Optional.empty();
        } catch (ProprietaireNonAdmis refus) {
            return Optional.of(refus.proprietaire());
        }
    }
}
