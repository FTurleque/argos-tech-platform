package io.argos.workspace;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.argos.commun.AccesRefuse;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.commun.ContexteBase;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Introuvable;
import io.argos.commun.Jdbc;
import io.argos.commun.MotifRefus;
import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.commun.RegleViolee;
import io.argos.horloge.LectureHeure;

/**
 * Espaces, appartenances, rôles et invitations (ACC-03, ACC-04, ACC-05).
 *
 * <p>Chaque opération vérifie d'abord l'appartenance et le rôle du compte ({@link #exiger}),
 * puis s'exécute avec l'espace courant transmis à PostgreSQL, dont la RLS refait le contrôle.
 * L'appartenance est relue à chaque requête : une révocation s'applique dès la requête suivante.
 */
@ApplicationScoped
public class EspacesService {

    /** Espace vu par un de ses membres. */
    public record EspaceDeCompte(UUID id, String nom, Role role, OffsetDateTime creeLe) {
    }

    /** Membre d'un espace. */
    public record Membre(UUID compteId, String nomAffiche, Role role, OffsetDateTime depuis) {
    }

    /**
     * Invitation à rejoindre un espace.
     *
     * @param espaceNom nom de l'espace, lisible d'un membre et du destinataire d'une invitation en attente ; nul sinon (ACC-22)
     */
    public record Invitation(UUID id, UUID espaceId, String espaceNom, String email, Role role, String etat, String invitePar,
            OffsetDateTime creeLe, OffsetDateTime expireLe) {
    }

    /** Longueur maximale du nom d'un espace, celle de la contrainte de la table. */
    private static final int NOM_MAX = 120;

    /** Fin de requête d'une liste paginée : taille, puis décalage. */
    private static final String PAGE = " LIMIT ? OFFSET ?";

    /** Longueur maximale d'une adresse e-mail (RFC 5321). */
    private static final int EMAIL_MAX = 254;

    /** Forme d'une adresse ; son analyse est coûteuse sur un texte long, dont la longueur se contrôle donc avant. */
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    @ConfigProperty(name = "argos.invitations.validite-jours", defaultValue = "14")
    int validiteJours;

    /** Nombre maximal d'invitations en attente et non expirées d'un espace (ACC-24). */
    @ConfigProperty(name = "argos.invitations.en-attente-max", defaultValue = "50")
    int enAttenteMax;

    @Inject
    Clock horloge;

    @Inject
    ContexteBase base;

    // ------------------------------------------------------------------ contrôle

    /**
     * Vérifie que le compte est membre de l'espace avec au moins le rôle demandé.
     *
     * @throws AccesRefuse {@link MotifRefus#NON_MEMBRE} si le compte n'est pas membre ou si l'espace
     *                     n'existe pas, {@link MotifRefus#ROLE_INSUFFISANT} si le rôle ne suffit pas
     */
    public Role exiger(Compte compte, UUID espaceId, Role minimum) {
        Optional<Role> role = base.executer(new Contexte(compte.id(), null, null), connexion -> Jdbc.unique(connexion,
                "SELECT role FROM appartenance WHERE espace_id = ? AND compte_id = argos_compte_courant()",
                Jdbc.parametres(espaceId), resultat -> Role.valueOf(resultat.getString(1))));
        return roleSuffisant(role, minimum);
    }

    private static Role roleSuffisant(Optional<Role> role, Role minimum) {
        if (role.isEmpty()) {
            throw new AccesRefuse(MotifRefus.NON_MEMBRE);
        }
        if (!role.get().auMoins(minimum)) {
            throw new AccesRefuse(MotifRefus.ROLE_INSUFFISANT);
        }
        return role.get();
    }

    // ------------------------------------------------------------------ espaces

    /** Crée un espace dont le compte devient administrateur (ACC-03-S1). */
    public EspaceDeCompte creer(Compte compte, String nom) {
        String nomPropre = nomValide(nom);
        UUID id = UUID.randomUUID();
        return base.executer(new Contexte(compte.id(), null, id), connexion -> {
            Jdbc.modifier(connexion, "INSERT INTO espace (id, nom, cree_par) VALUES (?, ?, argos_compte_courant())",
                    Jdbc.parametres(id, nomPropre));
            Jdbc.modifier(connexion,
                    "INSERT INTO appartenance (espace_id, compte_id, role) VALUES (?, argos_compte_courant(), 'ADMINISTRATEUR')",
                    Jdbc.parametres(id));
            return lireEspace(connexion, id).orElseThrow();
        });
    }

