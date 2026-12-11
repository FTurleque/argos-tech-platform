package io.argos.catalog;

import java.util.List;

/**
 * Contrôle des exemples d'une règle de sélection, commun aux catalogues de sujets et de médias (SUJ-09-S2, S4, S5) : au moins
 * {@value #EXEMPLES_MINIMUM} exemples pertinents et autant d'exemples hors sujet, chacun lisible ; puis, si la règle et ses
 * exemples sont lisibles, rejeu : un exemple pertinent doit être retenu par la règle, un exemple hors sujet doit être écarté.
 */
public final class ControleExemples {

    /** Nombre minimal d'exemples pertinents, et de hors sujet, d'une règle de sélection (SUJ-09-S4). */
    public static final int EXEMPLES_MINIMUM = 2;

    private static final String CHAMP_PERTINENTS = "regleSelection.exemplesPertinents";
    private static final String CHAMP_HORS_SUJET = "regleSelection.exemplesHorsSujet";

    /** Relevé d'une erreur sur un champ de la fiche contrôlée. */
    @FunctionalInterface
    public interface Signalement {

        void signaler(String champ, String message);
    }

    /**
     * Exemples d'une règle de sélection, avec leur lecture, leur rejeu et leur citation dans un message.
     *
     * @param <E> forme d'un exemple dans la fiche
     */
    public interface Exemples<E> {

        List<E> pertinents();

        List<E> horsSujet();

        /** Relève sous le champ les exemples illisibles de la liste ; vrai s'ils sont tous lisibles. */
        boolean lisibles(Signalement signalement, String champ, List<E> exemples);

        /** Vrai si la règle retient l'exemple. */
        boolean retient(E exemple);

        /** Exemple tel qu'un message d'erreur le nomme. */
        String citer(E exemple);
    }

    private ControleExemples() {
    }

    /**
     * Contrôle le nombre et la lecture des exemples, puis les rejoue si la règle et ses exemples sont lisibles.
     *
     * @param regleLisible vrai si le reste de la règle permet le rejeu
     */
    public static <E> void controler(Signalement signalement, boolean regleLisible, Exemples<E> exemples) {
        boolean lisibles = lisibles(signalement, CHAMP_PERTINENTS, exemples.pertinents(), exemples);
        lisibles &= lisibles(signalement, CHAMP_HORS_SUJET, exemples.horsSujet(), exemples);
        if (regleLisible && lisibles) {
            rejouer(signalement, exemples);
        }
    }

    /** Exemples assez nombreux, puis lisibles ; vrai s'ils peuvent être rejoués. */
    private static <E> boolean lisibles(Signalement signalement, String champ, List<E> exemplesDuChamp, Exemples<E> exemples) {
        boolean assez = exemplesDuChamp.size() >= EXEMPLES_MINIMUM;
        if (!assez) {
            signalement.signaler(champ, "au moins " + EXEMPLES_MINIMUM + " exemples attendus, " + exemplesDuChamp.size()
                    + " déclarés");
        }
        return exemples.lisibles(signalement, champ, exemplesDuChamp) && assez;
    }

    private static <E> void rejouer(Signalement signalement, Exemples<E> exemples) {
        for (E exemple : exemples.pertinents()) {
            if (!exemples.retient(exemple)) {
                signalement.signaler(CHAMP_PERTINENTS, "l'exemple " + exemples.citer(exemple) + " est écarté par la règle");
            }
        }
        for (E exemple : exemples.horsSujet()) {
            if (exemples.retient(exemple)) {
                signalement.signaler(CHAMP_HORS_SUJET, "l'exemple " + exemples.citer(exemple) + " est retenu par la règle");
            }
        }
    }
}
