package io.argos.catalog.sujet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import io.argos.catalog.FicheInvalideException;
import io.argos.catalog.profil.CatalogueProfils;
import io.argos.commun.DonneeInvalide;

/** Chargement des fiches réelles du catalogue et refus d'une fiche invalide (SUJ-01, SUJ-09, D1). */
class CatalogueSujetsTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final List<String> SUJETS_DE_DEPART = List.of("openjdk", "java", "python", "node-js", "kotlin",
            "spring-boot", "quarkus", "vue-js", "postgresql", "docker");

    private static List<String> configurees(String propriete) throws IOException {
        Properties proprietes = new Properties();
        try (InputStream flux = CatalogueSujetsTest.class.getClassLoader().getResourceAsStream("application.properties")) {
            proprietes.load(flux);
        }
        return List.of(proprietes.getProperty(propriete).split("\\s*,\\s*"));
    }

    private static CatalogueProfils profils() throws IOException {
        return new CatalogueProfils(MAPPER, configurees("argos.catalogue.profils.manifestes"), Optional.empty());
    }

    private static CatalogueSujets catalogueReel() throws IOException {
        return new CatalogueSujets(MAPPER, profils(), configurees("argos.catalogue.sujets.fiches"), Optional.empty());
    }

    /** SUJ-14-S1 : un texte sans lettre ni chiffre une fois sans accents est refusé, il ne retient pas tout le catalogue. */
    @Test
    void suj14S1UnTexteVideUneFoisSansAccentsEstRefuse() throws IOException {
        CatalogueSujets catalogue = catalogueReel();
        for (String texte : List.of("\u0301", " \u0302\u0302 ", "\u0e31")) {
            DonneeInvalide refus = assertThrows(DonneeInvalide.class, () -> catalogue.rechercher(null, texte));
            assertEquals("q", refus.attribut());
        }
        assertEquals(10, catalogue.rechercher(null, "  ").size());
        assertEquals(10, catalogue.rechercher(null, null).size());
        assertEquals(catalogue.rechercher(null, "e"), catalogue.rechercher(null, "\u00e9\u0301"));
    }

    /** SUJ-01-S1, SUJ-02-S1 : les dix fiches de départ se chargent, dans l'ordre de la configuration. */
    @Test
    void lesDixFichesDeDepartSeChargent() throws IOException {
        List<FicheSujet> publies = catalogueReel().publies();

        assertEquals(SUJETS_DE_DEPART, publies.stream().map(FicheSujet::identifiant).toList());
        assertTrue(publies.stream().allMatch(fiche -> "developpement".equals(fiche.categorie())));
        assertTrue(publies.stream().allMatch(fiche -> "developpeur".equals(fiche.profil())));
    }

    /** SUJ-01-S1 : la fiche openjdk regroupe les distributions du JDK par produit (SUJ-11). */
    @Test
    void laFicheOpenjdkRegroupeLesDistributionsDuJdk() throws IOException {
        FicheSujet openjdk = catalogueReel().publies().get(0);

        assertEquals("langage", openjdk.icone());
        assertTrue(openjdk.criteres().produitsCalendrier().containsAll(List.of("eclipse-temurin",
                "openjdk-builds-from-oracle")));
    }

    /**
     * `java`, `python` et `node-js` ne retiennent aucune technologie, dont le filtre désigne l'écosystème entier : ils
     * suivent leurs seuls produits du calendrier, et `java` partage `openjdk-builds-from-oracle` avec `openjdk`.
     */
    @Test
    void lesSujetsDeLangageNeRetiennentQueLeursProduitsDuCalendrier() throws IOException {
        Map<String, FicheSujet> parIdentifiant = catalogueReel().publies().stream()
                .collect(Collectors.toMap(FicheSujet::identifiant, Function.identity()));
        Map<String, List<String>> produitsAttendus = Map.of("java", List.of("openjdk-builds-from-oracle"),
                "python", List.of("python"), "node-js", List.of("nodejs"));

        produitsAttendus.forEach((identifiant, produits) -> {
            assertTrue(parIdentifiant.containsKey(identifiant), "sujet publié attendu : " + identifiant);
            CriteresSujet criteres = parIdentifiant.get(identifiant).criteres();
            assertEquals(List.of(), criteres.technologies(), identifiant);
            assertEquals(List.of(), criteres.paquets(), identifiant);
            assertEquals(List.of(), criteres.sources(), identifiant);
            assertEquals(produits, criteres.produitsCalendrier(), identifiant);
        });
    }

    /** SUJ-12 : seule la source éditoriale de {@code quarkus} est active ; celle de {@code python} reste inactive (Q-23). */
    @Test
    void seuleLaSourceEditorialeDeQuarkusEstDesignee() throws IOException {
        List<CatalogueSujets.SourceDesignee> designees = catalogueReel().sourcesEditoriales();
        assertEquals(List.of("quarkus-blog"), designees.stream().map(designee -> designee.source().identifiant()).toList());
        assertEquals(List.of("quarkus"), designees.get(0).sujets());
        assertEquals("https://quarkus.io/feed.xml", designees.get(0).source().adresse());
    }

    /** Le sujet `java` n'ajoute aucun produit à la synchronisation quotidienne : son produit est celui d'`openjdk`. */
    @Test
    void laFicheJavaNAjouteAucunProduitALaSynchronisation() throws IOException {
        CatalogueSujets complet = catalogueReel();
        CatalogueSujets sansJava = new CatalogueSujets(MAPPER, profils(), configurees("argos.catalogue.sujets.fiches"),
                Optional.of(Set.of("java")));

        assertEquals(sansJava.produitsCalendrier(), complet.produitsCalendrier());
    }

    /** Chaque fiche de départ porte un critère. */
    @Test
    void chaqueFicheDeDepartPorteAuMoinsUnCritere() throws IOException {
        for (FicheSujet fiche : catalogueReel().publies()) {
            CriteresSujet criteres = fiche.criteres();
            assertFalse(criteres.technologies().isEmpty() && criteres.paquets().isEmpty() && criteres.sources().isEmpty()
                    && criteres.produitsCalendrier().isEmpty(), fiche.identifiant());
        }
    }

    /** SUJ-09 : les exemples de chaque fiche du catalogue réel sont rejoués, y compris ceux d'une règle à venir. */
    @Test
    void lesExemplesDeChaqueFicheDuCatalogueReelSontRejoues() throws IOException {
        for (FicheSujet fiche : catalogueReel().publies()) {
            RegleSelection regle = fiche.regleSelection();
            if (regle == null) {
                continue;
            }
            regle.exemplesPertinents().forEach(exemple -> assertTrue(regle.retient(exemple.rubrique(), exemple.titre()),
                    fiche.identifiant() + " : " + exemple));
            regle.exemplesHorsSujet().forEach(exemple -> assertFalse(regle.retient(exemple.rubrique(), exemple.titre()),
                    fiche.identifiant() + " : " + exemple));
        }
    }

    /** SUJ-09 : le validateur ne signale aucune erreur sur les fiches du catalogue réel. */
    @Test
    void laValidationDuCatalogueReelNeSignaleRien() throws IOException {
        CatalogueSujets catalogue = catalogueReel();
        Set<String> profils = Set.of("developpeur");

        assertEquals(List.of(), ValidateurSujets.erreurs(catalogue.publies(), profils, IconesSujets.lire(MAPPER)));
    }

    /** SUJ-01-S3 : le démarrage échoue sur un profil absent du catalogue des profils. */
    @Test
    void uneFicheDontLeProfilEstAbsentDuCatalogueDesProfilsEmpecheLeChargement() throws IOException {
        CatalogueProfils sansDeveloppeur = new CatalogueProfils(MAPPER, List.of("expert-metier"), Optional.empty());

        FicheInvalideException refus = assertThrows(FicheInvalideException.class,
                () -> new CatalogueSujets(MAPPER, sansDeveloppeur, List.of("python"), Optional.empty()));

        assertTrue(refus.getMessage().contains("catalog/sujets/python.json"), refus.getMessage());
        assertTrue(refus.getMessage().contains("developpeur"), refus.getMessage());
    }

    @Test
    void uneFicheAbsenteOuDeNomDifferentEmpecheLeChargement() throws IOException {
        CatalogueProfils profils = profils();

        FicheInvalideException absente = assertThrows(FicheInvalideException.class,
                () -> new CatalogueSujets(MAPPER, profils, List.of("inexistant"), Optional.empty()));

        assertTrue(absente.getMessage().contains("catalog/sujets/inexistant.json"), absente.getMessage());
    }

    @Test
    void unSujetRetireNEstPlusPublie() throws IOException {
        CatalogueSujets catalogue = new CatalogueSujets(MAPPER, profils(), List.of("python", "kotlin"),
                Optional.of(Set.of("kotlin")));

        assertEquals(List.of("python"), catalogue.publies().stream().map(FicheSujet::identifiant).toList());
    }

    /** ABO-10, SUJ-08 : un sujet se résout par son identifiant ; un sujet retiré ou inconnu est absent. */
    @Test
    void unSujetSeResoutParSonIdentifiantSaufRetireOuInconnu() throws IOException {
        CatalogueSujets catalogue = new CatalogueSujets(MAPPER, profils(), List.of("python", "kotlin"),
                Optional.of(Set.of("kotlin")));

        assertEquals("Python", catalogue.trouver("python").orElseThrow().libelle());
        assertEquals(Optional.empty(), catalogue.trouver("kotlin"), "sujet retiré");
        assertEquals(Optional.empty(), catalogue.trouver("inexistant"));
        assertEquals(Optional.empty(), catalogue.trouver(null));
    }

    /** PRF-15-S3 : les produits du calendrier des sujets publiés, sans doublon, dans l'ordre alphabétique. */
    @Test
    void lesProduitsDuCalendrierDesSujetsPublies() throws IOException {
        CatalogueSujets catalogue = new CatalogueSujets(MAPPER, profils(), List.of("openjdk", "python", "kotlin"),
                Optional.of(Set.of("kotlin")));

        List<String> produits = catalogue.produitsCalendrier();

        assertTrue(produits.containsAll(List.of("eclipse-temurin", "openjdk-builds-from-oracle", "python")), produits.toString());
        assertEquals(produits.stream().sorted().distinct().toList(), produits);
        assertFalse(produits.contains("kotlin"), "sujet retiré : ses produits ne sont plus synchronisés");
    }

    /** WEB-11 : une source éditoriale inactive n'est pas collectée pour l'instance mais reste désignée par ses sujets. */
    @Test
    void sourceInactiveDesigneeSansEtreCollectee() {
        SourceEditoriale inactive = new SourceEditoriale("flux", "Éditeur, CC BY 4.0", "https://flux.test/feed.xml", false);
        CatalogueSujets catalogue = CataloguesDeTest.avecSources(List.of(CataloguesDeTest.fiche("python",
                new CriteresSujet(null, null, null, null, List.of("flux")), null)), Set.of(), List.of(inactive));

        assertEquals(List.of(), catalogue.sourcesEditoriales());
        assertEquals(List.of(new CatalogueSujets.SourceDesignee(inactive, List.of("python"))), catalogue.sourcesDesignees());
    }
}