    /** Renomme un espace ; réservé à ses administrateurs (ACC-21). */
    public EspaceDeCompte renommer(Compte compte, UUID espaceId, String nom) {
        exiger(compte, espaceId, Role.ADMINISTRATEUR);
        String nomPropre = nomValide(nom);
        return base.executer(new Contexte(compte.id(), null, espaceId), connexion -> {
            int renommes = Jdbc.modifier(connexion, "UPDATE espace SET nom = ? WHERE id = ?", Jdbc.parametres(nomPropre, espaceId));
            EspaceDeCompte renomme = lireEspace(connexion, espaceId).orElseThrow(() -> new AccesRefuse(MotifRefus.NON_MEMBRE));
            if (renommes == 0) {
                throw new AccesRefuse(MotifRefus.ROLE_INSUFFISANT);
            }
            return renomme;
        });
    }

    private static String nomValide(String nom) {
        String nomPropre = nom == null ? "" : nom.trim();
        if (nomPropre.isEmpty() || nomPropre.length() > NOM_MAX) {
            throw new DonneeInvalide("Le nom de l'espace doit contenir de 1 à " + NOM_MAX + " caractères.");
        }
        return nomPropre;
    }

    /** Espaces dont le compte est membre ; vide pour un nouveau compte (ACC-02-S1). */
    public List<EspaceDeCompte> mesEspaces(Compte compte) {
        return base.executer(new Contexte(compte.id(), null, null), connexion -> Jdbc.lister(connexion,
                "SELECT e.id, e.nom, a.role, e.cree_le FROM appartenance a JOIN espace e ON e.id = a.espace_id"
                        + " WHERE a.compte_id = argos_compte_courant() ORDER BY e.nom, e.id",
                Jdbc.sansParametre(), EspacesService::espace));
    }

    public EspaceDeCompte obtenir(Compte compte, UUID espaceId) {
        exiger(compte, espaceId, Role.LECTEUR);
        return base.executer(new Contexte(compte.id(), null, espaceId),
                connexion -> lireEspace(connexion, espaceId).orElseThrow(() -> new AccesRefuse(MotifRefus.NON_MEMBRE)));
    }

    // ------------------------------------------------------------------ membres

    public List<Membre> membres(Compte compte, UUID espaceId) {
        exiger(compte, espaceId, Role.LECTEUR);
        return base.executer(new Contexte(compte.id(), null, espaceId), connexion -> lireMembres(connexion, espaceId));
    }

    /** Change le rôle d'un membre ; réservé aux administrateurs de l'espace (ACC-03-S2). */
    public Membre changerRole(Compte compte, UUID espaceId, UUID cibleId, Role nouveauRole) {
        // L'appartenance se juge avant la saisie (ACC-03-S5).
        exiger(compte, espaceId, Role.ADMINISTRATEUR);
        if (nouveauRole == null) {
            throw new DonneeInvalide("Rôle obligatoire : LECTEUR, CONTRIBUTEUR ou ADMINISTRATEUR.");
        }
        return base.executer(new Contexte(compte.id(), null, espaceId), connexion -> {
            verrouillerEspace(connexion, espaceId);
            Role actuel = roleDe(connexion, espaceId, cibleId);
            if (actuel == Role.ADMINISTRATEUR && nouveauRole != Role.ADMINISTRATEUR) {
                verifierAutreAdministrateur(connexion, espaceId);
            }
            Jdbc.modifier(connexion, "UPDATE appartenance SET role = ? WHERE espace_id = ? AND compte_id = ?",
                    Jdbc.parametres(nouveauRole.name(), espaceId, cibleId));
            // Le membre visé peut avoir quitté l'espace sans attendre le verrou : la liste relue ne le contient alors plus.
            return lireMembres(connexion, espaceId).stream().filter(membre -> membre.compteId().equals(cibleId)).findFirst()
                    .orElseThrow(EspacesService::membreInconnu);
        });
    }

