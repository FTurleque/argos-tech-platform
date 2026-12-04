package io.argos.signal.web;

import java.util.UUID;

import io.argos.testsupport.TestDb;

/** Échéance de collecte des sources de veille web, posée par les tests. */
final class EcheanceDesSources {

    private EcheanceDesSources() {
    }

    /** La source est à collecter au prochain passage du planificateur. */
    static void rendreEchue(TestDb baseDeTest, UUID source) {
        baseDeTest.exec("UPDATE source_web SET prochaine_collecte_le = now() - interval '1 minute' WHERE id = ?", source);
    }
}
