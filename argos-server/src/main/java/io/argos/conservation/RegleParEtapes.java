package io.argos.conservation;

import java.time.Instant;
import java.util.List;

import jakarta.inject.Inject;

import io.argos.commun.Conversions;

/**
 * Règle de conservation qui supprime, dans l'ordre de ses étapes, les lignes antérieures à la limite (DATA-0056) : la
 * sous-classe, déclarée par le module propriétaire des tables, fournit son nom et une suppression par lots par étape,
 * dont les paramètres sont la limite puis la taille du lot. L'ordre des étapes respecte les références entre les lignes.
 */
public abstract class RegleParEtapes implements RegleConservation {

    @Inject
    SuppressionParLots suppression;

    private final String nomRegle;
    private final List<String> etapes;

    /**
     * @param etapes suppressions par lots, constantes du module propriétaire ({@code … < ? … LIMIT ?})
     */
    protected RegleParEtapes(String nomRegle, String... etapes) {
        this.nomRegle = nomRegle;
        this.etapes = List.of(etapes);
    }

    @Override
    public String nom() {
        return nomRegle;
    }

    @Override
    public long purger(Instant limite) {
        Object horodatage = Conversions.utc(limite);
        long total = 0;
        for (String etape : etapes) {
            total += suppression.supprimer(etape, horodatage);
        }
        return total;
    }
}