    /** Retire un membre de l'espace ; effectif dès sa requête suivante (ACC-05-S2). */
    public void revoquer(Compte compte, UUID espaceId, UUID cibleId) {
        exiger(compte, espaceId, Role.ADMINISTRATEUR);
        base.executer(new Contexte(compte.id(), null, espaceId), connexion -> {
            verrouillerEspace(connexion, espaceId);
            if (roleDe(connexion, espaceId, cibleId) == Role.ADMINISTRATEUR) {
                verifierAutreAdministrateur(connexion, espaceId);
            }
            Jdbc.modifier(connexion, "DELETE FROM appartenance WHERE espace_id = ? AND compte_id = ?",
                    Jdbc.parametres(espaceId, cibleId));
            return null;
        });
    }

    /**
     * Retire de l'espace le compte lui-même ; effectif dès sa requête suivante (ACC-20).
     *
     * <p>Un administrateur passe par le verrou de l'espace, comme un retrait, puis son rôle est relu. Un autre membre ne
     * peut pas prendre ce verrou (politique {@code espace_modification}) : sa suppression porte le rôle lu, que la base
     * réévalue après l'attente d'une promotion concurrente.
     *
     * @throws RegleViolee {@code DERNIER_ADMINISTRATEUR} pour le seul administrateur de l'espace, {@code DEPART_A_REFAIRE}
     *                     si le rôle a changé pendant la demande
     */
    public void quitter(Compte compte, UUID espaceId) {
        Role role = exiger(compte, espaceId, Role.LECTEUR);
        base.executer(new Contexte(compte.id(), null, espaceId), connexion -> {
            if (role == Role.ADMINISTRATEUR) {
                if (!verrouPris(connexion, espaceId) || !resteAdministrateur(connexion, espaceId, compte.id())) {
                    throw departARefaire();
                }
                verifierAutreAdministrateur(connexion, espaceId);
            }
            int supprimees = Jdbc.modifier(connexion,
                    "DELETE FROM appartenance WHERE espace_id = ? AND compte_id = argos_compte_courant() AND role = ?",
                    Jdbc.parametres(espaceId, role.name()));
            if (supprimees == 0) {
                throw departARefaire();
            }
            return supprimees;
        });
    }

    private static RegleViolee departARefaire() {
        return new RegleViolee("DEPART_A_REFAIRE", "Votre rôle vient de changer : refaites votre demande.");
    }

    // ------------------------------------------------------------------ invitations

    /**
     * Invite une adresse e-mail avec un rôle ; réservé aux administrateurs (ACC-05-S1). Les contrôles d'ACC-24
     * s'exécutent sous le verrou de l'espace : deux demandes concurrentes passent l'une après l'autre.
     *
     * @throws RegleViolee {@code DEJA_MEMBRE} si l'adresse est celle d'un membre, {@code INVITATION_DEJA_EMISE} si une
     *                     invitation de l'espace l'attend déjà, {@code INVITATIONS_TROP_NOMBREUSES} si l'espace atteint
     *                     son nombre maximal d'invitations en attente
     */
    public Invitation inviter(Compte compte, UUID espaceId, String email, Role role) {
        // L'appartenance se juge avant la saisie : un non-membre n'apprend rien de l'espace (ACC-05-S6).
        exiger(compte, espaceId, Role.ADMINISTRATEUR);
        String adresse = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (adresse.length() > EMAIL_MAX || !EMAIL.matcher(adresse).matches()) {
            throw new DonneeInvalide("Adresse e-mail invalide.");
        }
        if (role == null) {
            throw new DonneeInvalide("Rôle obligatoire : LECTEUR, CONTRIBUTEUR ou ADMINISTRATEUR.");
        }
        UUID id = UUID.randomUUID();
        return base.executer(new Contexte(compte.id(), null, espaceId), connexion -> {
            verrouillerEspace(connexion, espaceId);
            // Le rôle a pu changer pendant l'attente du verrou.
            roleSuffisant(roleLu(connexion, espaceId, compte.id()), Role.ADMINISTRATEUR);
            verifierEmission(connexion, espaceId, adresse);
            // L'échéance part de l'horloge qui juge ensuite l'expiration (ACC-29).
            OffsetDateTime echeance = LectureHeure.dateHeure(horloge).plusDays(validiteJours);
            Jdbc.modifier(connexion, "INSERT INTO invitation (id, espace_id, email, role, invite_par, expire_le)"
                    + " VALUES (?, ?, ?, ?, argos_compte_courant(), ?)",
                    Jdbc.parametres(id, espaceId, adresse, role.name(), echeance));
            return lireInvitations(connexion, LectureInvitations.PAR_IDENTIFIANT, id).get(0);
        });
    }

