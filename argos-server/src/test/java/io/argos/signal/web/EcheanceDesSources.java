package io.argos.signal.web;

import java.util.UUID;

import io.argos.testsupport.TestDb;

/** Échéance de collecte des sources de veille web, posée par les tests. */
final class EcheanceDesSources {

    private static final String ETAT_SOURCE = "SELECT etat || '|' || echecs_consecutifs || '|' || coalesce(derniere_erreur, '')"
            + " || '|' || prochaine_collecte_le || '|' || coalesce(derniere_collecte_le::text, '') FROM source_web WHERE id = ?";

    private EcheanceDesSources() {
    }

    /** État complet de la source, échéance et dernière collecte comprises, à comparer avant et après un passage. */
    static String etat(TestDb baseDeTest, UUID source) {
        return baseDeTest.string(ETAT_SOURCE, source);
    }

    /** La source est à collecter au prochain passage du planificateur. */
    static void rendreEchue(TestDb baseDeTest, UUID source) {
        baseDeTest.exec("UPDATE source_web SET prochaine_collecte_le = now() - interval '1 minute' WHERE id = ?", source);
    }
}
