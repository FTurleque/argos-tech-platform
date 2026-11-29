package io.argos.inventory;

import java.io.IOException;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.exc.StreamConstraintsException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Plafonds de lecture d'une SBOM ou de manifestes (INV-17), communs à l'import manuel et à l'import depuis une forge :
 * nombre de composants lus, écartés compris, et profondeur d'imbrication du JSON. Le lecteur JSON s'arrête au premier
 * niveau d'imbrication en trop, sans construire l'arbre du document entier ; le compte des composants est fait pendant
 * le parcours. Un dépassement lève {@link PlafondDepasse}, dont le motif cite le plafond.
 *
 * @see #PAR_DEFAUT
 */
public final class PlafondsLecture {

    /** Composants lus au plus par import ({@code argos.inventory.composants-max}). */
    public static final int COMPOSANTS_MAX_PAR_DEFAUT = 10_000;

    /** Profondeur d'imbrication JSON au plus ({@code argos.inventory.profondeur-max}). */
    public static final int PROFONDEUR_MAX_PAR_DEFAUT = 64;

    /** Plafonds par défaut de la configuration de production. */
    public static final PlafondsLecture PAR_DEFAUT = new PlafondsLecture(COMPOSANTS_MAX_PAR_DEFAUT, PROFONDEUR_MAX_PAR_DEFAUT);

    private final int composantsMax;
    private final int profondeurMax;
    private final ObjectMapper lecteur;

    /**
     * @param composantsMax composants lus au plus, au moins 1
     * @param profondeurMax profondeur d'imbrication JSON au plus, au moins 1
     */
    public PlafondsLecture(int composantsMax, int profondeurMax) {
        if (composantsMax < 1 || profondeurMax < 1) {
            throw new IllegalArgumentException("plafonds de lecture de l'inventaire : valeurs strictement positives attendues");
        }
        this.composantsMax = composantsMax;
        this.profondeurMax = profondeurMax;
        this.lecteur = new ObjectMapper(JsonFactory.builder()
                .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(profondeurMax).build())
                .build());
    }

    /** Composants lus au plus. */
    public int composantsMax() {
        return composantsMax;
    }

    /** Profondeur d'imbrication JSON au plus. */
    public int profondeurMax() {
        return profondeurMax;
    }

    /**
     * Arbre JSON du document, lu sous le plafond d'imbrication.
     *
     * @param nature nature du document dans le motif d'un refus ({@code JSON}, {@code package.json})
     * @throws PlafondDepasse si l'imbrication dépasse le plafond
     * @throws InvalidDocumentException si le document n'est pas du JSON lisible
     */
    JsonNode lireJson(byte[] document, String nature) {
        try {
            return lecteur.readTree(document);
        } catch (StreamConstraintsException imbrication) {
            throw new PlafondDepasse(nature + " imbriqué sur plus de " + profondeurMax
                    + " niveaux (plafond argos.inventory.profondeur-max)", imbrication);
        } catch (IOException erreur) {
            throw new InvalidDocumentException(nature + " illisible", erreur);
        }
    }

    /**
     * Refuse un import dont le nombre de composants lus dépasse le plafond.
     *
     * @throws PlafondDepasse si {@code lus} dépasse {@link #composantsMax()}
     */
    void verifierComposants(int lus) {
        if (lus > composantsMax) {
            throw new PlafondDepasse("plus de " + composantsMax + " composants (plafond argos.inventory.composants-max)");
        }
    }
}
