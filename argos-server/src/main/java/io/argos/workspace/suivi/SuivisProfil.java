package io.argos.workspace.suivi;

import java.sql.Array;
import java.sql.Connection;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.ContexteBase;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.commun.Jdbc;

/**
 * Objets suivis et jours de rappel d'un compte pour un profil de veille (tables {@code suivi_profil}
 * et {@code suivi_rappels}, migration V15).
 *
 * <p>Les lectures et écritures d'un compte s'exécutent sous le rôle {@code argos_app} avec ce compte
 * comme compte courant ({@link ContexteBase}) : la RLS n'expose que ses propres suivis. Chaque écriture
 * remplace l'ensemble précédent pour le profil : l'opération est idempotente. Les remplacements d'un
 * même compte et d'un même profil sont sérialisés par un verrou transactionnel
 * ({@code pg_advisory_xact_lock}) : deux requêtes simultanées s'appliquent l'une après l'autre, la
 * dernière l'emporte.
 *
 * <p>{@link #suiveurs} est une lecture technique, hors rôle applicatif, réservée aux traitements
 * planifiés (rappels) : elle sert seulement à savoir pour qui évaluer les rappels, comme
 * {@code alerting.Destinataires}.
 */
@ApplicationScoped
public class SuivisProfil {

    /** Suivis d'un compte pour un profil : valeurs par type d'objet, jours de rappel s'il en a choisi. */
    public record Suivis(Map<String, List<String>> objets, Optional<List<Integer>> rappelsJours) {

        public Suivis {
            Map<String, List<String>> copie = new LinkedHashMap<>();
            objets.forEach((type, valeurs) -> copie.put(type, List.copyOf(valeurs)));
            objets = java.util.Collections.unmodifiableMap(copie);
        }

        /** Valeurs suivies pour un type d'objet ; vide si aucune. */
        public List<String> valeurs(String typeObjet) {
            return objets.getOrDefault(typeObjet, List.of());
        }
    }

    /** Compte dont le profil est actif et qui a enregistré des suivis pour ce profil. */
    public record Suiveur(UUID compteId, String email, Suivis suivis) {
    }

    @Inject
    ContexteBase base;

    @Inject
    DataSource dataSource;

    /** Suivis enregistrés du compte pour le profil. */
    public Suivis lire(UUID compte, String profil) {
        Objects.requireNonNull(compte);
        return base.executer(new Contexte(compte, null, null), connexion -> lire(connexion, compte, profil));
    }

    /**
     * Remplace les objets suivis du compte pour le profil : chaque type présent est remplacé, chaque
     * type absent est retiré. Les valeurs doivent avoir été confrontées au catalogue par l'appelant.
     */
    public Suivis remplacer(UUID compte, String profil, Map<String, List<String>> objets) {
        Objects.requireNonNull(compte);
        return base.executer(new Contexte(compte, null, null), connexion -> {
            verrouiller(connexion, compte, profil);
            Jdbc.modifier(connexion, "DELETE FROM suivi_profil WHERE compte_id = argos_compte_courant() AND profil = ?",
                    Jdbc.parametres(profil));
            List<Map.Entry<String, List<String>>> remplis = objets.entrySet().stream()
                    .filter(entree -> !entree.getValue().isEmpty()).toList();
            Jdbc.modifierParLot(connexion, """
                    INSERT INTO suivi_profil (compte_id, profil, type_objet, valeurs, modifie_le)
                    VALUES (argos_compte_courant(), ?, ?, ?, now())
                    """, remplis, entree -> Jdbc.parametres(profil, entree.getKey(), new Jdbc.Tableau("varchar", entree.getValue())));
            return lire(connexion, compte, profil);
        });
    }

    /** Remplace les jours de rappel du compte pour le profil (valeurs validées par l'appelant). */
    public Suivis remplacerRappels(UUID compte, String profil, List<Integer> jours) {
        Objects.requireNonNull(compte);
        return base.executer(new Contexte(compte, null, null), connexion -> {
            Jdbc.modifier(connexion, """
                    INSERT INTO suivi_rappels (compte_id, profil, jours, modifie_le)
                    VALUES (argos_compte_courant(), ?, ?, now())
                    ON CONFLICT (compte_id, profil) DO UPDATE SET jours = excluded.jours, modifie_le = now()
                    """, Jdbc.parametres(profil, new Jdbc.Tableau("integer", jours)));
            return lire(connexion, compte, profil);
        });
    }

    /**
     * Comptes dont le profil figure parmi les profils actifs enregistrés et qui ont des suivis pour
     * ce profil, avec leur e-mail. Lecture technique pour les traitements planifiés.
     */
    public List<Suiveur> suiveurs(String profil) {
        String sql = """
                SELECT c.id, c.email FROM compte c
                JOIN workspace_preference_utilisateur p ON p.compte_id = c.id
                WHERE ? = ANY (p.profils_actifs)
                  AND EXISTS (SELECT 1 FROM suivi_profil s WHERE s.compte_id = c.id AND s.profil = ?)
                ORDER BY c.id
                """;
        return Jdbc.surConnexion(dataSource, "lecture des suiveurs du profil " + profil + " impossible", connexion -> {
            List<CompteSuiveur> comptes = Jdbc.lister(connexion, sql, Jdbc.parametres(profil, profil),
                    lignes -> new CompteSuiveur(lignes.getObject(1, UUID.class), lignes.getString(2)));
            return comptes.stream()
                    .map(suiveur -> new Suiveur(suiveur.compteId(), suiveur.email(), lire(connexion, suiveur.compteId(), profil)))
                    .toList();
        });
    }

    /** Compte à évaluer et son e-mail, avant la lecture de ses suivis. */
    private record CompteSuiveur(UUID compteId, String email) {
    }

    /** Verrou transactionnel sur le couple compte et profil, libéré à la fin de la transaction. */
    private static void verrouiller(Connection connexion, UUID compte, String profil) {
        Jdbc.unique(connexion, "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))",
                Jdbc.parametres("suivi_profil:" + compte + ":" + profil), resultat -> null);
    }

    private static Suivis lire(Connection connexion, UUID compte, String profil) {
        Map<String, List<String>> objets = new LinkedHashMap<>();
        Jdbc.lister(connexion, "SELECT type_objet, valeurs FROM suivi_profil WHERE compte_id = ? AND profil = ? ORDER BY type_objet",
                Jdbc.parametres(compte, profil), lignes -> {
                    Array valeurs = lignes.getArray(2);
                    return Map.entry(lignes.getString(1), Arrays.asList((String[]) valeurs.getArray()));
                }).forEach(entree -> objets.put(entree.getKey(), entree.getValue()));
        Optional<List<Integer>> rappels = Jdbc.unique(connexion, "SELECT jours FROM suivi_rappels WHERE compte_id = ? AND profil = ?",
                Jdbc.parametres(compte, profil), lignes -> Arrays.asList((Integer[]) lignes.getArray(1).getArray()));
        return new Suivis(objets, rappels);
    }
}
