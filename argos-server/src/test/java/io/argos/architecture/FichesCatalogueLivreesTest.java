package io.argos.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * Fiches de catalogue livrées avec l'artefact : l'artefact empaqueté tourne sous le profil {@code test} sans les
 * ressources de test. Une fiche déclarée sous un profil ({@code %test.argos.catalogue.<catalogue>.fiches}) est donc
 * introuvable au démarrage du jar. Les fiches de test se déclarent par un profil de test Quarkus, et chaque fiche
 * déclarée dans la configuration principale existe dans {@code src/main/resources/catalog/<catalogue>/}.
 */
class FichesCatalogueLivreesTest {

    private static final Path MODULE = Path.of("");
    private static final Path CONFIGURATION = MODULE.resolve("src/main/resources/application.properties");
    private static final Path CATALOGUE = MODULE.resolve("src/main/resources/catalog");
    private static final Pattern DECLARATION = Pattern.compile(
            "^(%[A-Za-z-]+\\.)?argos\\.catalogue\\.([a-z-]+)\\.fiches=(.*)$");

    private static List<Matcher> declarations() throws IOException {
        List<Matcher> declarations = new ArrayList<>();
        for (String ligne : Files.readAllLines(CONFIGURATION, StandardCharsets.UTF_8)) {
            Matcher declaration = DECLARATION.matcher(ligne.strip());
            if (declaration.matches()) {
                declarations.add(declaration);
            }
        }
        return declarations;
    }

    @Test
    void aucuneFicheDeCatalogueNEstDeclareeSousUnProfil() throws IOException {
        List<String> sousProfil = declarations().stream()
                .filter(declaration -> declaration.group(1) != null)
                .map(Matcher::group)
                .toList();

        assertEquals(List.of(), sousProfil,
                "fiches déclarées sous un profil : l'artefact empaqueté ne les trouve pas (profil de test Quarkus attendu)");
    }

    @Test
    void chaqueFicheDeclareeExisteDansLesRessourcesPrincipales() throws IOException {
        List<String> absentes = new ArrayList<>();
        for (Matcher declaration : declarations()) {
            for (String identifiant : declaration.group(3).split(",")) {
                String fiche = identifiant.strip();
                if (!fiche.isEmpty() && !Files.exists(CATALOGUE.resolve(declaration.group(2)).resolve(fiche + ".json"))) {
                    absentes.add("catalog/" + declaration.group(2) + "/" + fiche + ".json");
                }
            }
        }

        assertEquals(List.of(), absentes, "fiches déclarées sans fichier dans src/main/resources");
    }
}