    private void verifierEmission(Connection connexion, UUID espaceId, String adresse) {
        if (compter(connexion, "SELECT count(*) FROM appartenance a JOIN compte co ON co.id = a.compte_id"
                + " WHERE a.espace_id = ? AND lower(co.email) = ?", espaceId, adresse) > 0) {
            throw new RegleViolee("DEJA_MEMBRE", "Cette personne est déjà membre de l'espace.");
        }
        OffsetDateTime maintenant = LectureHeure.dateHeure(horloge);
        if (compter(connexion, "SELECT count(*) FROM invitation WHERE espace_id = ? AND lower(email) = ?"
                + " AND etat = 'EN_ATTENTE' AND expire_le > ?", espaceId, adresse, maintenant) > 0) {
            throw new RegleViolee("INVITATION_DEJA_EMISE",
                    "Une invitation attend déjà cette adresse. Révoquez-la pour en émettre une autre.");
        }
        if (compter(connexion, "SELECT count(*) FROM invitation WHERE espace_id = ? AND etat = 'EN_ATTENTE' AND expire_le > ?",
                espaceId, maintenant) >= enAttenteMax) {
            throw new RegleViolee("INVITATIONS_TROP_NOMBREUSES", "L'espace a déjà " + enAttenteMax
                    + " invitations en attente, le nombre maximal. Révoquez-en une avant d'inviter une autre personne.");
        }
    }

    private static long compter(Connection connexion, String requete, Object... valeurs) {
        return Jdbc.unique(connexion, requete, Jdbc.parametres(valeurs), resultat -> resultat.getLong(1)).orElse(0L);
    }

    /**
     * Page des invitations de l'espace, tous états, de la plus ancienne à la plus récente (PERF-07, ARCH-0059).
     *
     * @throws AccesRefuse sans le rôle administrateur de l'espace
     */
    public Page<Invitation> invitations(Compte compte, UUID espaceId, Pagination pagination) {
        exiger(compte, espaceId, Role.ADMINISTRATEUR);
        return base.executer(new Contexte(compte.id(), null, espaceId), connexion -> {
            long total = compter(connexion, "SELECT count(*) FROM invitation WHERE espace_id = ?", espaceId);
            List<Invitation> invitations = Jdbc.lister(connexion, LectureInvitations.PAR_ESPACE.sql + PAGE,
                    Jdbc.parametres(espaceId, pagination.taille(), pagination.decalage()), EspacesService::invitation);
            return Page.depuis(invitations, pagination, total);
        });
    }

    public void revoquerInvitation(Compte compte, UUID espaceId, UUID invitationId) {
        exiger(compte, espaceId, Role.ADMINISTRATEUR);
        int modifiees = base.executer(new Contexte(compte.id(), null, espaceId), connexion -> Jdbc.modifier(connexion,
                "UPDATE invitation SET etat = 'REVOQUEE' WHERE id = ? AND espace_id = ? AND etat = 'EN_ATTENTE'",
                Jdbc.parametres(invitationId, espaceId)));
        if (modifiees == 0) {
            throw new RegleViolee("INVITATION_INACTIVE", "Aucune invitation en attente avec cet identifiant.");
        }
    }

    /** Page des invitations en attente adressées à l'e-mail vérifié du compte, de la plus ancienne à la plus récente (ACC-25). */
    public Page<Invitation> mesInvitations(Compte compte, String emailVerifie, Pagination pagination) {
        if (emailVerifie == null) {
            return Page.depuis(List.of(), pagination, 0);
        }
        OffsetDateTime maintenant = LectureHeure.dateHeure(horloge);
        return base.executer(new Contexte(compte.id(), emailVerifie, null), connexion -> {
            long total = compter(connexion, "SELECT count(*) FROM invitation i WHERE "
                    + LectureInvitations.EN_ATTENTE_POUR_EMAIL.condition, maintenant, emailVerifie);
            List<Invitation> recues = Jdbc.lister(connexion, LectureInvitations.EN_ATTENTE_POUR_EMAIL.sql + PAGE,
                    Jdbc.parametres(maintenant, emailVerifie, pagination.taille(), pagination.decalage()),
                    EspacesService::invitation);
            return Page.depuis(recues, pagination, total);
        });
    }

