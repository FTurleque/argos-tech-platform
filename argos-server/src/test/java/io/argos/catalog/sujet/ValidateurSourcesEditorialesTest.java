package io.argos.catalog.sujet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.argos.catalog.FicheInvalideException;

/** Sources éditoriales du catalogue et leur désignation par les fiches (SUJ-12-S7, ADR-0050). */
class ValidateurSourcesEditorialesTest {

    private static final Set<String> PROFILS = Set.of("developpeur");
    private static final Set<String> ICONES = Set.of("langage");
    private static final SourceEditoriale BLOG = new SourceEditoriale("blog-python", "Blog Python, CC BY 3.0",
            "https://blog.python.test/rss.xml", true);

    private static FicheSujet fiche(String identifiant, String... sources) {
        return new FicheSujet(FicheSujet.FORMAT_COURANT, identifiant, "Libellé " + identifiant, "Description.", "developpement",
                "developpeur", "langage", List.of(), new CriteresSujet(null, null, null, null, List.of(sources)), null);
    }

    private static void assertErreur(List<String> erreurs, String... fragments) {
        assertTrue(erreurs.stream().anyMatch(erreur -> List.of(fragments).stream().allMatch(erreur::contains)),
                "erreur attendue contenant " + List.of(fragments) + " parmi " + erreurs);
    }

    private static List<String> erreurs(SourceEditoriale... sources) {
        return ValidateurSourcesEditoriales.erreurs(List.of(sources));
    }

    @Test
    void uneSourceCompleteEstAcceptee() {
        assertEquals(List.of(), erreurs(BLOG));
    }

    @Test
    void lIdentifiantEstExigeBienFormeEtUnique() {
        assertErreur(erreurs(new SourceEditoriale(null, "Blog", "https://blog.test/a", true)), "(sans identifiant)", "identifiant",
                "mal formé");
        assertErreur(erreurs(new SourceEditoriale("Blog_Python", "Blog", "https://blog.test/a", true)), "Blog_Python", "mal formé");
        assertErreur(erreurs(new SourceEditoriale("a".repeat(ValidateurSourcesEditoriales.IDENTIFIANT_MAX + 1), "Blog",
                "https://blog.test/a", true)), "identifiant", "mal formé");
        assertErreur(erreurs(BLOG, new SourceEditoriale("blog-python", "Autre", "https://autre.test/a", true)), "blog-python",
                "déclarée deux fois");
    }

    @Test
    void leLibelleEstExigeEtBorne() {
        assertErreur(erreurs(new SourceEditoriale("blog", " ", "https://blog.test/a", true)), "libelle", "absent");
        assertErreur(erreurs(new SourceEditoriale("blog", "x".repeat(ValidateurSourcesEditoriales.LIBELLE_MAX + 1),
                "https://blog.test/a", true)), "libelle", "plus de 200");
    }

    @Test
    void lAdresseEstUneAdresseHttpsSansIdentifiantsNiFragment() {
        assertErreur(erreurs(new SourceEditoriale("blog", "Blog", null, true)), "adresse", "absente");
        assertErreur(erreurs(new SourceEditoriale("blog", "Blog", "http://blog.test/rss", true)), "adresse https attendue");
        assertErreur(erreurs(new SourceEditoriale("blog", "Blog", "https:///rss", true)), "hôte absent");
        assertErreur(erreurs(new SourceEditoriale("blog", "Blog", "https://moi:secret@blog.test/rss", true)), "identifiants");
        assertErreur(erreurs(new SourceEditoriale("blog", "Blog", "https://blog.test/rss#fin", true)), "fragment");
        assertErreur(erreurs(new SourceEditoriale("blog", "Blog", "https://blog.test/ rss", true)), "adresse illisible");
        assertErreur(erreurs(new SourceEditoriale("blog", "Blog",
                "https://blog.test/" + "a".repeat(ValidateurSourcesEditoriales.ADRESSE_MAX), true)), "plus de 2000");
        assertErreur(erreurs(BLOG, new SourceEditoriale("autre", "Autre", "https://BLOG.python.test/rss.xml", true)),
                "déclarée par deux sources");
        assertErreur(erreurs(BLOG, new SourceEditoriale("autre", "Autre", "HTTPS://blog.python.test/rss.xml", true)),
                "déclarée par deux sources");
        assertErreur(erreurs(BLOG, new SourceEditoriale("autre", "Autre", "https://blog.python.test:/rss.xml", true)),
                "déclarée par deux sources");
    }

    /** Seuls le schéma et l'hôte sont insensibles à la casse : le chemin et la requête distinguent deux flux. */
    @Test
    void deuxAdressesQuiNeDifferentQueParLaCasseDuCheminOuDeLaRequeteSontDistinctes() {
        assertEquals(List.of(), erreurs(BLOG, new SourceEditoriale("autre", "Autre", "https://blog.python.test/RSS.xml", true)));
        assertEquals(List.of(), erreurs(new SourceEditoriale("flux-a", "Flux A", "https://blog.test/rss?categorie=Java", true),
                new SourceEditoriale("flux-b", "Flux B", "https://blog.test/rss?categorie=java", true)));
    }

