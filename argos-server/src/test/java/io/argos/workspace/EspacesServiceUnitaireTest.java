package io.argos.workspace;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.commun.DonneeInvalide;

/**
 * Saisies refusées par le service des espaces (ACC-03, ACC-05) : nom d'espace vide, blanc ou trop long, adresse
 * d'invitation invalide, rôle absent. L'appartenance se juge avant la saisie d'une invitation ou d'un changement de
 * rôle : le service la tient ici pour acquise, au rôle d'administrateur. Il est construit sans base : une saisie qui
 * l'atteindrait échouerait autrement que par {@link DonneeInvalide}.
 */
class EspacesServiceUnitaireTest {

    private static final int LONGUEUR_MAX_NOM = 120;

    private static final int LONGUEUR_MAX_ADRESSE = 254;

    private final EspacesService espaces = new EspacesService() {
        @Override
        public Role exiger(Compte compte, UUID espaceId, Role minimum) {
            return Role.ADMINISTRATEUR;
        }
    };
    private final Compte alice = new Compte(UUID.randomUUID(), "alice", "alice", "alice@argos.test", false, null);
    private final UUID espace = UUID.randomUUID();

    @Test
    void nomDEspaceVideBlancOuTropLongRefuse() {
        for (String nom : new String[] {null, "", "   ", "n".repeat(LONGUEUR_MAX_NOM + 1)}) {
            assertThrows(DonneeInvalide.class, () -> espaces.creer(alice, nom), String.valueOf(nom));
        }
    }

    @Test
    void invitationAdresseInvalideOuSansRoleRefusee() {
        for (String adresse : new String[] {null, "", "sans-arobase", "deux@@argos.test", "a@b"}) {
            assertThrows(DonneeInvalide.class, () -> espaces.inviter(alice, espace, adresse, Role.LECTEUR), String.valueOf(adresse));
        }
        assertThrows(DonneeInvalide.class, () -> espaces.inviter(alice, espace, "bob@argos.test", null));
    }

    /** L'analyse d'une adresse démesurée n'occupe pas le serveur : sa longueur se contrôle avant sa forme. */
    @Test
    void invitationAdresseTropLongueRefuseeAussitot() {
        String demesuree = "a@" + ".".repeat(100_000) + "@";
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> assertThrows(DonneeInvalide.class,
                () -> espaces.inviter(alice, espace, demesuree, Role.LECTEUR)));
        String trop = "a".repeat(LONGUEUR_MAX_ADRESSE + 1 - "@argos.test".length()) + "@argos.test";
        assertThrows(DonneeInvalide.class, () -> espaces.inviter(alice, espace, trop, Role.LECTEUR));
    }

    @Test
    void changementDeRoleSansRoleRefuse() {
        assertThrows(DonneeInvalide.class, () -> espaces.changerRole(alice, espace, alice.id(), null));
    }
}
