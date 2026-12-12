package io.argos.workspace.preference;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.commun.ContexteBase;
import io.argos.commun.Jdbc;

/**
 * Accès à la table {@code workspace_preference_utilisateur}, clé : identifiant du compte Argos.
 *
 * <p>Chaque écriture remplace la valeur précédente : l'opération est idempotente et la
 * dernière écriture l'emporte (conception, « Transactions, concurrence et idempotence »), sauf
 * {@link #activerProfil}, qui lit et écrit sous le verrou de la ligne.
 * Chaque transaction s'exécute sous le rôle {@code argos_app} avec le compte concerné comme compte
 * courant (protocole de la migration V2) : la RLS n'expose que ses propres préférences.
 */
@ApplicationScoped
public class PreferencesRepository {

    private static final String LIRE =
            "SELECT mise_en_page, profils_actifs, presentation_veille, contenu_veille, theme, profil_affiche"
                    + " FROM workspace_preference_utilisateur WHERE compte_id = ?";

    private final DataSource dataSource;
    private final Jdbc jdbc;

    @Inject
    public PreferencesRepository(DataSource dataSource, Jdbc jdbc) {
        this.dataSource = dataSource;
        this.jdbc = jdbc;
    }

    /** Préférences enregistrées ; {@link PreferencesUtilisateur#aucune} si rien n'est enregistré. */
    @Transactional
    public PreferencesUtilisateur lire(UUID compte) {
        return Jdbc.surConnexion(dataSource, "Lecture des préférences impossible", connexion -> {
            ContexteBase.appliquer(connexion, ContexteBase.Contexte.duCompte(compte));
            return Jdbc.unique(connexion, LIRE, Jdbc.parametres(compte), resultat -> preferences(compte, resultat))
                    .orElseGet(() -> PreferencesUtilisateur.aucune(compte));
        });
    }

    private static PreferencesUtilisateur preferences(UUID compte, ResultSet resultat) throws SQLException {
        Array profils = resultat.getArray("profils_actifs");
        List<String> actifs = profils == null ? List.of() : Arrays.asList((String[]) profils.getArray());
        return new PreferencesUtilisateur(compte, Optional.ofNullable(resultat.getString("mise_en_page")), actifs,
                Optional.ofNullable(resultat.getString("presentation_veille")),
                Optional.ofNullable(resultat.getString("contenu_veille")),
                Optional.ofNullable(resultat.getString("theme")),
                Optional.ofNullable(resultat.getString("profil_affiche")));
    }

    /** Remplace la mise en page enregistrée. */
    @Transactional
    public void enregistrerMiseEnPage(UUID compte, String miseEnPage) {
        String sql = """
                INSERT INTO workspace_preference_utilisateur (compte_id, mise_en_page, modifie_le)
                VALUES (?, ?, now())
                ON CONFLICT (compte_id)
                DO UPDATE SET mise_en_page = EXCLUDED.mise_en_page, modifie_le = now()
                """;
        ecrire(compte, "Enregistrement de la mise en page impossible", sql, Jdbc.parametres(compte, miseEnPage));
    }

    /** Remplace la présentation de « Ma veille » enregistrée. */
    @Transactional
    public void enregistrerPresentation(UUID compte, PresentationVeille presentation) {
        String sql = """
                INSERT INTO workspace_preference_utilisateur (compte_id, presentation_veille, modifie_le)
                VALUES (?, ?, now())
                ON CONFLICT (compte_id)
                DO UPDATE SET presentation_veille = EXCLUDED.presentation_veille, modifie_le = now()
                """;
        ecrire(compte, "Enregistrement de la présentation impossible", sql, Jdbc.parametres(compte, presentation.name()));
    }

    /** Remplace le contenu des éléments de veille enregistré. */
    @Transactional
    public void enregistrerContenu(UUID compte, ContenuVeille contenu) {
        String sql = """
                INSERT INTO workspace_preference_utilisateur (compte_id, contenu_veille, modifie_le)
                VALUES (?, ?, now())
                ON CONFLICT (compte_id)
                DO UPDATE SET contenu_veille = EXCLUDED.contenu_veille, modifie_le = now()
                """;
        ecrire(compte, "Enregistrement du contenu de la veille impossible", sql, Jdbc.parametres(compte, contenu.name()));
    }

    /** Remplace le thème d'affichage enregistré. */
    @Transactional
    public void enregistrerTheme(UUID compte, ThemeAffichage theme) {
        String sql = """
                INSERT INTO workspace_preference_utilisateur (compte_id, theme, modifie_le)
                VALUES (?, ?, now())
                ON CONFLICT (compte_id)
                DO UPDATE SET theme = EXCLUDED.theme, modifie_le = now()
                """;
        ecrire(compte, "Enregistrement du thème impossible", sql, Jdbc.parametres(compte, theme.name()));
    }

