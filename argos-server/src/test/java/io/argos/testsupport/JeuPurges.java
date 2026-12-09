package io.argos.testsupport;

import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Tables de journal, d'échec et d'historique remplies et analysées, dont une ligne sur cinq cents est antérieure au
 * 2026-01-01, pour juger le plan des purges de conservation : au moins {@value #LIGNES} lignes par table purgée,
 * davantage dans les tables que les gardes consultent pour que le planificateur y préfère l'index, écrites par
 * instructions ensemblistes sous l'utilisateur de connexion, puis statistiques recalculées par le propriétaire.
 *
 * <p>Les insertions tirent leurs rangs et leurs dates de la table {@code jeu_purges.rang}, créée par le propriétaire
 * hors du schéma {@code public} et supprimée à la fin du remplissage.
 */
@ApplicationScoped
public class JeuPurges {

    private static final int LIGNES = 20_000;
    private static final int SIGNAUX = 4_000;
    /** Lignes des tables que les gardes des synchronisations consultent. */
    private static final int CONSULTEES = 120_000;
    private static final int COMPOSANTS = 5;
    /** Une ligne sur ce nombre est échue : la « faible part » des tables d'une instance en service. */
    private static final int PERIODE_ECHUE = 500;

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuImpacts jeuImpacts;

    /** Remplit les tables purgées pour l'espace et les comptes donnés, puis les analyse. */
    public void remplir(UUID espace, List<UUID> comptes) {
        rangs();
        journaux();
        collecte(espace);
        veille(espace);
        impactsEtVersions(espace);
        alertes(comptes);
        entites();
        baseDeTest.exec("DROP SCHEMA jeu_purges CASCADE");
        baseDeTest.exec("VACUUM");
        baseDeTest.exec("ANALYZE");
    }

    /**
     * Rangs et leurs dates, une ligne sur {@value #PERIODE_ECHUE} échue, les autres récentes : {@code instant} avance
     * d'une seconde par rang ; {@code jour} n'a que deux valeurs, pour les tables dont la date se répète.
     */
    private void rangs() {
        baseDeTest.exec("DROP SCHEMA IF EXISTS jeu_purges CASCADE");
        baseDeTest.exec("CREATE SCHEMA jeu_purges");
        baseDeTest.exec("CREATE TABLE jeu_purges.rang"
                + " (n integer PRIMARY KEY, instant timestamptz NOT NULL, jour timestamptz NOT NULL)");
        baseDeTest.exec("""
                INSERT INTO jeu_purges.rang
                SELECT n, jour + n * interval '1 second', jour
                FROM (SELECT n, CASE WHEN n % ? = 0 THEN timestamptz '2025-06-01' ELSE timestamptz '2026-06-01' END AS jour
                      FROM generate_series(1, ?) n) rangs
                """, PERIODE_ECHUE, CONSULTEES);
    }

    private void journaux() {
        baseDeTest.exec("""
                INSERT INTO refus_acces (sujet_oidc, ressource, motif, horodatage)
                SELECT 's', 'GET /x', 'M', instant FROM jeu_purges.rang WHERE n <= ?
                """, LIGNES);
        baseDeTest.exec("""
                INSERT INTO mcp_appel (outil, parametres, duree_ms, issue, horodatage)
                SELECT 'outil', '{}'::jsonb, 1, 'SUCCES', instant FROM jeu_purges.rang WHERE n <= ?
                """, LIGNES);
        baseDeTest.exec("""
                INSERT INTO ia_appel (horodatage, tache, version_prompt, fournisseur, modele, issue, empreinte_entrees)
                SELECT instant, 'tache', 1, 'ollama', 'modele', 'PRODUIT', 'e' FROM jeu_purges.rang WHERE n <= ?
                """, LIGNES);
        baseDeTest.exec("""
                INSERT INTO ia_quota_jour (jour, portee, appels)
                SELECT instant::date, 'portee-' || n, 1 FROM jeu_purges.rang WHERE n <= ?
                """, LIGNES);
        baseDeTest.exec("""
                INSERT INTO ia_resume (nature, element_id, version_prompt, resume, modele, cree_le)
                SELECT 'ACTUALITE', md5('resume-' || n)::uuid, 1, 'Résumé.', 'modele', instant
                FROM jeu_purges.rang WHERE n <= ?
                """, LIGNES);
        baseDeTest.exec("""
                INSERT INTO ops_event (id, kind, source_id, detail, occurred_at)
                SELECT gen_random_uuid(), 'K', 'OSV', 'd', instant FROM jeu_purges.rang WHERE n <= ?
                """, LIGNES);
        baseDeTest.exec("""
                INSERT INTO cache_musicbrainz (id, mbid, ressource, reponse, lu_le)
                SELECT gen_random_uuid(), md5('mbid-' || n)::uuid::text, 'identite-artist', '{}', instant
                FROM jeu_purges.rang WHERE n <= ?
                """, LIGNES);
        baseDeTest.exec("""
                INSERT INTO emploi_publication (id, code_rome, territoire, indicateur, periode_debut, periode_fin,
                                                valeur_nombre, collecte_le)
                SELECT gen_random_uuid(), 'M' || lpad((n % 10000)::text, 4, '0'), 'FR', 'DEMANDEURS_INSCRITS',
                       date '2026-01-01' + n / 10000, date '2026-01-01' + n / 10000, n, instant
                FROM jeu_purges.rang WHERE n <= ?
                """, LIGNES);
    }

    private void collecte(UUID espace) {
        baseDeTest.exec("""
                INSERT INTO sync_run (id, source_id, state, attempts, started_at, heartbeat_at, finished_at)
                SELECT md5('run-' || n)::uuid, 'OSV', 'SUCCEEDED', 1, instant, instant, instant
                FROM jeu_purges.rang WHERE n <= ?
                """, LIGNES);
        baseDeTest.exec("""
                INSERT INTO sync_attempt (id, run_id, attempt_no, occurred_at, error_kind)
                SELECT gen_random_uuid(), md5('run-' || (1 + n % ?))::uuid, n, instant, 'TRANSIENT' FROM jeu_purges.rang
                """, LIGNES);
        baseDeTest.exec("""
                INSERT INTO ingestion_failure (id, source_id, reason, raw_content, received_at, run_id)
                SELECT gen_random_uuid(), 'OSV', 'motif', '{}', instant, md5('run-' || (1 + n % ?))::uuid
                FROM jeu_purges.rang
                """, LIGNES);
        UUID projet = jeuImpacts.projet(espace, "Échecs d'import", 1);
        baseDeTest.exec("""
                INSERT INTO inventory_import_failure (id, project_id, reason, received_at)
                SELECT gen_random_uuid(), ?, 'motif', instant FROM jeu_purges.rang WHERE n <= ?
                """, projet, LIGNES);
    }

    /** Cinquante médias suivis, leurs articles collectés, tous rattachés à leur média. */
    private void entites() {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le, suivie_le)
                SELECT 'media:m-' || n, 'media', 'MEDIA', 'Média ' || n, timestamptz '2026-06-01', timestamptz '2026-06-01'
                FROM generate_series(1, 50) n
                """);
        baseDeTest.exec("""
                INSERT INTO media_article (id, media, cle, titre, collecte_le)
                SELECT gen_random_uuid(), 'm-' || (n % 50 + 1), 'c-' || n, 'titre', instant
                FROM jeu_purges.rang WHERE n <= ?
                """, LIGNES);
        baseDeTest.exec("""
                INSERT INTO entite_article (element_id, entite, indices, rattache_le)
                SELECT id, 'media:' || media, '{a,b}', collecte_le FROM media_article
                """);
    }

    private void veille(UUID espace) {
        baseDeTest.exec("""
                INSERT INTO actualite (id, espace_id, empreinte, type, titre, publie_le, recu_le)
                SELECT gen_random_uuid(), ?, 'e-' || n, 'ARTICLE', 'titre', instant, instant
                FROM jeu_purges.rang WHERE n <= ?
                """, espace, LIGNES);
        UUID source = UUID.randomUUID();
        baseDeTest.exec("INSERT INTO source_profil (id, profil, type, adresse, libelle, rubrique)"
                + " VALUES (?, 'artiste', 'FLUX', 'https://exemple.org/plans', 'Flux', 'appels')", source);
        baseDeTest.exec("""
                INSERT INTO opportunite (id, source_id, empreinte, rubrique, titre, date_limite, recu_le, modifie_le)
                SELECT gen_random_uuid(), ?, 'o-' || n, 'appels', 'titre',
                       CASE WHEN n % 2 = 0 THEN instant::date END, instant, instant
                FROM jeu_purges.rang WHERE n <= ?
                """, source, LIGNES);
    }

    /** Cinq versions par avis, cinq impacts par avis, dont une faible part résolue et échue, avec leur transition. */
    private void impactsEtVersions(UUID espace) {
        jeuImpacts.avis("PLAN", new JeuImpacts.Rangs(1, SIGNAUX));
        baseDeTest.exec("""
                INSERT INTO signal_version (id, signal_id, version_no, content_hash, source_modified_at, collected_at,
                                            raw_content)
                SELECT gen_random_uuid(), md5('PLAN-s-' || n)::uuid, numero, md5(n || '-' || numero) || md5('v'), now(),
                       jour, '{}'
                FROM jeu_purges.rang, generate_series(2, 5) numero WHERE n <= ?
                """, SIGNAUX);
        UUID projet = jeuImpacts.projet(espace, "Impacts des plans", COMPOSANTS);
        for (int composant = 1; composant <= COMPOSANTS; composant++) {
            jeuImpacts.impacts(projet, composant, "PLAN", new JeuImpacts.Rangs(1, SIGNAUX), "OUVERT");
        }
        baseDeTest.exec("""
                UPDATE project_impact SET state = 'RESOLU', updated_at = timestamptz '2025-06-01'
                WHERE id IN (SELECT id FROM project_impact ORDER BY id LIMIT ?)
                """, SIGNAUX * COMPOSANTS / PERIODE_ECHUE);
        baseDeTest.exec("""
                INSERT INTO project_impact_transition (id, impact_id, workspace_id, from_state, to_state, actor_system,
                                                       occurred_at)
                SELECT gen_random_uuid(), id, workspace_id, 'OUVERT',
                       CASE WHEN state = 'RESOLU' THEN 'RESOLU' ELSE 'CONFIRME' END, true, updated_at
                FROM project_impact
                """);
    }

    /** Alertes immédiates, résumés et éléments de résumé, dont une faible part d'alertes échues et purgeables. */
    private void alertes(List<UUID> comptes) {
        UUID compte = comptes.get(0);
        baseDeTest.exec("""
                INSERT INTO alerte (id, nature, compte_id, canal, signal_id, titre, contenu, etat_resume_ia, etat, cree_le)
                SELECT gen_random_uuid(), 'IMMEDIATE', ?, canal, md5('PLAN-s-' || n)::uuid, 't', '{}', 'SANS_OBJET',
                       CASE WHEN n % ? = 0 THEN 'ANNULEE' ELSE 'ENVOYEE' END, jour
                FROM jeu_purges.rang, (VALUES ('EMAIL'), ('DESKTOP')) canaux(canal) WHERE n <= ?
                """, compte, PERIODE_ECHUE, SIGNAUX);
        baseDeTest.exec("""
                INSERT INTO alerte (id, nature, compte_id, canal, fin_periode, titre, contenu, etat_resume_ia, etat, cree_le)
                SELECT md5('resume-' || n)::uuid, 'DAILY', ?, 'EMAIL', instant, 't', '{}', 'SANS_OBJET', 'ENVOYEE', instant
                FROM jeu_purges.rang WHERE n <= ?
                """, compte, LIGNES);
        for (UUID destinataire : comptes) {
            baseDeTest.exec("""
                    INSERT INTO resume_element (compte_id, signal_id, frequence, canal, titre, source, identifiant_externe,
                                                enregistre_le, alerte_id)
                    SELECT ?, md5('PLAN-s-' || n)::uuid, frequence, canal, 't', 'OSV', 'x', now(),
                           md5('resume-' || (1 + (row_number() OVER ()) % ?))::uuid
                    FROM generate_series(1, ?) n, (VALUES ('DAILY'), ('WEEKLY')) frequences(frequence),
                         (VALUES ('EMAIL'), ('DESKTOP')) canaux(canal)
                    """, destinataire, LIGNES, SIGNAUX);
        }
    }
}
