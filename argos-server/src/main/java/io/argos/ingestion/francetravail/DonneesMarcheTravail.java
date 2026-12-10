package io.argos.ingestion.francetravail;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Données lues de l'API Marché du travail de France Travail, déjà contrôlées. */
public final class DonneesMarcheTravail {

    private DonneesMarcheTravail() {
    }

    /** Unité d'un salaire, telle que publiée (EMP-06). */
    public enum UniteSalaire { BRUT_ANNUEL, BRUT_MENSUEL, BRUT_HORAIRE }

    /**
     * Valeur d'un indicateur pour une période.
     *
     * @param nombre   valeur numérique ; {@code null} pour un indicateur textuel
     * @param texte    valeur textuelle ; {@code null} pour un indicateur numérique
     * @param unite    unité d'un salaire ; {@code null} pour les autres indicateurs
     * @param publieLe date de publication par France Travail ; {@code null} si elle n'est pas donnée
     */
    public record Publication(IndicateurMarche indicateur, LocalDate debut, LocalDate fin, BigDecimal nombre, String texte,
            UniteSalaire unite, LocalDate publieLe) {
    }

    /**
     * Publications lues d'une ressource, dans l'ordre de la source, et nombre de lignes écartées parce qu'illisibles : une
     * absence de publication (secret statistique, petit effectif) est une liste vide, jamais un zéro.
     */
    public record Reponse(List<Publication> publications, int ecartees) {

        public Reponse {
            publications = List.copyOf(publications);
        }
    }
}
