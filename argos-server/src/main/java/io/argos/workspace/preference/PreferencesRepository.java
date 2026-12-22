package io.argos.workspace.preference;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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

    private static final String LIRE_TOUS = """
            SELECT compte_id, mise_en_page, profils_actifs, presentation_veille, contenu_veille, theme, profil_affiche
            FROM workspace_preference_utilisateur WHERE compte_id = ANY (?)
            """;

    /** Choix enregistré dans une colonne de la ligne du compte, et intitulé de l'erreur si la connexion échoue. */
    private enum Choix {
        MISE_EN_PAGE("mise_en_page", "Enregistrement de la mise en page impossible"),
        PRESENTATION("presentation_veille", "Enregistrement de la présentation impossible"),
        CONTENU("contenu_veille", "Enregistrement du contenu de la veille impossible"),
        THEME("theme", "Enregistrement du thème impossible"),
        PROFIL_AFFICHE("profil_affiche", "Enregistrement du profil affiché impossible"),
        PROFILS_ACTIFS("profils_actifs", "Enregistrement des profils actifs impossible");

        private static final String MODELE = """
                INSERT INTO workspace_preference_utilisateur (compte_id, %1$s, modifie_le)
                VALUES (?, ?, now())
                ON CONFLICT (compte_id)
                DO UPDATE SET %1$s = EXCLUDED.%1$s, modifie_le = now()
                """;

        /** Écriture de la valeur : crée la ligne du compte, ou remplace la seule colonne du choix. */
        private final String sql;
        private final String operation;

        Choix(String colonne, String operation) {
            this.sql = MODELE.formatted(colonne);
            this.operation = operation;
        }
    }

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
        ecrire(compte, Choix.MISE_EN_PAGE, miseEnPage);
    }

    /** Remplace la présentation de « Ma veille » enregistrée. */
    @Transactional
    public void enregistrerPresentation(UUID compte, PresentationVeille presentation) {
        ecrire(compte, Choix.PRESENTATION, presentation.name());
    }

    /** Remplace le contenu des éléments de veille enregistré. */
    @Transactional
    public void enregistrerContenu(UUID compte, ContenuVeille contenu) {
        ecrire(compte, Choix.CONTENU, contenu.name());
    }

    /** Remplace le thème d'affichage enregistré. */
    @Transactional
    public void enregistrerTheme(UUID compte, ThemeAffichage theme) {
        ecrire(compte, Choix.THEME, theme.name());
    }

    /** Remplace le profil affiché enregistré. */
    @Transactional
    public void enregistrerProfilAffiche(UUID compte, String profil) {
        ecrire(compte, Choix.PROFIL_AFFICHE, profil);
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
        String condition = remplacer ? "" : " WHERE workspace_preference_utilisateur.profils_actifs IS NULL";
        ecrire(compte, Choix.PROFILS_ACTIFS, condition,
                new Jdbc.Tableau("varchar", profilsActifs.stream().sorted().toList()));
    }

    private void ecrire(UUID compte, Choix choix, String valeur) {
        ecrire(compte, choix, "", valeur);
    }

    /** Écrit un choix du compte, sous son contexte RLS ; {@code condition} restreint le remplacement d'une ligne existante. */
    private void ecrire(UUID compte, Choix choix, String condition, Object valeur) {
        Jdbc.surConnexion(dataSource, choix.operation, connexion -> {
            ContexteBase.appliquer(connexion, ContexteBase.Contexte.duCompte(compte));
            return Jdbc.modifier(connexion, choix.sql + condition, Jdbc.parametres(compte, valeur));
        });
    }

    /**
     * Préférences enregistrées de chacun des comptes, {@link PreferencesUtilisateur#aucune} pour un compte sans ligne.
     * Lecture technique, hors rôle applicatif ; elle n'accorde aucun droit (PRF-05).
     */
    public Map<UUID, PreferencesUtilisateur> lireTous(Collection<UUID> comptes) {
        Map<UUID, PreferencesUtilisateur> parCompte = new HashMap<>();
        if (comptes.isEmpty()) {
            return parCompte;
        }
        comptes.forEach(compte -> parCompte.put(compte, PreferencesUtilisateur.aucune(compte)));
        jdbc.lister(LIRE_TOUS, Jdbc.parametres(new Jdbc.Tableau("uuid", comptes)),
                resultat -> preferences(resultat.getObject("compte_id", UUID.class), resultat))
                .forEach(enregistrees -> parCompte.put(enregistrees.compte(), enregistrees));
        return parCompte;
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
