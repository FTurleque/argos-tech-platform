package io.argos.inventory;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.IntConsumer;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;

/**
 * Pré-lecture en flux d'un document d'inventaire (INV-18) : compte les composants qu'il déclare sans construire son
 * arbre, et passe chaque nouveau total au contrôle du plafond, qui arrête la lecture au premier dépassement. L'état
 * retenu se limite à un compteur et à la pile des contextes ouverts, dont chaque nouvelle taille est passée au contrôle
 * d'imbrication.
 *
 * <p>L'ensemble compté est celui que les lecteurs comptent ensuite sur l'arbre : pour une SBOM CycloneDX, chaque
 * valeur du tableau {@code components} de la racine puis, récursivement, du champ {@code components} de chaque
 * composant compté ({@code metadata.component} exclu) ; pour un {@code package.json}, chaque entrée de l'objet
 * {@code dependencies} de la racine.
 */
final class PreLectureComposants {

    /** Ensemble compté, selon la nature du document. */
    enum Comptage {
        /** Composants d'une SBOM CycloneDX, imbriqués compris. */
        SBOM,
        /** Dépendances d'un {@code package.json}. */
        PACKAGE_JSON
    }

    /** Rôle d'un objet ou d'un tableau ouvert pendant la lecture. */
    private enum Contexte {
        /** Objet racine du document. */
        RACINE,
        /** Conteneur dont chaque valeur est un composant compté. */
        LISTE_COMPTEE,
        /** Composant CycloneDX, dont le champ {@code components} est à son tour compté. */
        COMPOSANT,
        /** Tout autre conteneur, parcouru sans compter. */
        AUTRE
    }

    private static final String CHAMP_COMPOSANTS = "components";
    private static final String CHAMP_DEPENDANCES = "dependencies";

    private final Comptage comptage;
    private final Deque<Contexte> contextes = new ArrayDeque<>();
    private String champCourant;
    private int lus;

    private PreLectureComposants(Comptage comptage) {
        this.comptage = comptage;
    }

    /**
     * Parcourt le document jusqu'au bout, ou jusqu'à ce que le contrôle lève une exception.
     *
     * @param controle reçoit le nombre de composants lus après chaque composant
     * @param imbrication reçoit le nombre de conteneurs ouverts après chaque ouverture
     * @throws IOException si le document n'est pas du JSON lisible ou dépasse une contrainte du lecteur
     */
    static void parcourir(JsonFactory fabrique, byte[] document, Comptage comptage, IntConsumer controle,
            IntConsumer imbrication) throws IOException {
        PreLectureComposants lecture = new PreLectureComposants(comptage);
        try (JsonParser lecteurFlux = fabrique.createParser(document)) {
            for (JsonToken jeton = lecteurFlux.nextToken(); jeton != null; jeton = lecteurFlux.nextToken()) {
                lecture.recevoir(jeton, lecteurFlux, controle);
                if (jeton.isStructStart()) {
                    imbrication.accept(lecture.contextes.size());
                }
            }
        }
    }

    private void recevoir(JsonToken jeton, JsonParser lecteurFlux, IntConsumer controle) throws IOException {
        if (jeton == JsonToken.FIELD_NAME) {
            champCourant = lecteurFlux.currentName();
            return;
        }
        if (jeton.isStructEnd()) {
            contextes.pop();
            return;
        }
        Contexte parent = contextes.peek();
        if (parent == Contexte.LISTE_COMPTEE) {
            lus++;
            controle.accept(lus);
        }
        if (jeton.isStructStart()) {
            contextes.push(contexteOuvert(parent, jeton));
        }
        champCourant = null;
    }

    private Contexte contexteOuvert(Contexte parent, JsonToken jeton) {
        if (parent == null) {
            return jeton == JsonToken.START_OBJECT ? Contexte.RACINE : Contexte.AUTRE;
        }
        return switch (parent) {
            case RACINE -> listeRacine(jeton) ? Contexte.LISTE_COMPTEE : Contexte.AUTRE;
            case LISTE_COMPTEE -> elementCompte(jeton);
            case COMPOSANT -> CHAMP_COMPOSANTS.equals(champCourant) ? Contexte.LISTE_COMPTEE : Contexte.AUTRE;
            case AUTRE -> Contexte.AUTRE;
        };
    }

    /** Conteneur ouvert comme valeur d'une liste comptée : un objet d'une SBOM est un composant. */
    private Contexte elementCompte(JsonToken jeton) {
        return comptage == Comptage.SBOM && jeton == JsonToken.START_OBJECT ? Contexte.COMPOSANT : Contexte.AUTRE;
    }

    /** Liste comptée de la racine : tableau {@code components} d'une SBOM, objet {@code dependencies} d'un manifeste. */
    private boolean listeRacine(JsonToken jeton) {
        return switch (comptage) {
            case SBOM -> CHAMP_COMPOSANTS.equals(champCourant) && jeton == JsonToken.START_ARRAY;
            case PACKAGE_JSON -> CHAMP_DEPENDANCES.equals(champCourant) && jeton == JsonToken.START_OBJECT;
        };
    }
}
