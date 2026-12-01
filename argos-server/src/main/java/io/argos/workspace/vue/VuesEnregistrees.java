package io.argos.workspace.vue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.argos.commun.AccesRefuse;
import io.argos.commun.ContexteBase;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.commun.Conversions;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.ErreurBase;
import io.argos.commun.Introuvable;
import io.argos.commun.Jdbc;
import io.argos.commun.MotifRefus;
import io.argos.commun.RegleViolee;

/**
 * Vues enregistrées (RCH-04) : une recherche nommée d'un compte, visible de lui seul. Les critères
 * sont un document JSON validé par la couche d'exposition ; ce module ne les interprète pas et une vue
 * n'accorde aucun droit : elle est rejouée sous les droits courants de son auteur.
 *
 * <p>Chaque opération s'exécute sous la RLS ({@link ContexteBase}) : la politique de
 * {@code workspace_vue} (migration V11) n'expose que les vues du compte courant. La vue d'un autre
 * compte est refusée et le refus journalisé ; une vue inexistante est seulement « introuvable ». Dans
 * les deux cas, la réponse est identique (404, « Ressource introuvable. ») et ne révèle pas
 * l'existence de la vue.
 */
@ApplicationScoped
public class VuesEnregistrees {

    /** Vue enregistrée ; {@code criteres} est le document JSON des mots et des filtres. */
    public record Vue(UUID id, String nom, String criteres, Instant creeLe) {
    }

    static final int NOM_MAX = 120;
    static final int CRITERES_MAX = 20_000;

    @Inject
    ContexteBase base;

    @Inject
    Jdbc jdbc;

    @ConfigProperty(name = "argos.recherche.vues-max", defaultValue = "100")
    int vuesMax;

    /** Vues du compte, par nom. */
    public List<Vue> lister(UUID compteId) {
        return base.executer(new Contexte(compteId, null, null), connexion -> Jdbc.lister(connexion,
                "SELECT id, nom, criteres::text, cree_le FROM workspace_vue WHERE compte_id = ? ORDER BY nom, id",
                Jdbc.parametres(compteId), VuesEnregistrees::vue));
    }

    /** Enregistre une vue ; nom unique par compte, nombre de vues borné ({@code argos.recherche.vues-max}). */
    public Vue creer(UUID compteId, String nom, String criteresJson) {
        String nomPropre = nom == null ? "" : nom.strip();
        if (nomPropre.isEmpty() || nomPropre.length() > NOM_MAX) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "Le nom de la vue compte de 1 à " + NOM_MAX + " caractères.", "nom");
        }
        if (criteresJson == null || criteresJson.length() > CRITERES_MAX) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "Critères de la vue absents ou trop longs.", "criteres");
        }
        UUID id = UUID.randomUUID();
        return base.executer(new Contexte(compteId, null, null), connexion -> {
            // Créations concurrentes du même compte sérialisées : le plafond ne peut pas être dépassé.
            Jdbc.unique(connexion, "SELECT pg_advisory_xact_lock(hashtext(?))", Jdbc.parametres("workspace_vue:" + compteId),
                    resultat -> null);
            controlerNomEtPlafond(connexion, nomPropre);
            try {
                return Jdbc.unique(connexion, """
                        INSERT INTO workspace_vue (id, compte_id, nom, criteres) VALUES (?, ?, ?, ?::jsonb)
                        RETURNING id, nom, criteres::text, cree_le
                        """, Jdbc.parametres(id, compteId, nomPropre, criteresJson), VuesEnregistrees::vue).orElseThrow();
            } catch (ErreurBase erreur) {
                if (erreur.violationUnicite()) {
                    // Création concurrente du même nom : l'unicité est garantie par la base.
                    throw vueExistante();
                }
                throw erreur;
            }
        });
    }

    private void controlerNomEtPlafond(Connection connexion, String nomPropre) {
        Decompte decompte = Jdbc.unique(connexion, "SELECT count(*), count(*) FILTER (WHERE nom = ?) FROM workspace_vue",
                Jdbc.parametres(nomPropre), resultat -> new Decompte(resultat.getLong(1), resultat.getLong(2))).orElseThrow();
        if (decompte.homonymes() > 0) {
            throw vueExistante();
        }
        if (decompte.vues() >= vuesMax) {
            throw new RegleViolee("LIMITE_VUES", "Nombre maximal de vues enregistrées atteint (" + vuesMax + ").");
        }
    }

    /** Nombre de vues du compte et nombre de celles qui portent le nom demandé. */
    private record Decompte(long vues, long homonymes) {
    }

    private static RegleViolee vueExistante() {
        return new RegleViolee("VUE_EXISTANTE", "Vous avez déjà une vue nommée ainsi.");
    }

    /** Vue du compte ; refus journalisé si elle appartient à un autre compte, « introuvable » si elle n'existe pas. */
    public Vue trouver(UUID compteId, UUID id) {
        Optional<Vue> vue = base.executer(new Contexte(compteId, null, null), connexion -> Jdbc.unique(connexion,
                "SELECT id, nom, criteres::text, cree_le FROM workspace_vue WHERE id = ?", Jdbc.parametres(id),
                VuesEnregistrees::vue));
        return vue.orElseThrow(() -> refus(id));
    }

    /** Supprime une vue du compte ; mêmes refus que {@link #trouver}. */
    public void supprimer(UUID compteId, UUID id) {
        int supprimees = base.executer(new Contexte(compteId, null, null),
                connexion -> Jdbc.modifier(connexion, "DELETE FROM workspace_vue WHERE id = ?", Jdbc.parametres(id)));
        if (supprimees == 0) {
            throw refus(id);
        }
    }

    /**
     * Refus d'une vue invisible sous la RLS : l'existence est lue hors rôle applicatif pour décider s'il
     * faut journaliser ; rien de la vue n'est restitué.
     */
    private RuntimeException refus(UUID id) {
        boolean existe = jdbc.unique("SELECT 1 FROM workspace_vue WHERE id = ?", Jdbc.parametres(id), resultat -> resultat.getInt(1))
                .isPresent();
        return existe ? new AccesRefuse(MotifRefus.NON_MEMBRE) : new Introuvable("Ressource introuvable.");
    }

    private static Vue vue(ResultSet resultat) throws SQLException {
        return new Vue(resultat.getObject(1, UUID.class), resultat.getString(2), resultat.getString(3),
                Conversions.instant(resultat, 4));
    }
}
