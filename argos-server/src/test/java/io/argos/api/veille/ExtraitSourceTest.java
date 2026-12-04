package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Extrait en texte brut du texte d'une source (PRF-11-S4, PRF-11-S7). */
class ExtraitSourceTest {

    private static final int LONGUEUR = 400;

    @Test
    void texteAbsentOuVideSansExtrait() {
        assertNull(ExtraitSource.de(null, LONGUEUR));
        assertNull(ExtraitSource.de(" \n ", LONGUEUR));
        assertNull(ExtraitSource.de("<script>alert(1)</script>", LONGUEUR));
    }

    @Test
    void balisageMarkdownRetire() {
        String markdown = "### Impact\r\n\r\nUne **faille** ~~mineure~~ dans `lib` ([détails](https://exemple.org/a)).\r\n"
                + "> Voir <https://exemple.org/b>\r\n\r\n- premier point\r\n2. second point\r\n\r\nTitre\r\n---\r\n"
                + "```java\r\nfoo();\r\n```\r\n![schéma](https://exemple.org/c.png \"légende\")";

        assertEquals("Impact Une faille mineure dans lib (détails). Voir https://exemple.org/b premier point 2. second point"
                + " Titre foo(); schéma", ExtraitSource.de(markdown, LONGUEUR));
    }

    @Test
    void prf11S4BalisageEtScriptNonInterpretes() {
        String html = "<p>Texte <b>utile</b></p><script>alert('x')</script><style>p{}</style><img src=x onerror=alert(1)>";

        assertEquals("Texte utile", ExtraitSource.de(html, LONGUEUR));
    }

    @Test
    void codeCiteGardeCommeTexte() {
        assertEquals("La balise <script> de List<String> n'est pas échappée & s'exécute. <img onerror=x>",
                ExtraitSource.de("La balise `<script>` de `List<String>` n'est pas échappée & s'exécute.\n```\n<img onerror=x>\n```",
                        LONGUEUR));
    }

    @Test
    void prf11S7ExtraitCoupeEntreDeuxMotsALaLongueurMaximale() {
        String extrait = ExtraitSource.de("mot ".repeat(200), 22);

        assertEquals("mot mot mot mot mot…", extrait);
    }

    @Test
    void extraitSansEspaceCoupeSansSeparerUnCaractere() {
        String extrait = ExtraitSource.de("😀".repeat(30), 10);

        assertEquals("😀".repeat(9) + "…", extrait);
        assertTrue(extrait.codePointCount(0, extrait.length()) <= 10);
    }

    @Test
    void texteTresLongTraiteSurSonDebut() {
        assertEquals("a b…", ExtraitSource.de("a b " + "c".repeat(1_000_000), 6));
    }
}