    /**
     * Accepte une invitation adressée à l'e-mail vérifié du compte (ACC-05-S1).
     *
     * @throws Introuvable si aucune invitation adressée à cet e-mail ne porte cet identifiant : ce
     *                     n'est pas un refus d'accès à un espace, il n'est donc pas journalisé
     * @throws RegleViolee {@code INVITATION_INACTIVE} si l'invitation est déjà acceptée ou révoquée,
     *                     {@code INVITATION_EXPIREE} si elle a expiré, {@code DEJA_MEMBRE} si le compte
     *                     est déjà membre de l'espace
     */
    public EspaceDeCompte accepter(Compte compte, String emailVerifie, UUID invitationId) {
        if (emailVerifie == null) {
            throw new Introuvable("Aucune invitation ne vous est adressée avec cet identifiant.");
        }
        Contexte contexte = new Contexte(compte.id(), emailVerifie, null);
        Invitation invitation = base.executer(contexte,
                connexion -> lireInvitations(connexion, LectureInvitations.PAR_IDENTIFIANT, invitationId))
                .stream().filter(candidate -> emailVerifie.equalsIgnoreCase(candidate.email()))
                .findFirst().orElseThrow(() -> new Introuvable("Aucune invitation ne vous est adressée avec cet identifiant."));
        if (!"EN_ATTENTE".equals(invitation.etat())) {
            throw new RegleViolee("INVITATION_INACTIVE", "L'invitation a déjà été acceptée ou révoquée.");
        }
        if (!invitation.expireLe().isAfter(LectureHeure.dateHeure(horloge))) {
            throw new RegleViolee("INVITATION_EXPIREE", "L'invitation a expiré.");
        }
        UUID espaceId = invitation.espaceId();
        return base.executer(contexte.dansEspace(espaceId), connexion -> {
            // Verrou de l'invitation : une révocation ou une autre acceptation de la même invitation passe avant ou après.
            if (Jdbc.unique(connexion, "SELECT 1 FROM invitation WHERE id = ? AND etat = 'EN_ATTENTE' FOR UPDATE",
                    Jdbc.parametres(invitationId), resultat -> resultat.getInt(1)).isEmpty()) {
                throw new RegleViolee("INVITATION_INACTIVE", "L'invitation n'est plus en attente.");
            }
            int entrees = Jdbc.modifier(connexion, "INSERT INTO appartenance (espace_id, compte_id, role)"
                    + " VALUES (?, argos_compte_courant(), ?) ON CONFLICT DO NOTHING", Jdbc.parametres(espaceId, invitation.role().name()));
            if (entrees == 0) {
                throw new RegleViolee("DEJA_MEMBRE", "Vous êtes déjà membre de cet espace.");
            }
            Jdbc.modifier(connexion, "UPDATE invitation SET etat = 'ACCEPTEE', destinataire_id = argos_compte_courant() WHERE id = ?",
                    Jdbc.parametres(invitationId));
            return lireEspace(connexion, espaceId).orElseThrow();
        });
    }

    // ------------------------------------------------------------------ lecture

    private static Optional<EspaceDeCompte> lireEspace(Connection connexion, UUID espaceId) {
        return Jdbc.unique(connexion, "SELECT e.id, e.nom, a.role, e.cree_le FROM espace e"
                + " JOIN appartenance a ON a.espace_id = e.id AND a.compte_id = argos_compte_courant()"
                + " WHERE e.id = ?", Jdbc.parametres(espaceId), EspacesService::espace);
    }

    private static EspaceDeCompte espace(ResultSet resultat) throws SQLException {
        return new EspaceDeCompte(resultat.getObject(1, UUID.class), resultat.getString(2), Role.valueOf(resultat.getString(3)),
                resultat.getObject(4, OffsetDateTime.class));
    }

    private static List<Membre> lireMembres(Connection connexion, UUID espaceId) {
        return Jdbc.lister(connexion, "SELECT a.compte_id, co.nom_affiche, a.role, a.depuis FROM appartenance a"
                + " JOIN compte co ON co.id = a.compte_id WHERE a.espace_id = ? ORDER BY co.nom_affiche, a.compte_id",
                Jdbc.parametres(espaceId), resultat -> new Membre(resultat.getObject(1, UUID.class), resultat.getString(2),
                        Role.valueOf(resultat.getString(3)), resultat.getObject(4, OffsetDateTime.class)));
    }

