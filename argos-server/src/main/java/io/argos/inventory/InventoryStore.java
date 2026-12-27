package io.argos.inventory;

import java.sql.Connection;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Écriture des inventaires : remplacement en bloc de l'inventaire d'un dépôt (D2, INV-01-S2) en conservant
 * l'identité des composants inchangés, union des dépôts d'un projet (INV-10, décision D6 du changement
 * automatiser-chaine-veille), composants ignorés faute de PURL signalés avec l'inventaire (INV-01, décision D6 du
 * 2026-11-18), journal des imports refusés ou en erreur (INV-05, INV-07-S2) et marqueur de recorrélation
 * (INV-09-S4, [PROPOSITION] P-10).
 *
 * <p>Chaque écriture prend le verrou consultatif transactionnel du projet
 * ({@code pg_advisory_xact_lock(hashtext('inventory:' || projet))}) : imports manuels et planifiés d'un même
 * projet s'exécutent l'un après l'autre, et l'inventaire de référence résulte toujours d'imports complets
 * (INV-08-S2). {@link InventoryReplaced} est publié dans la transaction et observé après sa validation.
 */
@ApplicationScoped
public class InventoryStore {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Longueur maximale de la référence d'une source. */
    private static final int REFERENCE_MAX = 500;

    /** Longueur maximale du motif d'un import refusé ou en erreur. */
    private static final int MOTIF_MAX = 1000;

    /**
     * Inventaire lu pour un emplacement du projet : un dépôt, ou l'emplacement sans dépôt ({@code repositoryId}
     * nul) d'un import manuel pour un projet sans dépôt principal ([PROPOSITION] P-B1). {@code empreinte} : empreinte
     * du document lu ({@link EmpreinteDocument}), enregistrée avec le dernier import du dépôt ; {@code depuisForge} :
     * lecture planifiée ou relancée depuis la forge, conservée sans écriture si le document est inchangé (INV-14).
     */
    public record Remplacement(UUID repositoryId, String origin, ParsedInventory parsed, String sourceRef, String empreinte,
            boolean depuisForge) {

        /** Remplacement sans empreinte, toujours écrit. */
        public Remplacement(UUID repositoryId, String origin, ParsedInventory parsed, String sourceRef) {
            this(repositoryId, origin, parsed, sourceRef, null, false);
        }
    }

    /** Sort d'un remplacement, décidé sous le verrou du projet. */
    enum Issue {
        /** Inventaire de l'emplacement remplacé. */
        ECRIT,
        /** Document lu sur la forge identique à celui du dernier import : rien n'est écrit (INV-14). */
        INCHANGE,
        /** Manifestes sur un inventaire issu d'une SBOM : le repli ne la remplace pas, rien n'est écrit (INV-04). */
        SBOM_EN_PLACE
    }

    @Inject
    Clock horloge;

    @Inject
    DataSource dataSource;

    @Inject
    Event<InventoryReplaced> replaced;

    /** Remplace l'inventaire d'un seul emplacement du projet (import manuel, INV-01, INV-08-S1). */
    @Transactional
    public Issue replace(UUID projectId, Remplacement remplacement) {
        return remplacer(projectId, List.of(remplacement)).get(0);
    }

    /**
     * Remplace, dans une seule transaction et sous le verrou du projet, les occurrences des emplacements donnés,
     * puis recalcule l'union : un composant sans occurrence est retiré (INV-B1), le caractère transitif d'un
     * composant présent dans plusieurs dépôts vaut « direct » dès qu'un dépôt l'utilise directement. Pose le
     * marqueur de recorrélation et publie {@link InventoryReplaced}. Les emplacements absents de la liste gardent
     * leur dernier import réussi (INV-10-S2).
     *
     * <p>Un dépôt lu depuis sa forge dont le document a la même empreinte que son dernier import est conservé sans
     * écriture (INV-14). Des manifestes ne remplacent pas un inventaire issu d'une SBOM (INV-04) : l'origine en place est
     * lue sous le verrou, après toute SBOM importée entre la lecture des manifestes et leur écriture. Si aucun
     * emplacement n'est écrit, ni l'union ni la recorrélation n'ont lieu (INV-09-S3).
     *
     * @return issue de chaque remplacement, dans l'ordre reçu
     */
    @Transactional
    public List<Issue> remplacer(UUID projectId, List<Remplacement> remplacements) {
        if (remplacements.isEmpty()) {
            return List.of();
        }
        List<Issue> issues = Jdbc.surConnexion(dataSource, "enregistrement de l'inventaire impossible", connexion -> {
            verrouiller(connexion, projectId);
            List<Issue> obtenues = new ArrayList<>();
            for (Remplacement remplacement : remplacements) {
                obtenues.add(remplacerSousVerrou(connexion, projectId, remplacement));
            }
            if (obtenues.contains(Issue.ECRIT)) {
                reconstituer(connexion, projectId);
            }
            return List.copyOf(obtenues);
        });
        int dernierEcrit = issues.lastIndexOf(Issue.ECRIT);
        if (dernierEcrit >= 0) {
            replaced.fire(new InventoryReplaced(projectId, remplacements.get(dernierEcrit).origin()));
        }
        return issues;
    }

