package io.argos.inventory;

import java.io.IOException;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Plafonds de lecture d'une SBOM ou de manifestes (INV-17, INV-18), communs à l'import manuel et à l'import depuis une
 * forge : nombre de composants lus, écartés compris, et profondeur d'imbrication du JSON. Un document JSON est d'abord
 * parcouru en flux ({@link PreLectureComposants}) : la lecture s'arrête au premier composant ou au premier niveau
 * d'imbrication en trop, sans construire l'arbre du document. L'arbre n'est construit que sous les plafonds ; la
 * mémoire d'un refus reste ainsi bornée par la taille du document ({@code argos.inventory.max-document-bytes}), et le
 * plafond de composants borne aussi l'analyse et l'écriture de l'inventaire. Un dépassement lève
 * {@link PlafondDepasse}, dont le motif cite le plafond.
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
    private final JsonFactory fabrique;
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
        // La pré-lecture applique le plafond d'imbrication ; la borne du lecteur, juste au-dessus, protège sa pile.
        this.fabrique = JsonFactory.builder()
                .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(profondeurMax + 1).build())
                .build();
        this.lecteur = new ObjectMapper(fabrique);
    }

    /**
     * Arbre JSON du document, construit après une pré-lecture en flux qui vérifie les deux plafonds.
     *
     * @param nature nature du document dans le motif d'un refus ({@code JSON}, {@code package.json})
     * @param comptage ensemble des composants comptés par la pré-lecture
     * @throws PlafondDepasse si le nombre de composants ou l'imbrication dépasse son plafond, avant tout arbre
     * @throws InvalidDocumentException si le document n'est pas du JSON lisible ou dépasse une autre borne du lecteur
     */
    JsonNode lireJson(byte[] document, String nature, PreLectureComposants.Comptage comptage) {
        try {
            PreLectureComposants.parcourir(fabrique, document, comptage, this::verifierComposants,
                    profondeur -> verifierProfondeur(profondeur, nature));
            return lecteur.readTree(document);
        } catch (IOException erreur) {
            throw new InvalidDocumentException(nature + " illisible", erreur);
        }
    }

    private void verifierProfondeur(int profondeur, String nature) {
        if (profondeur > profondeurMax) {
            throw new PlafondDepasse(nature + " imbriqué sur plus de " + profondeurMax
                    + " niveaux (plafond argos.inventory.profondeur-max)");
        }
    }

    /**
     * Refuse un import dont le nombre de composants lus dépasse le plafond.
     *
     * @throws PlafondDepasse si {@code lus} dépasse le plafond de composants
     */
    void verifierComposants(int lus) {
        if (lus > composantsMax) {
            throw new PlafondDepasse("plus de " + composantsMax + " composants (plafond argos.inventory.composants-max)");
        }
    }
}
