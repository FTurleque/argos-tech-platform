package io.argos.catalog.univers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Fiche d'univers et contrôles du catalogue (ENT-04-S2 : une liste sans œuvre est refusée, fichier et champ nommés). */
class ValidateurUniversTest {

    private static final FicheUnivers.Membre COLLECTION = new FicheUnivers.Membre("tmdb-collection", "8091", "Alien (saga)");

    private static FicheUnivers fiche(String identifiant, FicheUnivers.Membre... membres) {
        return new FicheUnivers(FicheUnivers.FORMAT_COURANT, identifiant, "Libellé " + identifiant, List.of("Autre nom"),
                List.of(membres));
    }

    private static List<String> erreurs(FicheUnivers... fiches) {
        return ValidateurUnivers.erreurs(List.of(fiches));
    }

    private static void assertErreur(List<String> erreurs, String... fragments) {
        assertTrue(erreurs.stream().anyMatch(erreur -> List.of(fragments).stream().allMatch(erreur::contains)),
                "erreur attendue contenant " + List.of(fragments) + " parmi " + erreurs);
    }

    /** Une fiche complète est acceptée, quelle que soit la nature TMDB de ses membres. */
    @Test
    void uneFicheCompleteEstAcceptee() {
        FicheUnivers.Membre film = new FicheUnivers.Membre("tmdb-film", "348", "Alien");
        FicheUnivers.Membre serie = new FicheUnivers.Membre("tmdb-serie", "1399", "Une série");
        FicheUnivers.Membre societe = new FicheUnivers.Membre("tmdb-societe", "420", "Une société");

        assertEquals(List.of(), erreurs(fiche("alien", COLLECTION, film, serie, societe)));
    }

    /** ENT-04-S2 : une liste sans aucune entité TMDB est refusée, l'erreur nomme le fichier et le champ {@code membres}. */
    @Test
    void ent04S2UneListeSansOeuvreEstRefusee() {
        assertErreur(erreurs(fiche("alien")), "catalog/univers/alien.json", "« membres »", "au moins un membre");
        FicheUnivers sansListe = new FicheUnivers(1, "alien", "Alien", List.of(), null);
        assertErreur(erreurs(sansListe), "catalog/univers/alien.json", "« membres »", "au moins un membre");
    }

    /** Une personne, un média ou un fournisseur ne définit pas un univers : seules les œuvres, collections, séries, sociétés. */
    @Test
    void uneSourceDeMembreHorsListeEstRefusee() {
        for (String source : new String[] {"tmdb-personne", "tmdb-fournisseur", "media", "univers", "inconnue", null}) {
            assertErreur(erreurs(fiche("alien", new FicheUnivers.Membre(source, "8091", "Nom"))),
                    "catalog/univers/alien.json", "membres[0].source");
        }
    }

    /** Un identifiant TMDB est un entier positif de dix chiffres au plus. */
    @Test
    void unIdentifiantDeMembreMalFormeEstRefuse() {
        for (String valeur : new String[] {"0", "-1", "abc", "12a", "", " ", "12345678901", null}) {
            assertErreur(erreurs(fiche("alien", new FicheUnivers.Membre("tmdb-film", valeur, "Nom"))),
                    "catalog/univers/alien.json", "membres[0].id");
        }
    }

    @Test
    void unMembreSansLibelleEstRefuse() {
        assertErreur(erreurs(fiche("alien", new FicheUnivers.Membre("tmdb-film", "348", " "))),
                "catalog/univers/alien.json", "membres[0].libelle", "absent");
    }

    @Test
    void unMembreDeclareDeuxFoisEstRefuse() {
        assertErreur(erreurs(fiche("alien", COLLECTION, COLLECTION)), "catalog/univers/alien.json", "membres[1]",
                "déclaré deux fois");
    }

    @Test
    void unFormatDeFicheInconnuEstRefuse() {
        FicheUnivers futur = new FicheUnivers(2, "alien", "Alien", List.of(), List.of(COLLECTION));

        assertErreur(erreurs(futur), "catalog/univers/alien.json", "formatFiche", "2");
    }

    @Test
    void unIdentifiantAbsentOuMalFormeEstRefuse() {
        assertErreur(erreurs(fiche(null, COLLECTION)), "(sans identifiant)", "identifiant", "absent ou mal formé");
        assertErreur(erreurs(fiche("Star Wars", COLLECTION)), "identifiant", "absent ou mal formé");
    }

    @Test
    void unLibelleVideEstRefuse() {
        FicheUnivers sansNom = new FicheUnivers(1, "alien", " ", List.of(), List.of(COLLECTION));

        assertErreur(erreurs(sansNom), "catalog/univers/alien.json", "libelle", "absent");
    }

    @Test
    void unAliasVideEstRefuse() {
        FicheUnivers aliasVide = new FicheUnivers(1, "alien", "Alien", List.of("Saga", " "), List.of(COLLECTION));

        assertErreur(erreurs(aliasVide), "catalog/univers/alien.json", "alias", "valeur vide");
    }

    @Test
    void unIdentifiantDeclareDeuxFoisEstRefuse() {
        assertErreur(erreurs(fiche("alien", COLLECTION), fiche("alien", COLLECTION)), "alien", "identifiant",
                "déclaré deux fois");
    }

    /** Le membre se désigne comme une entité : {@code <source>:<identifiant>}. */
    @Test
    void unMembreSeDesigneCommeUneEntite() {
        assertEquals("tmdb-collection:8091", COLLECTION.entite());
    }
}
