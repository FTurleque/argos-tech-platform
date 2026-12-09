package io.argos.emploi;

import java.time.Instant;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.ingestion.francetravail.DonneesMarcheTravail.Publication;

/**
 * Écriture des publications d'indicateurs du marché du travail (EMP-04, INV-8) dans {@code emploi_publication}, seule table
 * que ce service écrit. Une publication est unique par métier, territoire, indicateur et période : une période nouvelle
 * s'ajoute sans effacer les précédentes ; la même période republiée à l'identique n'écrit rien ; republiée avec une autre
 * valeur, elle remplace la valeur et garde l'instant de la correction.
 */
@ApplicationScoped
public class StockPublications {

    /** Effet de l'écriture d'une publication. */
    enum Issue { CREEE, CORRIGEE, INCHANGEE }

    private static final String ENREGISTRER = """
            INSERT INTO emploi_publication (id, code_rome, territoire, indicateur, periode_debut, periode_fin, valeur_nombre,
                                            valeur_texte, unite, publie_le, collecte_le)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (code_rome, territoire, indicateur, periode_debut, periode_fin) DO UPDATE
               SET valeur_nombre = EXCLUDED.valeur_nombre, valeur_texte = EXCLUDED.valeur_texte, unite = EXCLUDED.unite,
                   publie_le = COALESCE(EXCLUDED.publie_le, emploi_publication.publie_le),
                   corrige_le = EXCLUDED.collecte_le, collecte_le = EXCLUDED.collecte_le
             WHERE emploi_publication.valeur_nombre IS DISTINCT FROM EXCLUDED.valeur_nombre
                OR emploi_publication.valeur_texte IS DISTINCT FROM EXCLUDED.valeur_texte
                OR emploi_publication.unite IS DISTINCT FROM EXCLUDED.unite
            RETURNING (xmax = 0)
            """;

    @Inject
    Jdbc jdbc;

    /** Écrit la publication d'un métier et d'un territoire ; une écriture sans effet ne touche aucune ligne. */
    Issue enregistrer(String codeRome, String territoire, Publication publication, Instant instant) {
        var effets = jdbc.lister(ENREGISTRER, Jdbc.parametres(UUID.randomUUID(), codeRome, territoire,
                publication.indicateur().name(), publication.debut(), publication.fin(), publication.nombre(),
                publication.texte(), publication.unite() == null ? null : publication.unite().name(), publication.publieLe(),
                Conversions.utc(instant)), ligne -> ligne.getBoolean(1));
        if (effets.isEmpty()) {
            return Issue.INCHANGEE;
        }
        return effets.get(0) ? Issue.CREEE : Issue.CORRIGEE;
    }
}
