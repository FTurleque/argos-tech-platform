package io.argos.commun;

import java.sql.SQLException;

/**
 * Échec d'accès à la base de données, cause SQL conservée : la panne que les frontières d'erreur reconnaissent à ce
 * type (arc42 §8.5). Les refus attendus de la base (unicité, clé étrangère, droit) se reconnaissent ici, à partir de
 * l'état SQL de la cause.
 */
public class ErreurBase extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private static final String ETAT_UNICITE = "23505";
    private static final String ETAT_CLE_ETRANGERE = "23503";
    private static final String ETAT_DROIT_INSUFFISANT = "42501";

    public ErreurBase(String message, Throwable cause) {
        super(message, cause);
    }

    /** Vrai si la base a refusé une valeur qui existe déjà (contrainte d'unicité). */
    public boolean violationUnicite() {
        return aPourEtat(ETAT_UNICITE);
    }

    /** Vrai si la base a refusé une référence à une ligne absente (clé étrangère). */
    public boolean violationCleEtrangere() {
        return aPourEtat(ETAT_CLE_ETRANGERE);
    }

    /** Vrai si la base a refusé l'opération faute de droit (privilège ou politique RLS). */
    public boolean droitRefuse() {
        return aPourEtat(ETAT_DROIT_INSUFFISANT);
    }

    private boolean aPourEtat(String etat) {
        return getCause() instanceof SQLException cause && etat.equals(cause.getSQLState());
    }
}
