package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import jakarta.enterprise.inject.Instance;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.catalog.media.CatalogueMedias;
import io.argos.catalog.media.FicheMedia;
import io.argos.catalog.univers.CatalogueUnivers;
import io.argos.catalog.univers.FicheUnivers;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Jdbc;

/**
 * ENT-22-S1 : un texte qui compte moins de 2 caractères une fois sans accents est refusé avant toute lecture. ENT-22-S2 : les
 * signes combinants non latins sont retirés comme des accents, le refus vaut donc aussi pour eux. La base, les catalogues et la
 * source externe sont des doublures qui notent chaque lecture : une recherche acceptée les interroge toutes, un refus aucune.
 */
class TexteChercheMinimalTest {

    private static final String BASE = "base";
    private static final String MEDIAS = "catalogue des médias";
    private static final String UNIVERS = "catalogue des univers";
    private static final String SOURCE_EXTERNE = "source externe";

    /** Type des sources injectées, nommé pour que le mandataire le porte sans conversion non vérifiée. */
    private interface SourcesBranchees extends Instance<RechercheExterne> {
    }

    private final List<String> lectures = new ArrayList<>();
    private final RechercheEntites recherche = new RechercheEntites();

    @BeforeEach
    void brancherLesDoublures() {
        recherche.jdbc = new Jdbc() {
            @Override
            public <T> List<T> lister(String sql, Liaison liaison, Lecture<T> lecture) {
                lectures.add(BASE);
                return List.of();
            }
        };
        recherche.medias = new CatalogueMedias(new ObjectMapper(), Optional.empty(), Optional.empty()) {
            @Override
            public List<FicheNommee<FicheMedia>> publiesNommees() {
                lectures.add(MEDIAS);
                return List.of();
            }
        };
        recherche.univers = new CatalogueUnivers(new ObjectMapper(), Optional.empty(), Optional.empty()) {
            @Override
            public List<FicheNommee<FicheUnivers>> publiesNommees() {
                lectures.add(UNIVERS);
                return List.of();
            }
        };
        recherche.sources = sources((texte, type) -> {
            lectures.add(SOURCE_EXTERNE);
            return List.of();
        });
    }

    /** Sources branchées réduites à celle-ci : la recherche ne fait que les parcourir. */
    private static SourcesBranchees sources(RechercheExterne source) {
        return SourcesBranchees.class.cast(Proxy.newProxyInstance(TexteChercheMinimalTest.class.getClassLoader(),
                new Class<?>[] {SourcesBranchees.class}, (mandataire, methode, arguments) -> {
                    if ("iterator".equals(methode.getName())) {
                        return List.of(source).iterator();
                    }
                    throw new UnsupportedOperationException(methode.getName());
                }));
    }

    private void refuseSansAucuneLecture(String texte) {
        DonneeInvalide refus = assertThrows(DonneeInvalide.class, () -> recherche.chercher(texte, null));

        assertEquals("q", refus.attribut());
        assertEquals(List.of(), lectures, "aucune base ni source n'est interrogée");
    }

    /** Preuve que les doublures notent bien les lectures : sans elle, l'absence de lecture d'un refus ne dirait rien. */
    private void uneRechercheAccepteeInterrogeTout() {
        recherche.chercher("alien", null);

        assertEquals(List.of(BASE, MEDIAS, UNIVERS, SOURCE_EXTERNE), lectures);
    }

    @Test
    void ent22S1UnTexteDeMoinsDeDeuxCaracteresHorsAccentsEstRefuse() {
        for (String texte : List.of("\u0301\u0301", " \u0302 ", "e\u0301")) {
            refuseSansAucuneLecture(texte);
        }

        uneRechercheAccepteeInterrogeTout();
    }

    @Test
    void ent22S2UnTexteDontLesSignesCombinantsNonLatinsSontRetiresEstRefuse() {
        for (String texte : List.of("\u0e31\u0e31", "\u0915\u093e")) {
            refuseSansAucuneLecture(texte);
        }

        uneRechercheAccepteeInterrogeTout();
    }
}