    private Issue remplacerSousVerrou(Connection connexion, UUID projectId, Remplacement remplacement) {
        if (inchange(connexion, remplacement)) {
            return Issue.INCHANGE;
        }
        if ("MANIFEST".equals(remplacement.origin()) && InventoryQueries
                .originEmplacement(connexion, projectId, remplacement.repositoryId()).filter("SBOM"::equals).isPresent()) {
            return Issue.SBOM_EN_PLACE;
        }
        UUID importId = UUID.randomUUID();
        ecrireEntete(connexion, projectId, remplacement, importId);
        ecrireOccurrences(connexion, projectId, remplacement, importId);
        return Issue.ECRIT;
    }

    /** Vrai si le dépôt est lu depuis sa forge et que son document a l'empreinte de son dernier import. */
    private static boolean inchange(Connection connexion, Remplacement remplacement) {
        if (!remplacement.depuisForge() || remplacement.empreinte() == null || remplacement.repositoryId() == null) {
            return false;
        }
        return Jdbc.unique(connexion, "SELECT 1 FROM repository_inventory WHERE repository_id = ? AND empreinte = ?",
                Jdbc.parametres(remplacement.repositoryId(), remplacement.empreinte()), resultat -> resultat.getInt(1)).isPresent();
    }

    /**
     * Détache un dépôt de son projet puis reconstitue l'inventaire du projet (INV-10-S3) : les composants qui ne
     * figuraient que dans ce dépôt sont retirés et la recorrélation suit.
     *
     * @return vrai si le dépôt appartenait au projet
     */
    @Transactional
    public boolean detacherDepot(UUID projectId, UUID repositoryId) {
        boolean retire = Jdbc.surConnexion(dataSource, "retrait du dépôt impossible", connexion -> {
            verrouiller(connexion, projectId);
            // Les occurrences et le dernier import du dépôt disparaissent avec lui (ON DELETE CASCADE, V19).
            boolean detache = Jdbc.modifier(connexion, "DELETE FROM project_repository WHERE id = ? AND project_id = ?",
                    Jdbc.parametres(repositoryId, projectId)) == 1;
            if (detache && exists(connexion, "SELECT 1 FROM inventory WHERE project_id = ?", projectId)) {
                reconstituer(connexion, projectId);
            }
            return detache;
        });
        if (retire) {
            replaced.fire(new InventoryReplaced(projectId, null));
        }
        return retire;
    }

    /**
     * Relance la recorrélation d'un projet dont le marqueur est resté posé (INV-09-S4) : publie de nouveau
     * {@link InventoryReplaced}, observé après la validation de cette transaction.
     */
    @Transactional
    public void relancerRecorrelation(UUID projectId) {
        replaced.fire(new InventoryReplaced(projectId, null));
    }

    /**
     * Efface le marqueur de recorrélation si l'inventaire n'a pas changé depuis le début de la recorrélation
     * ({@code importId} lu à son début) : un import survenu entre-temps garde son marqueur et sa recorrélation.
     */
    @Transactional
    public void recorrelationTerminee(UUID projectId, UUID importId) {
        Jdbc.surConnexion(dataSource, "effacement du marqueur de recorrélation impossible", connexion -> Jdbc.modifier(connexion,
                "UPDATE inventory SET recorrelation_pending = false WHERE project_id = ? AND import_id = ?",
                Jdbc.parametres(projectId, importId)));
    }