    @Test
    void uneSourceVideEstRefusee() {
        assertErreur(ValidateurSourcesEditoriales.erreurs(Arrays.asList((SourceEditoriale) null)), "source vide");
    }

    /** Une source vide dans le catalogue refuse le démarrage par le message prévu, pas par une NullPointerException. */
    @Test
    void uneSourceVideRefuseLeCatalogueAvecSonMotif() {
        List<SourceEditoriale> sources = Arrays.asList(BLOG, null);
        FicheInvalideException invalide = assertThrows(FicheInvalideException.class,
                () -> new CatalogueSujets(List.of(fiche("python", "blog-python")), Set.of(), PROFILS, ICONES, sources));
        assertTrue(invalide.getMessage().contains("source vide"), invalide.getMessage());
    }

    /** Une ressource dont le contenu est {@code null} est refusée comme vide, pas par une NullPointerException. */
    @Test
    void uneRessourceNulleEstRefusee() {
        FicheInvalideException invalide = assertThrows(FicheInvalideException.class, () -> SourceEditoriale.verifierLecture(null));
        assertTrue(invalide.getMessage().contains(SourceEditoriale.RESSOURCE + " : ressource vide"), invalide.getMessage());
    }

    /** Une source répétée dans une même fiche est signalée comme répétée, non comme désignée par plusieurs fiches. */
    @Test
    void uneSourceRepeteeDansUneFicheEstSignaleeCommeRepetee() {
        List<String> erreurs = ValidateurSourcesEditoriales.erreursDesignation(
                List.of(fiche("python", "blog-python", "blog-python")), Set.of("blog-python"));
        assertEquals(1, erreurs.size(), erreurs.toString());
        assertTrue(erreurs.get(0).contains("répétée"), erreurs.toString());
    }

    @Test
    void uneFicheNeDesigneQueDesSourcesDeclarees() {
        List<String> erreurs = ValidateurSourcesEditoriales.erreursDesignation(List.of(fiche("python", "inconnue")),
                Set.of("blog-python"));
        assertErreur(erreurs, "catalog/sujets/python.json", "criteres.sourcesEditoriales", "inconnue", "absente");
    }

    @Test
    void uneSourceNEstDesigneeQueParUneFiche() {
        List<String> erreurs = ValidateurSourcesEditoriales.erreursDesignation(
                List.of(fiche("python", "blog-python"), fiche("django", "blog-python")), Set.of("blog-python"));
        assertErreur(erreurs, "blog-python", "plusieurs fiches", "python, django");
    }

    @Test
    void uneSourceEditorialeSuffitCommeCritere() {
        assertEquals(List.of(), ValidateurSujets.erreurs(List.of(fiche("python", "blog-python")), PROFILS, ICONES));
    }

    /** SUJ-12-S7 : un catalogue de sources invalide, ou une désignation inconnue, empêche le démarrage. */
    @Test
    void suj12S7UnCatalogueInvalideEstRefuse() {
        List<FicheSujet> fiches = List.of(fiche("python", "blog-python"));
        FicheInvalideException inconnue = assertThrows(FicheInvalideException.class,
                () -> new CatalogueSujets(fiches, Set.of(), PROFILS, ICONES, List.of()));
        assertErreur(List.of(inconnue.getMessage()), "blog-python", "absente");
        FicheInvalideException invalide = assertThrows(FicheInvalideException.class, () -> new CatalogueSujets(fiches,
                Set.of(), PROFILS, ICONES, List.of(BLOG, new SourceEditoriale("autre", "", "ftp://autre.test", true))));
        assertErreur(List.of(invalide.getMessage()), "autre", "libelle");
    }

    @Test
    void seulesLesSourcesActivesDesigneesParUnSujetPublieSontSynchronisees() {
        SourceEditoriale orpheline = new SourceEditoriale("orpheline", "Orpheline", "https://orpheline.test/rss", true);
        SourceEditoriale kotlin = new SourceEditoriale("blog-kotlin", "Kotlin", "https://kotlin.test/rss", true);
        SourceEditoriale inactive = new SourceEditoriale("blog-vue", "Vue", "https://vue.test/rss", false);
        CatalogueSujets catalogue = new CatalogueSujets(List.of(fiche("python", "blog-python"), fiche("kotlin", "blog-kotlin"),
                fiche("vue-js", "blog-vue")), Set.of("kotlin"), PROFILS, ICONES, List.of(orpheline, kotlin, BLOG, inactive));
        assertEquals(List.of(new CatalogueSujets.SourceDesignee(BLOG, List.of("python"))), catalogue.sourcesEditoriales(),
                "ni source orpheline, ni sujet retiré, ni source inactive");
    }
}
