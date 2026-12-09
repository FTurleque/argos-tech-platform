package io.argos.catalog.profil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Manifeste du profil {@code culture} (suivre-des-entites-cinema, tâche 2.1 ; PRF-16, PRF-04) : cumulable avec les autres
 * profils, trois rubriques, une stratégie déterministe, aucune catégorie de source (PRF-21 : aucun de ses éléments ne paraît
 * dans « Ma veille »).
 */
class ManifesteCultureTest {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private static CatalogueProfils catalogue() {
        return new CatalogueProfils(
                CatalogueProfils.lire(MAPPER, List.of("developpeur", "expert-metier", "artiste", "culture")), Set.of());
    }

    /** PRF-16 : le profil est publié avec les rubriques « Actualités », « Sorties » et « Disponibilités », dans cet ordre. */
    @Test
    void prf16LeProfilCultureEstPublieAvecSesTroisRubriques() {
        ManifesteProfil culture = catalogue().trouver("culture").orElseThrow();

        assertEquals(List.of("actualites", "sorties", "disponibilites"),
                culture.rubriques().stream().map(Rubrique::identifiant).toList());
        assertEquals(List.of("Actualités", "Sorties", "Disponibilités"),
                culture.rubriques().stream().map(Rubrique::libelle).toList());
    }

    /** Le validateur accepte le manifeste : aucune erreur de forme (ADR-0024). */
    @Test
    void leValidateurAccepteLeManifeste() {
        ManifesteProfil culture = catalogue().trouver("culture").orElseThrow();

        assertEquals(List.of(), ValidateurManifeste.erreurs(culture));
    }

    /** Une rubrique de la culture ne range aucune catégorie de source : « Ma veille » n'en restitue rien (PRF-21). */
    @Test
    void aucuneRubriqueNeRangeDeCategorieDeSource() {
        ManifesteProfil culture = catalogue().trouver("culture").orElseThrow();

        assertTrue(culture.rubriques().stream().allMatch(rubrique -> rubrique.categories().isEmpty()));
    }

    /** La sélection est déterministe et l'IA ne décide de rien (ADR-0013) ; les types suivis sont ceux des entités. */
    @Test
    void laSelectionEstDeterministeEtLesTypesSontCeuxDesEntites() {
        ManifesteProfil culture = catalogue().trouver("culture").orElseThrow();

        assertTrue(culture.strategies().stream().allMatch(StrategieDeclaree::deterministe));
        assertTrue(culture.impose(TypeGardeFou.IA_SANS_DECISION));
        assertEquals(List.of("personne", "film", "collection", "serie", "societe", "plateforme", "univers", "media"),
                culture.typesObjetsSuivis());
    }

    /** PRF-04 : publier le profil culture ne modifie pas les manifestes existants. */
    @Test
    void ajouterLeProfilCultureNeModifiePasLesAutresProfils() {
        CatalogueProfils avant = new CatalogueProfils(
                CatalogueProfils.lire(MAPPER, List.of("developpeur", "expert-metier", "artiste")), Set.of());
        CatalogueProfils apres = catalogue();

        for (String profil : List.of("developpeur", "expert-metier", "artiste")) {
            assertEquals(avant.trouver(profil), apres.trouver(profil), profil);
        }
    }
}
