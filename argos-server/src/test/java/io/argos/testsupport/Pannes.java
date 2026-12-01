package io.argos.testsupport;

import java.sql.SQLException;

import io.argos.commun.ErreurBase;

/** Panne d'accès aux données simulée, du type que les frontières d'erreur reconnaissent (arc42 §8.5). */
public final class Pannes {

    private Pannes() {
    }

    /** Erreur que lève un accès sur une base injoignable. */
    public static ErreurBase baseInjoignable() {
        return new ErreurBase("panne simulée d'accès aux données",
                new SQLException("base simulée injoignable", DataSourceEnPanne.ETAT_CONNEXION_IMPOSSIBLE));
    }
}
