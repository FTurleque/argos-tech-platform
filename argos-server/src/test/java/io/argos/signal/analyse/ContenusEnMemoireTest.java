package io.argos.signal.analyse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.argos.ingestion.web.RecuperationRefusee;
import io.argos.testsupport.ContenusWebTenus;

/**
 * WEB-12, WEB-13 (INV-1, INV-3, INV-5 à INV-7) : places des contenus web tenus en mémoire, les places ouvertes aux
 * demandes et la place réservée à la collecte planifiée.
 */
class ContenusEnMemoireTest {

    private static final int CONTENUS_MAX = 3;
    private static final int PLACES_OUVERTES = CONTENUS_MAX - 1;
    private static final Duration ATTENTE_DE_PLACE = Duration.ofSeconds(20);
    /** Un refus sans attente se rend bien avant l'attente d'une place. */
    private static final Duration REFUS_IMMEDIAT = Duration.ofSeconds(2);

    private final List<ContenusWebTenus> tenus = new ArrayList<>();

    @AfterEach
    void rendre() throws Exception {
        for (ContenusWebTenus tenu : tenus) {
            tenu.close();
        }
    }

    private static ContenusEnMemoire contenus(int contenusMax, int analysesMax) {
        ContenusEnMemoire contenus = new ContenusEnMemoire();
        contenus.contenusMax = contenusMax;
        contenus.analysesMax = analysesMax;
        contenus.attenteMax = ATTENTE_DE_PLACE;
        contenus.initialiser();
        return contenus;
    }

    /** Refus immédiat d'un travail qui n'est pas commencé. */
    private static void assertRefuseAussitot(Supplier<Boolean> prise, AtomicBoolean commence) {
        long debut = System.nanoTime();
        AnalysesOccupees refus = assertThrows(AnalysesOccupees.class, prise::get);
        Duration duree = Duration.ofNanos(System.nanoTime() - debut);

        assertFalse(commence.get(), "travail non commencé");
        assertTrue(duree.compareTo(REFUS_IMMEDIAT) < 0, "refus sans attente : " + duree);
        assertEquals(ATTENTE_DE_PLACE.toSeconds(), refus.reessayerApresSecondes(), "délai de l'attente d'une place");
        assertTrue(refus.motifPublic().startsWith(AnalysesOccupees.CODE + " : "), refus.motifPublic());
    }

    /** INV-6 : les places ouvertes prises, une demande de plus n'occupe pas la place réservée restée libre. */
    @Test
    void demandeRefuseeAussitotAlorsQueLaPlaceReserveeEstLibre() throws Exception {
        ContenusEnMemoire contenus = contenus(CONTENUS_MAX, 1);
        tenus.add(ContenusWebTenus.tenir(contenus, PLACES_OUVERTES));
        AtomicBoolean commence = new AtomicBoolean();

        assertRefuseAussitot(() -> contenus.tenir("demande de plus", () -> commence.getAndSet(true)), commence);

        assertEquals("lu", contenus.tenirPourLaCollectePlanifiee("source échue", () -> "lu"), "place réservée libre");
    }

    /** INV-7 : la place réservée n'est tenue qu'une fois, sans prendre une place ouverte. */
    @Test
    void placeReserveeTenueUneSeuleFoisSansPrendreUnePlaceOuverte() throws Exception {
        ContenusEnMemoire contenus = contenus(CONTENUS_MAX, 1);
        tenus.add(ContenusWebTenus.tenirPlaceReservee(contenus));
        AtomicBoolean commence = new AtomicBoolean();

        assertRefuseAussitot(
                () -> contenus.tenirPourLaCollectePlanifiee("second passage", () -> commence.getAndSet(true)), commence);

        tenus.add(ContenusWebTenus.tenir(contenus, PLACES_OUVERTES));
    }

    static Stream<Arguments> issuesEnEchec() {
        Supplier<RuntimeException> refusDeRecuperation = () -> new RecuperationRefusee(
                RecuperationRefusee.Motif.CONTENU_TROP_VOLUMINEUX, "contenu simulé trop volumineux");
        Supplier<RuntimeException> sansPlace = () -> new AnalysesOccupees(ATTENTE_DE_PLACE);
        Supplier<RuntimeException> imprevue = () -> new IllegalArgumentException("erreur imprévue simulée");
        return Stream.of(Arguments.of(refusDeRecuperation), Arguments.of(sansPlace), Arguments.of(imprevue));
    }

    /** INV-3 : un contenu en échec rend sa place, ouverte ou réservée ; l'erreur remonte telle quelle. */
    @ParameterizedTest
    @MethodSource("issuesEnEchec")
    void placeRendueApresUnEchec(Supplier<RuntimeException> erreur) {
        ContenusEnMemoire contenus = contenus(2, 1);
        RuntimeException attendue = erreur.get();
        Supplier<String> echec = () -> {
            throw attendue;
        };

        assertSame(attendue, assertThrows(RuntimeException.class, () -> contenus.tenir("contenu en échec", echec)));
        assertSame(attendue, assertThrows(RuntimeException.class,
                () -> contenus.tenirPourLaCollectePlanifiee("contenu en échec", echec)));

        assertEquals("suivant", contenus.tenir("contenu suivant", () -> "suivant"));
        assertEquals("suivant", contenus.tenirPourLaCollectePlanifiee("contenu suivant", () -> "suivant"));
    }

    /** INV-3 : un contenu lu rend sa place. */
    @Test
    void placeRendueApresUnSucces() {
        ContenusEnMemoire contenus = contenus(2, 1);

        assertEquals("lu", contenus.tenir("contenu lu", () -> "lu"));
        assertEquals("lu", contenus.tenirPourLaCollectePlanifiee("contenu lu", () -> "lu"));

        assertEquals("suivant", contenus.tenir("contenu suivant", () -> "suivant"));
        assertEquals("suivant", contenus.tenirPourLaCollectePlanifiee("contenu suivant", () -> "suivant"));
    }

    /** INV-5 : la borne des contenus ne descend pas sous le nombre de places d'analyse. */
    @Test
    void demarrageRefuseSiLaBorneEstInferieureAuxPlacesDAnalyse() {
        IllegalArgumentException refus = assertThrows(IllegalArgumentException.class, () -> contenus(2, 3));

        assertTrue(refus.getMessage().contains("argos.veille-web.contenus-en-memoire-max"), refus.getMessage());
        assertEquals("borne égale", contenus(3, 3).tenir("contenu", () -> "borne égale"));
    }

    /** INV-5 : une seule place, réservée, n'en laisserait aucune aux demandes. */
    @Test
    void demarrageRefuseSansPlaceOuverteAuxDemandes() {
        IllegalArgumentException refus = assertThrows(IllegalArgumentException.class, () -> contenus(1, 1));

        assertTrue(refus.getMessage().contains("est inférieur à 2"), refus.getMessage());
    }
}