    /** Lectures d'invitations admises : ensemble fermé de requêtes, valeurs toujours liées en paramètres. */
    private enum LectureInvitations {
        PAR_IDENTIFIANT("i.id = ?"),
        PAR_ESPACE("i.espace_id = ?"),
        EN_ATTENTE_POUR_EMAIL("i.etat = 'EN_ATTENTE' AND i.expire_le > ? AND lower(i.email) = ?");

        private static final String MODELE = """
                SELECT i.id, i.espace_id, argos_nom_espace_invite(i.espace_id), i.email, i.role, i.etat, co.nom_affiche,
                       i.cree_le, i.expire_le
                FROM invitation i JOIN compte co ON co.id = i.invite_par WHERE %s ORDER BY i.cree_le, i.id
                """;

        private final String condition;
        private final String sql;

        LectureInvitations(String condition) {
            this.condition = condition;
            this.sql = MODELE.formatted(condition);
        }
    }

    private static List<Invitation> lireInvitations(Connection connexion, LectureInvitations lecture, Object... valeurs) {
        return Jdbc.lister(connexion, lecture.sql, Jdbc.parametres(valeurs), EspacesService::invitation);
    }

    private static Invitation invitation(ResultSet resultat) throws SQLException {
        return new Invitation(resultat.getObject(1, UUID.class), resultat.getObject(2, UUID.class), resultat.getString(3),
                resultat.getString(4), Role.valueOf(resultat.getString(5)), resultat.getString(6), resultat.getString(7),
                resultat.getObject(8, OffsetDateTime.class), resultat.getObject(9, OffsetDateTime.class));
    }

    private static Optional<Role> roleLu(Connection connexion, UUID espaceId, UUID compteId) {
        return Jdbc.unique(connexion, "SELECT role FROM appartenance WHERE espace_id = ? AND compte_id = ?",
                Jdbc.parametres(espaceId, compteId), resultat -> Role.valueOf(resultat.getString(1)));
    }

    private static Role roleDe(Connection connexion, UUID espaceId, UUID compteId) {
        return roleLu(connexion, espaceId, compteId).orElseThrow(EspacesService::membreInconnu);
    }

    private static boolean resteAdministrateur(Connection connexion, UUID espaceId, UUID compteId) {
        return roleLu(connexion, espaceId, compteId).filter(Role.ADMINISTRATEUR::equals).isPresent();
    }

    private static RegleViolee membreInconnu() {
        return new RegleViolee("MEMBRE_INCONNU", "Ce compte n'est pas membre de l'espace.");
    }

    /**
     * Verrouille la ligne de l'espace jusqu'à la fin de la transaction : deux changements de rôle ou
     * retraits concurrents dans le même espace s'exécutent l'un après l'autre, et le second compte
     * les administrateurs après la validation du premier (INV-1 sûr en concurrence).
     */
    private static void verrouillerEspace(Connection connexion, UUID espaceId) {
        if (!verrouPris(connexion, espaceId)) {
            throw new AccesRefuse(MotifRefus.NON_MEMBRE);
        }
    }

    /** Verrou de l'espace, que la base réserve à ses administrateurs ; faux si le compte ne l'est plus. */
    private static boolean verrouPris(Connection connexion, UUID espaceId) {
        return Jdbc.unique(connexion, "SELECT 1 FROM espace WHERE id = ? FOR UPDATE", Jdbc.parametres(espaceId),
                resultat -> resultat.getInt(1)).isPresent();
    }

    /** INV-1 : un espace garde toujours au moins un administrateur. */
    private static void verifierAutreAdministrateur(Connection connexion, UUID espaceId) {
        long administrateurs = Jdbc.unique(connexion,
                "SELECT count(*) FROM appartenance WHERE espace_id = ? AND role = 'ADMINISTRATEUR'",
                Jdbc.parametres(espaceId), resultat -> resultat.getLong(1)).orElse(0L);
        if (administrateurs <= 1) {
            throw new RegleViolee("DERNIER_ADMINISTRATEUR", "Un espace garde toujours au moins un administrateur.");
        }
    }
}
