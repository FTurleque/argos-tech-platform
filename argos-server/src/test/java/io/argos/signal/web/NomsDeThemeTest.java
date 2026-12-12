package io.argos.signal.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import io.argos.commun.DonneeInvalide;

/** Noms de thème (WEB-08) et nom réservé « Sans thème » (PRF-13-S5), sans base ni conteneur. */
class NomsDeThemeTest {

    /** PRF-13-S5 : le nom réservé, demandé sans égard à la casse, désigne les actualités des sources sans thème. */
    @ParameterizedTest
    @ValueSource(strings = {"Sans thème", "sans thème", "SANS THÈME"})
    void nomReserveReconnuSansEgardALaCasse(String nom) {
        assertTrue(NomsDeTheme.estSansTheme(nom));
    }

    /**
     * PRF-13-S5 : un nom qui se confond à l'œil avec le nom réservé (casse, accent décomposé, blancs ou caractères de
     * largeur nulle) est refusé à une source.
     */
    @ParameterizedTest
    @ValueSource(strings = {"Sans thème", "sans thème", "SANS THÈME", "Sans thème", "Sans thème", "Sans  thème",
        "Sans​ thème", "​ Sans thème "})
    void nomSeConfondantAvecLeNomReserveRefuse(String nom) {
        DonneeInvalide refus = assertThrows(DonneeInvalide.class, () -> NomsDeTheme.valide(nom));
        assertEquals("DONNEE_INVALIDE", refus.code());
    }

    /**
     * PRF-13-S5 : à la lecture, un filtre qui se confond à l'œil avec le nom réservé (accent décomposé, espace insécable,
     * deux espaces, caractère de largeur nulle) désigne les actualités sans thème, comme à l'écriture où il est refusé.
     */
    @ParameterizedTest
    @ValueSource(strings = {"Sans the\u0300me", "Sans\u00a0th\u00e8me", "Sans  th\u00e8me", "Sans\u200b th\u00e8me",
        "\u200bSans th\u00e8me "})
    void formeConfondueDemandeeValantSansTheme(String nom) {
        assertTrue(NomsDeTheme.estSansTheme(nom));
    }

    /** Un nom voisin du nom réservé reste un thème libre. */
    @ParameterizedTest
    @ValueSource(strings = {"Sans thèmes", "Sansthème", "Sans​thème", "Sans thème précis", "Thème"})
    void nomVoisinAdmis(String nom) {
        assertFalse(NomsDeTheme.estSansTheme(nom));
        assertEquals(nom, NomsDeTheme.valide(nom));
    }

    /**
     * EMP-01-S2 : le thème des baromètres de l'emploi est refusé à une source en toute casse et sous toute forme qui se confond
     * avec lui ; un nom qui le contient est admis.
     */
    @ParameterizedTest
    @ValueSource(strings = {"Emploi", "emploi", " EMPLOI ", "Em\u200bploi", "\u200bEmploi", "EMPLOI\u00a0"})
    void themeEmploiReserveRefuse(String nom) {
        DonneeInvalide refus = assertThrows(DonneeInvalide.class, () -> NomsDeTheme.valide(nom));
        assertEquals("DONNEE_INVALIDE", refus.code());
        assertEquals("Emploi du temps", NomsDeTheme.valide("Emploi du temps"));
    }

    @Test
    void absenceDeThemeNiReserveeNiRefusee() {
        assertFalse(NomsDeTheme.estSansTheme(null));
        assertNull(NomsDeTheme.demande("​  "));
    }

    /** WEB-11 : un nom venu d'un flux est nettoyé (blancs, caractères de contrôle et de format), son balisage reste du texte. */
    @Test
    void nomVenuDUnFluxNettoye() {
        assertEquals(Optional.of("Intelligence artificielle"), NomsDeTheme.admis("\n\t Intelligence\r\n   artificielle \u00a0"));
        assertEquals(Optional.of("IA"), NomsDeTheme.admis("\u202eI\u200bA\u0085\u3164"));
        assertEquals(Optional.of("<b>IA</b>"), NomsDeTheme.admis("<b>IA</b>"));
        assertEquals(Optional.of("x".repeat(NomsDeTheme.LONGUEUR_MAX)), NomsDeTheme.admis("x".repeat(NomsDeTheme.LONGUEUR_MAX)));
    }

    /** WEB-11-S3 : un nom vide, sans dessin, trop long ou réservé (thèmes des entités suivies compris) est écarté sans erreur, jamais tronqué. */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" \u200b\u00a0", "\u0007", "12345678901234567890123456789012345678901", "Emploi", "EM\u200bPLOI",
        "\u0001Emploi", "Sans thème", "SANS  THE\u0300ME", "\u3164", "\u2800 \uffa0", "musique", "Cinéma  et séries"})
    void nomVenuDUnFluxEcarte(String nom) {
        assertEquals(Optional.empty(), NomsDeTheme.admis(nom));
    }
}
