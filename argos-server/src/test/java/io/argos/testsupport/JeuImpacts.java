package io.argos.testsupport;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Jeux volumineux d'avis, de composants et d'impacts, écrits par instructions ensemblistes sous l'utilisateur de
 * connexion (hors RLS), comme la collecte et la corrélation. L'avis de rang {@code n} d'un préfixe a pour référence
 * {@code préfixe-n} ; il est d'autant plus ancien que son rang est grand (une minute par rang).
 */
@ApplicationScoped
public class JeuImpacts {

    /** Date de publication et de modification de l'avis de rang 0. */
    public static final Instant ORIGINE = Instant.parse("2026-11-20T00:00:00Z");

    @Inject
    TestDb baseDeTest;

    /** Plage de rangs, bornes comprises. */
    public record Rangs(int premier, int dernier) {
    }

    /** Avis OSV {@code préfixe-premier} à {@code préfixe-dernier}, avec leur version courante. */
    public void avis(String prefixe, Rangs rangs) {
        // Contrainte signal_current_version_fk différée : les signaux et leurs versions dans une même transaction.
        baseDeTest.exec("""
                BEGIN;
                INSERT INTO signal (id, source, external_id, title, summary, severity, published_at, modified_at,
                                    collected_at, updated_at, content_hash, affected, current_version_id)
                SELECT md5('%1$s-s-' || n)::uuid, 'OSV', '%1$s-' || n, 'Avis %1$s ' || n, 'Résumé', 'HIGH',
                       timestamptz '%4$s' - n * interval '1 minute', timestamptz '%4$s' - n * interval '1 minute',
                       now(), now(), md5('%1$s-' || n) || md5('%1$s-' || n), '[]', md5('%1$s-v-' || n)::uuid
                FROM generate_series(%2$d, %3$d) n;
                INSERT INTO signal_version (id, signal_id, version_no, content_hash, source_modified_at, collected_at,
                                            raw_content)
                SELECT md5('%1$s-v-' || n)::uuid, md5('%1$s-s-' || n)::uuid, 1, md5('%1$s-' || n) || md5('%1$s-' || n),
                       now(), now(), '{}'
                FROM generate_series(%2$d, %3$d) n;
                COMMIT;
                """.formatted(prefixe, rangs.premier(), rangs.dernier(), OffsetDateTime.ofInstant(ORIGINE, ZoneOffset.UTC)));
    }

    /** Identifiant de l'avis de rang donné. */
    public UUID avisId(String prefixe, int rang) {
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", prefixe + "-" + rang);
    }

    /** Projet d'un espace, avec un inventaire de {@code composants} composants. */
    public UUID projet(UUID espace, String nom, int composants) {
        UUID projet = UUID.randomUUID();
        baseDeTest.exec("INSERT INTO project (id, workspace_id, name) VALUES (?, ?, ?)", projet, espace, nom);
        baseDeTest.exec("INSERT INTO inventory (project_id, origin, source_date, spec_version, source_ref, import_id,"
                + " imported_at) VALUES (?, 'SBOM', now(), '1.6', 'test', gen_random_uuid(), now())", projet);
        baseDeTest.exec("""
                INSERT INTO component (id, project_id, package_key, purl, version, import_id)
                SELECT gen_random_uuid(), ?, 'pkg:maven/org.jeu/lib-' || k, 'pkg:maven/org.jeu/lib-' || k || '@1.0', '1.0',
                       gen_random_uuid()
                FROM generate_series(1, ?) k
                """, projet, composants);
        return projet;
    }

    /**
     * Impacts d'une plage d'avis sur un composant du projet (rang du composant à partir de 1), à l'état donné et au
     * niveau EXACT ; l'impact de l'avis de rang {@code n} est mis à jour {@code n} secondes avant l'instant présent.
     */
    public void impacts(UUID projet, int composant, String prefixe, Rangs rangs, String etat) {
        impacts(projet, composant, prefixe, rangs, etat, "EXACT");
    }

    /** Comme {@link #impacts(UUID, int, String, Rangs, String)}, au niveau de confiance donné. */
    public void impacts(UUID projet, int composant, String prefixe, Rangs rangs, String etat, String niveau) {
        baseDeTest.exec("""
                INSERT INTO project_impact (id, signal_id, signal_version_id, project_id, workspace_id, component_id,
                                            level, method, inventory_origin, provenance, created_at, updated_at, state)
                SELECT gen_random_uuid(), s.id, s.current_version_id, p.id, p.workspace_id, c.id, ?, 'PURL_RANGE_V1',
                       'SBOM', '{}', now(), now() - n * interval '1 second', ?
                FROM generate_series(?, ?) n
                JOIN signal s ON s.external_id = ? || '-' || n
                JOIN project p ON p.id = ?
                JOIN component c ON c.project_id = p.id AND c.package_key = 'pkg:maven/org.jeu/lib-' || ?
                """, niveau, etat, rangs.premier(), rangs.dernier(), prefixe, projet, composant);
    }
}
