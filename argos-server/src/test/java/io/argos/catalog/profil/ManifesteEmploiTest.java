package io.argos.catalog.profil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Manifeste du profil {@code emploi} (barometres-emploi, tâche 2.1 ; EMP-01, PRF-04) : cumulable avec les autres profils, une
 * rubrique « Marché du travail », une stratégie déterministe, aucune catégorie de source (PRF-21 : aucun de ses éléments ne
 * paraît dans « Ma veille »).
 */
class ManifesteEmploiTest {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private static final List<String> AUTRES = List.of("developpeur", "expert-metier", "artiste", "culture");

    private static CatalogueProfils catalogue() {
        List<String> tous = Stream.concat(AUTRES.stream(), Stream.of("emploi")).toList();
        return new CatalogueProfils(CatalogueProfils.lire(MAPPER, tous), Set.of());
    }

    /** EMP-01 : le profil est publié avec la seule rubrique « Marché du travail ». */
    @Test
    void emp01LeProfilEmploiEstPublieAvecLaRubriqueMarche() {
        ManifesteProfil emploi = catalogue().trouver("emploi").orElseThrow();

        assertEquals(List.of("marche"), emploi.rubriques().stream().map(Rubrique::identifiant).toList());
        assertEquals(List.of("Marché du travail"), emploi.rubriques().stream().map(Rubrique::libelle).toList());
        assertEquals("Emploi", emploi.libelle());
    }

    /** Le validateur accepte le manifeste : aucune erreur de forme (ADR-0024). */
    @Test
    void leValidateurAccepteLeManifeste() {
        assertEquals(List.of(), ValidateurManifeste.erreurs(catalogue().trouver("emploi").orElseThrow()));
    }

    /** La rubrique ne range aucune catégorie de source : « Ma veille » n'en restitue rien (PRF-21, EMP-01). */
    @Test
    void aucuneRubriqueNeRangeDeCategorieDeSource() {
        ManifesteProfil emploi = catalogue().trouver("emploi").orElseThrow();

        assertTrue(emploi.rubriques().stream().allMatch(rubrique -> rubrique.categories().isEmpty()));
    }

    /** Les indicateurs sont ceux de France Travail, sans calcul d'Argos ni décision de l'IA (EMP-06, ADR-0013). */
    @Test
    void laSelectionEstDeterministeEtLIaNeDecideDeRien() {
        ManifesteProfil emploi = catalogue().trouver("emploi").orElseThrow();

        assertTrue(emploi.strategies().stream().allMatch(StrategieDeclaree::deterministe));
        assertTrue(emploi.impose(TypeGardeFou.IA_SANS_DECISION));
        assertEquals(List.of("barometre"), emploi.typesObjetsSuivis());
        assertEquals(List.of("france-travail-marche-travail"), emploi.connecteurs());
    }

    /** PRF-04 : publier le profil emploi ne modifie pas les manifestes existants. */
    @Test
    void ajouterLeProfilEmploiNeModifiePasLesAutresProfils() {
        CatalogueProfils avant = new CatalogueProfils(CatalogueProfils.lire(MAPPER, AUTRES), Set.of());
        CatalogueProfils apres = catalogue();

        for (String profil : AUTRES) {
            assertEquals(avant.trouver(profil), apres.trouver(profil), profil);
        }
    }
}