    /** Remplace le profil affiché enregistré. */
    @Transactional
    public void enregistrerProfilAffiche(UUID compte, String profil) {
        String sql = """
                INSERT INTO workspace_preference_utilisateur (compte_id, profil_affiche, modifie_le)
                VALUES (?, ?, now())
                ON CONFLICT (compte_id)
                DO UPDATE SET profil_affiche = EXCLUDED.profil_affiche, modifie_le = now()
                """;
        ecrire(compte, "Enregistrement du profil affiché impossible", sql, Jdbc.parametres(compte, profil));
    }

    /** Remplace l'ensemble des profils actifs ; l'ensemble ne peut pas être vide (contrainte en base). */
    @Transactional
    public void enregistrerProfils(UUID compte, Set<String> profilsActifs) {
        enregistrerProfils(compte, profilsActifs, true);
    }

    /**
     * Ajoute un profil aux profils actifs du compte, sans perdre un profil qu'une autre transaction ajoute en même temps :
     * la ligne du compte est verrouillée (créée vide si elle manque), puis lue, et le profil est ajouté aux profils
     * effectifs que {@code profilsEffectifs} déduit des préférences lues sous ce verrou. Sans effet si le profil est déjà
     * effectif.
     *
     * @param profilsEffectifs profils actifs que l'appelant applique aux préférences enregistrées (défauts compris)
     */
    @Transactional
    public void activerProfil(UUID compte, String profil, Function<PreferencesUtilisateur, List<String>> profilsEffectifs) {
        Jdbc.surConnexion(dataSource, "Activation du profil impossible", connexion -> {
            ContexteBase.appliquer(connexion, ContexteBase.Contexte.duCompte(compte));
            Jdbc.modifier(connexion, "INSERT INTO workspace_preference_utilisateur (compte_id) VALUES (?)"
                    + " ON CONFLICT (compte_id) DO NOTHING", Jdbc.parametres(compte));
            PreferencesUtilisateur enregistrees = Jdbc.unique(connexion, LIRE + " FOR UPDATE", Jdbc.parametres(compte),
                    resultat -> preferences(compte, resultat)).orElseThrow();
            List<String> effectifs = profilsEffectifs.apply(enregistrees);
            if (effectifs.contains(profil)) {
                return 0;
            }
            List<String> profils = new ArrayList<>(effectifs);
            profils.add(profil);
            return Jdbc.modifier(connexion, "UPDATE workspace_preference_utilisateur SET profils_actifs = ?,"
                    + " modifie_le = now() WHERE compte_id = ?",
                    Jdbc.parametres(new Jdbc.Tableau("varchar", profils.stream().sorted().toList()), compte));
        });
    }

    /** Enregistre les profils actifs seulement si le compte n'en a encore enregistré aucun. */
    @Transactional
    public void enregistrerProfilsSiAucun(UUID compte, Set<String> profilsActifs) {
        enregistrerProfils(compte, profilsActifs, false);
    }

    private void enregistrerProfils(UUID compte, Set<String> profilsActifs, boolean remplacer) {
        String sql = """
                INSERT INTO workspace_preference_utilisateur (compte_id, profils_actifs, modifie_le)
                VALUES (?, ?, now())
                ON CONFLICT (compte_id)
                DO UPDATE SET profils_actifs = EXCLUDED.profils_actifs, modifie_le = now()
                """ + (remplacer ? "" : " WHERE workspace_preference_utilisateur.profils_actifs IS NULL");
        ecrire(compte, "Enregistrement des profils actifs impossible", sql,
                Jdbc.parametres(compte, new Jdbc.Tableau("varchar", profilsActifs.stream().sorted().toList())));
    }

    /** Écriture des préférences du compte, sous son contexte RLS. */
    private void ecrire(UUID compte, String operation, String sql, Jdbc.Liaison liaison) {
        Jdbc.surConnexion(dataSource, operation, connexion -> {
            ContexteBase.appliquer(connexion, ContexteBase.Contexte.duCompte(compte));
            return Jdbc.modifier(connexion, sql, liaison);
        });
    }

    /**
     * Parmi les comptes donnés, ceux dont les profils actifs enregistrés contiennent le profil. Lecture technique,
     * hors rôle applicatif ; elle n'accorde aucun droit (PRF-05).
     */
    public Set<UUID> comptesAvecProfil(Collection<UUID> comptes, String profil) {
        if (comptes.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(jdbc.lister("""
                SELECT compte_id FROM workspace_preference_utilisateur
                WHERE compte_id = ANY (?) AND ? = ANY (profils_actifs)
                """, Jdbc.parametres(new Jdbc.Tableau("uuid", comptes), profil), resultat -> resultat.getObject(1, UUID.class)));
    }
}
