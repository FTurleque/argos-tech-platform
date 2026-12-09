package io.argos.ingestion.francetravail;

/**
 * Les sept indicateurs de l'API Marché du travail de France Travail collectés pour un baromètre (EMP-04-S3). Le nom de chaque
 * valeur est celui de la colonne {@code indicateur} de la table {@code emploi_publication}.
 */
public enum IndicateurMarche {

    DEMANDEURS_INSCRITS(Nature.NOMBRE),
    NOUVEAUX_DEMANDEURS(Nature.NOMBRE),
    OFFRES_ENREGISTREES(Nature.NOMBRE),
    EMBAUCHES(Nature.NOMBRE),
    DYNAMIQUE_EMPLOI(Nature.TEXTE),
    DIFFICULTES_RECRUTEMENT(Nature.TEXTE),
    SALAIRE_PROPOSE(Nature.MONTANT);

    /** Forme de la valeur publiée pour un indicateur. */
    enum Nature {
        /** Effectif ou nombre d'offres : nombre positif ou nul. */
        NOMBRE,
        /** Appréciation publiée en toutes lettres (« fortes », « très fortes »). */
        TEXTE,
        /** Montant accompagné de son unité (brut annuel, mensuel ou horaire). */
        MONTANT
    }

    private final Nature nature;

    IndicateurMarche(Nature nature) {
        this.nature = nature;
    }

    Nature nature() {
        return nature;
    }

    /** Vrai si la valeur publiée est un texte, et non un nombre. */
    public boolean textuel() {
        return nature == Nature.TEXTE;
    }

    /** Vrai si la valeur est un montant qui porte son unité. */
    public boolean avecUnite() {
        return nature == Nature.MONTANT;
    }
}
