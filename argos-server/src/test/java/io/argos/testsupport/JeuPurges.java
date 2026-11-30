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

    /** Date d'une ligne selon son rang {@code n} : une sur {@value #PERIODE_ECHUE} échue, les autres récentes. */
    private static final String DATE_DU_RANG =
            "CASE WHEN n % " + PERIODE_ECHUE + " = 0 THEN timestamptz '2025-06-01' ELSE timestamptz '2026-06-01' END + n * interval '1 second'";

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuImpacts jeuImpacts;

    /** Remplit les tables purgées pour l'espace et le compte donnés, puis les analyse. */
    public void remplir(UUID espace, List<UUID> comptes) {
        journaux();
        collecte(espace);
        veille(espace);
        impactsEtVersions(espace);
        alertes(comptes);
        baseDeTest.exec("ANALYZE");
    }

    private void parRang(String insertion) {
        baseDeTest.exec(insertion.replace("{date}", DATE_DU_RANG) + " FROM generate_series(1, " + LIGNES + ") n");
    }

    /** Remplit une table que les gardes d'une règle consultent. */
    private void consultee(String insertion) {
        baseDeTest.exec(insertion + " FROM generate_series(1, " + CONSULTEES + ") n");
    }

    private void journaux() {
        parRang("INSERT INTO refus_acces (sujet_oidc, ressource, motif, horodatage) SELECT 's', 'GET /x', 'M', {date}");
        parRang("INSERT INTO mcp_appel (outil, parametres, duree_ms, issue, horodatage)"
                + " SELECT 'outil', '{}'::jsonb, 1, 'SUCCES', {date}");
        parRang("INSERT INTO ia_appel (horodatage, tache, version_prompt, fournisseur, modele, issue, empreinte_entrees)"
                + " SELECT {date}, 'tache', 1, 'ollama', 'modele', 'PRODUIT', 'e'");
        parRang("INSERT INTO ia_quota_jour (jour, portee, appels) SELECT ({date})::date, 'portee-' || n, 1");
        parRang("INSERT INTO ops_event (id, kind, source_id, detail, occurred_at)"
                + " SELECT gen_random_uuid(), 'K', 'OSV', 'd', {date}");
    }

    private void collecte(UUID espace) {
        parRang("INSERT INTO sync_run (id, source_id, state, attempts, started_at, heartbeat_at, finished_at)"
                + " SELECT md5('run-' || n)::uuid, 'OSV', 'SUCCEEDED', 1, {date}, {date}, {date}");
        consultee("INSERT INTO sync_attempt (id, run_id, attempt_no, occurred_at, error_kind)"
                + " SELECT gen_random_uuid(), md5('run-' || (1 + n % " + LIGNES + "))::uuid, n, " + DATE_DU_RANG
                + ", 'TRANSIENT'");
        consultee("INSERT INTO ingestion_failure (id, source_id, reason, raw_content, received_at, run_id)"
                + " SELECT gen_random_uuid(), 'OSV', 'motif', '{}', " + DATE_DU_RANG + ", md5('run-' || (1 + n % " + LIGNES
                + "))::uuid");
        UUID projet = jeuImpacts.projet(espace, "Échecs d'import", 1);
        parRang("INSERT INTO inventory_import_failure (id, project_id, reason, received_at)"
                + " SELECT gen_random_uuid(), '" + projet + "', 'motif', {date}");
    }

    private void veille(UUID espace) {
        parRang("INSERT INTO actualite (id, espace_id, empreinte, type, titre, publie_le, recu_le)"
                + " SELECT gen_random_uuid(), '" + espace + "', 'e-' || n, 'ARTICLE', 'titre', {date}, {date}");
        UUID source = UUID.randomUUID();
        baseDeTest.exec("INSERT INTO source_profil (id, profil, type, adresse, libelle, rubrique)"
                + " VALUES (?, 'artiste', 'FLUX', 'https://exemple.org/plans', 'Flux', 'appels')", source);
        parRang("INSERT INTO opportunite (id, source_id, empreinte, rubrique, titre, date_limite, recu_le, modifie_le)"
                + " SELECT gen_random_uuid(), '" + source + "', 'o-' || n, 'appels', 'titre',"
                + " CASE WHEN n % 2 = 0 THEN ({date})::date END, {date}, {date}");
    }

    /** Cinq versions par avis, cinq impacts par avis, dont une faible part résolue et échue, avec leur transition. */
    private void impactsEtVersions(UUID espace) {
        jeuImpacts.avis("PLAN", new JeuImpacts.Rangs(1, SIGNAUX));
        baseDeTest.exec("""
                INSERT INTO signal_version (id, signal_id, version_no, content_hash, source_modified_at, collected_at,
                                            raw_content)
                SELECT gen_random_uuid(), md5('PLAN-s-' || n)::uuid, version, md5(n || '-' || version) || md5('v'), now(),
                       CASE WHEN n %% %2$d = 0 THEN timestamptz '2025-06-01' ELSE timestamptz '2026-06-01' END, '{}'
                FROM generate_series(1, %1$d) n, generate_series(2, 5) version
                """.formatted(SIGNAUX, PERIODE_ECHUE));
        UUID projet = jeuImpacts.projet(espace, "Impacts des plans", COMPOSANTS);
        for (int composant = 1; composant <= COMPOSANTS; composant++) {
            jeuImpacts.impacts(projet, composant, "PLAN", new JeuImpacts.Rangs(1, SIGNAUX), "OUVERT");
        }
        baseDeTest.exec("""
                UPDATE project_impact SET state = 'RESOLU', updated_at = timestamptz '2025-06-01'
                WHERE id IN (SELECT id FROM project_impact ORDER BY id LIMIT %d)
                """.formatted(SIGNAUX * COMPOSANTS / PERIODE_ECHUE));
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
                SELECT gen_random_uuid(), 'IMMEDIATE', '%1$s', canal, md5('PLAN-s-' || n)::uuid, 't', '{}', 'SANS_OBJET',
                       CASE WHEN n %% %3$d = 0 THEN 'ANNULEE' ELSE 'ENVOYEE' END,
                       CASE WHEN n %% %3$d = 0 THEN timestamptz '2025-06-01' ELSE timestamptz '2026-06-01' END
                FROM generate_series(1, %2$d) n, (VALUES ('EMAIL'), ('DESKTOP')) c(canal)
                """.formatted(compte, SIGNAUX, PERIODE_ECHUE));
        parRang("INSERT INTO alerte (id, nature, compte_id, canal, fin_periode, titre, contenu, etat_resume_ia, etat, cree_le)"
                + " SELECT md5('resume-' || n)::uuid, 'DAILY', '" + compte + "', 'EMAIL', {date}, 't', '{}', 'SANS_OBJET',"
                + " 'ENVOYEE', {date}");
        for (UUID destinataire : comptes) {
            baseDeTest.exec("""
                    INSERT INTO resume_element (compte_id, signal_id, frequence, canal, titre, source, identifiant_externe,
                                                enregistre_le, alerte_id)
                    SELECT '%s', md5('PLAN-s-' || n)::uuid, frequence, canal, 't', 'OSV', 'x', now(),
                           md5('resume-' || (1 + (row_number() OVER ()) %% %d))::uuid
                    FROM generate_series(1, %d) n, (VALUES ('DAILY'), ('WEEKLY')) f(frequence),
                         (VALUES ('EMAIL'), ('DESKTOP')) c(canal)
                    """.formatted(destinataire, LIGNES, SIGNAUX));
        }
    }
}