    /** Enregistre un import refusé ou en erreur, rattaché au dépôt concerné s'il est connu (INV-05, INV-07-S2). */
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void recordFailure(UUID projectId, UUID repositoryId, String reason, String sourceRef) {
        Jdbc.surConnexion(dataSource, "enregistrement de l'échec d'import impossible", connexion -> Jdbc.modifier(connexion, """
                INSERT INTO inventory_import_failure(id, project_id, repository_id, reason, source_ref, received_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, Jdbc.parametres(UUID.randomUUID(), projectId, repositoryId, Conversions.couper(reason, MOTIF_MAX),
                Conversions.couper(sourceRef, REFERENCE_MAX), Conversions.utc(horloge.instant()))));
    }

    private static void verrouiller(Connection connexion, UUID projectId) {
        Jdbc.unique(connexion, "SELECT pg_advisory_xact_lock(hashtext(?))", Jdbc.parametres("inventory:" + projectId),
                resultat -> null);
    }

    /**
     * Ligne de synthèse {@code inventory} (créée si besoin : les composants la référencent) et dernier import du
     * dépôt ({@code repository_inventory}).
     */
    private void ecrireEntete(Connection connexion, UUID projectId, Remplacement remplacement, UUID importId) {
        List<Object> entete = entete(projectId, remplacement, importId);
        Jdbc.modifier(connexion, """
                INSERT INTO inventory(project_id, origin, source_date, spec_version, source_ref, import_id, imported_at,
                    ignored_count, ignored_components)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb)
                ON CONFLICT (project_id) DO UPDATE SET origin = excluded.origin, source_date = excluded.source_date,
                    spec_version = excluded.spec_version, source_ref = excluded.source_ref,
                    import_id = excluded.import_id, imported_at = excluded.imported_at,
                    ignored_count = excluded.ignored_count, ignored_components = excluded.ignored_components
                """, Jdbc.parametres(entete.toArray()));
        if (remplacement.repositoryId() == null) {
            return;
        }
        List<Object> dernierImport = new ArrayList<>(entete);
        dernierImport.addAll(Arrays.asList(remplacement.repositoryId(), remplacement.empreinte()));
        Jdbc.modifier(connexion, """
                INSERT INTO repository_inventory(project_id, origin, source_date, spec_version, source_ref, import_id,
                    imported_at, ignored_count, ignored_components, repository_id, empreinte)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?)
                ON CONFLICT (repository_id) DO UPDATE SET origin = excluded.origin, source_date = excluded.source_date,
                    spec_version = excluded.spec_version, source_ref = excluded.source_ref,
                    import_id = excluded.import_id, imported_at = excluded.imported_at,
                    ignored_count = excluded.ignored_count, ignored_components = excluded.ignored_components,
                    empreinte = excluded.empreinte
                """, Jdbc.parametres(dernierImport.toArray()));
    }

    /**
     * Valeurs communes à la ligne de synthèse et au dernier import d'un dépôt, dans l'ordre des paramètres. La date
     * d'import vient de l'horloge du serveur, comme celle d'un échec ({@link #recordFailure}) : la synthèse les compare.
     */
    private List<Object> entete(UUID projectId, Remplacement remplacement, UUID importId) {
        ParsedInventory parsed = remplacement.parsed();
        return Arrays.asList(projectId, remplacement.origin(), Conversions.utc(parsed.sourceDate()), parsed.specVersion(),
                Conversions.couper(remplacement.sourceRef(), REFERENCE_MAX), importId,
                Conversions.utc(horloge.instant()), parsed.ignoredCount(), ignoredJson(parsed));
    }

    /**
     * Remplace les occurrences de l'emplacement : composants créés ou retrouvés par leur identité (projet, paquet,
     * version), anciennes occurrences de l'emplacement supprimées. Un import dans un dépôt supprime aussi les
     * occurrences sans dépôt, antérieures au rattachement d'un dépôt ([PROPOSITION] P-B1).
     */
    private static void ecrireOccurrences(Connection connexion, UUID projectId, Remplacement remplacement, UUID importId) {
        if (remplacement.repositoryId() == null) {
            Jdbc.modifier(connexion, "DELETE FROM component_occurrence WHERE project_id = ? AND repository_id IS NULL",
                    Jdbc.parametres(projectId));
        } else {
            Jdbc.modifier(connexion,
                    "DELETE FROM component_occurrence WHERE project_id = ? AND (repository_id = ? OR repository_id IS NULL)",
                    Jdbc.parametres(projectId, remplacement.repositoryId()));
        }
        EcritureComposants.ecrire(connexion, projectId, remplacement.repositoryId(), remplacement.parsed().components(),
                importId);
    }

    /**
     * Recalcule l'union des dépôts (DC-6) : retire les composants sans occurrence, met à jour leur caractère
     * transitif, recopie dans la ligne de synthèse l'origine et les dates du dépôt principal (ou, sans dépôt
     * principal importé, du dernier dépôt importé) et la somme des composants ignorés, puis pose le marqueur de
     * recorrélation avec un nouvel identifiant d'import.
     */
    private static void reconstituer(Connection connexion, UUID projectId) {
        Jdbc.modifier(connexion, """
                DELETE FROM component c WHERE c.project_id = ?
                  AND NOT EXISTS (SELECT 1 FROM component_occurrence o WHERE o.component_id = c.id)
                """, Jdbc.parametres(projectId));
        Jdbc.modifier(connexion, """
                UPDATE component c SET transitive = agg.transitive
                FROM (SELECT component_id, CASE WHEN bool_or(transitive = false) THEN false
                                                WHEN bool_or(transitive) THEN true END AS transitive
                      FROM component_occurrence WHERE project_id = ? GROUP BY component_id) agg
                WHERE c.id = agg.component_id AND c.transitive IS DISTINCT FROM agg.transitive
                """, Jdbc.parametres(projectId));
        depotDeReference(connexion, projectId).ifPresent(reference -> recopierSynthese(connexion, projectId, reference));
        Jdbc.modifier(connexion, "UPDATE inventory SET import_id = ?, recorrelation_pending = true WHERE project_id = ?",
                Jdbc.parametres(UUID.randomUUID(), projectId));
    }

    /** Recopie dans la ligne de synthèse l'origine et les dates du dépôt de référence et la somme des composants ignorés. */
    private static void recopierSynthese(Connection connexion, UUID projectId, UUID reference) {
        Jdbc.modifier(connexion, """
                UPDATE inventory i SET origin = ri.origin, source_date = ri.source_date, spec_version = ri.spec_version,
                    source_ref = ri.source_ref, imported_at = ri.imported_at,
                    ignored_count = (SELECT coalesce(sum(t.ignored_count), 0) FROM repository_inventory t
                                     WHERE t.project_id = i.project_id),
                    ignored_components = (SELECT coalesce(jsonb_agg(e.valeur ORDER BY e.rang_depot, e.rang), '[]'::jsonb)
                        FROM (SELECT x.valeur, x.rang, CASE WHEN t.repository_id = ri.repository_id THEN 0 ELSE 1 END
                                     AS rang_depot
                              FROM repository_inventory t
                              CROSS JOIN LATERAL jsonb_array_elements(t.ignored_components) WITH ORDINALITY AS x(valeur, rang)
                              WHERE t.project_id = i.project_id
                              ORDER BY rang_depot, t.imported_at DESC, x.rang LIMIT 100) e)
                FROM repository_inventory ri WHERE i.project_id = ? AND ri.repository_id = ?
                """, Jdbc.parametres(projectId, reference));
    }

    /** Dépôt dont la synthèse reprend l'origine : le principal s'il a un import, sinon le dernier importé. */
    private static Optional<UUID> depotDeReference(Connection connexion, UUID projectId) {
        return Jdbc.unique(connexion, """
                SELECT ri.repository_id FROM repository_inventory ri JOIN project_repository r ON r.id = ri.repository_id
                WHERE ri.project_id = ? ORDER BY r.principal DESC, ri.imported_at DESC, ri.repository_id LIMIT 1
                """, Jdbc.parametres(projectId), resultat -> resultat.getObject(1, UUID.class));
    }

    private static boolean exists(Connection connexion, String sql, UUID projectId) {
        return Jdbc.unique(connexion, sql, Jdbc.parametres(projectId), resultat -> resultat.getInt(1)).isPresent();
    }

    /** Composants ignorés de l'import (au plus {@value ParsedInventory#MAX_SIGNALED}), en tableau JSON. */
    private static String ignoredJson(ParsedInventory parsed) {
        List<ParsedInventory.IgnoredComponent> ignored = parsed.ignoredComponents() == null ? List.of() : parsed.ignoredComponents();
        try {
            return MAPPER.writeValueAsString(ignored.subList(0, Math.min(ignored.size(), ParsedInventory.MAX_SIGNALED)));
        } catch (JsonProcessingException erreur) {
            throw new IllegalStateException("sérialisation des composants ignorés impossible", erreur);
        }
    }
}
