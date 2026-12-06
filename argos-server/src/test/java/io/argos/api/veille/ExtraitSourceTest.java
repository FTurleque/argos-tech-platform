package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.argos.signal.TexteSource;

/**
 * Extrait en texte brut du texte d'une source (PRF-11-S4, PRF-11-S7). Un texte d'avis est du Markdown (CommonMark) : sa
 * mise en forme devient du texte, son HTML reste écrit tel quel, sans être interprété.
 */
class ExtraitSourceTest {

    private static final int LONGUEUR = 400;

    /** Extrait d'un texte d'avis : texte réduit à l'enregistrement, puis coupé à la lecture. */
    private static Optional<String> extraire(String markdown, int longueurMax) {
        return ExtraitSource.extraireDuTexteReduit(TexteSource.reduire(markdown), longueurMax);
    }

    private static String extrait(String texte) {
        return extraire(texte, LONGUEUR).orElse(null);
    }

    @Test
    void texteAbsentOuVideSansExtrait() {
        assertEquals(Optional.empty(), extraire(null, LONGUEUR));
        assertEquals(Optional.empty(), extraire(" \n ", LONGUEUR));
        assertEquals(Optional.empty(), extraire("---", LONGUEUR));
    }

    @Test
    void balisageMarkdownRetire() {
        String markdown = "### Impact\r\n\r\nUne **faille** *mineure* dans `lib` ([détails](https://exemple.org/a)).\r\n"
                + "> Voir <https://exemple.org/b>\r\n\r\n- premier point\r\n\r\n2. second point\r\n\r\nTitre\r\n---\r\n"
                + "```java\r\nfoo();\r\n```\r\n![schéma](https://exemple.org/c.png \"légende\")";

        assertEquals("Impact Une faille mineure dans lib (détails). Voir https://exemple.org/b premier point 2. second point"
                + " Titre foo(); schéma", extrait(markdown));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<p>Texte <b>utile</b></p><script>alert('x')</script><!-- note --><style>p{}</style><img src=x onerror=alert(1)>",
            "<pre><code>if a &lt; b &amp;&amp; List<String></code></pre>",
            "<pre>echo `id` > /tmp/x</pre>",
            "<p>Payload: <code>${`rm -rf /`}</code></p>",
            "a<br>b",
            "A crafted length above 2<sup>31</sup> bytes overflows; limit is 10<sup>6</sup>.",
            "The <code> element is affected. Use <code>foo</code> instead.",
            "Injecting <a href=\"> breaks out of the attribute. Upgrade to 2.0, then close </a>.",
            "An attacker can use the payload \"><img src=x onerror=alert(1)> to execute code.",
            "Submitting \"><script>alert(document.cookie)</script> as the name executes code.",
            "Strings containing <p> or </p> are not escaped.",
            "The sanitizer allows <br>, even in strict mode.",
            "<img> attributes are not sanitized.",
            "<style> and </style> tags are not sanitized."})
    void prf11S4HtmlJamaisInterpreteNiEfface(String source) {
        assertEquals(source, extrait(source));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "The expression obj[method](args) allows remote code execution.",
            "Calling handlers[0]() crashes.",
            "Prototype pollution through __proto__ and __init__ keys.",
            "All versions are ~~not~~ affected.",
            "[CRITICAL]: RCE"})
    void faitsEcritsSansMiseEnFormeGardes(String source) {
        assertEquals(source, extrait(source));
    }

    @Test
    void mentionEnDebutDeLigneSansEffacerLaSuite() {
        assertEquals("<script> injection Versions before 2.0 are affected. The string </script> is not escaped.", extrait(
                "## <script> injection\n\nVersions before 2.0 are affected.\n\nThe string </script> is not escaped."));
    }

    @Test
    void liensEtReferencesWebReduitsALeurTexte() {
        assertEquals("Voir le correctif.", extrait("Voir [le correctif][1].\n\n[1]: https://exemple.org/a"));
        assertEquals(">= 2.0.0 touché", extrait(">= 2.0.0 touché"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"> ", "- ", "*a **a ", "[", "![", "1. "})
    void imbricationProfondeSansDebordement(String motif) {
        assertTrue(extraire(motif.repeat(6_000) + "fin", LONGUEUR).isPresent(), motif);
    }

    @Test
    void codeCiteGardeCommeTexte() {
        assertEquals("La balise <script> de List<String> n'est pas échappée & s'exécute. <img onerror=x>",
                extrait("La balise `<script>` de `List<String>` n'est pas échappée & s'exécute.\n```\n<img onerror=x>\n```"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '"', value = {
            "Le motif `**/*.js` et `2**32` # Le motif **/*.js et 2**32",
            "Le filtre `/admin/**` est contourné # Le filtre /admin/** est contourné",
            "Appel `foo(**kwargs)` puis `handlers[name](data)` # Appel foo(**kwargs) puis handlers[name](data)",
            "XSS via ``<script>`` tags. Upgrade now. # XSS via <script> tags. Upgrade now.",
            "Voir [`foo`](https://exemple.org/a). # Voir foo.",
            "Motif src/**/*.js hors code # Motif src/**/*.js hors code",
            "Les calculs 10**8 et 2**3 # Les calculs 10**8 et 2**3",
            "Le tampon fait 2**32 octets # Le tampon fait 2**32 octets"})
    void codeEtMotifsGardesALIdentique(String source, String attendu) {
        assertEquals(attendu, extrait(source));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '"', value = {
            "An attacker injects <script> tags. Upgrade to 2.0. # An attacker injects <script> tags. Upgrade to 2.0.",
            "Les versions a<b ou List<String> sont touchées # Les versions a<b ou List<String> sont touchées",
            "Upgrade to <version>. # Upgrade to <version>.",
            "Adresse ?a=1&copy=2 # Adresse ?a=1&copy=2",
            ">= 4.0.0, < 4.17.21 # >= 4.0.0, < 4.17.21"})
    void texteQuiNEstPasDuBalisageGarde(String source, String attendu) {
        assertEquals(attendu, extrait(source));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '"', value = {
            "Strings containing <script> or </script> are not escaped. # Strings containing <script> or </script> are not escaped.",
            "Les balises <style> et </style> sont acceptées. # Les balises <style> et </style> sont acceptées.",
            "The payload <script>alert(1)</script> executes. # The payload <script>alert(1)</script> executes.",
            "The sanitizer mishandles <!-- and --> sequences. # The sanitizer mishandles <!-- and --> sequences.",
            "Atom<P> and MPMCScheduler<A> lack bounds. # Atom<P> and MPMCScheduler<A> lack bounds.",
            "Vec<S>, Option<B> and Class<I> # Vec<S>, Option<B> and Class<I>",
            "Overflow when i<b and len>0. # Overflow when i<b and len>0.",
            "XSS through the <a href> attribute and <img> or <table> elements. # "
                    + "XSS through the <a href> attribute and <img> or <table> elements.",
            "The <br> tag is kept. # The <br> tag is kept."})
    void balisageMentionneDansUnePhraseGarde(String source, String attendu) {
        assertEquals(attendu, extrait(source));
    }

    @Test
    void mentionDUnCommentaireSansEffacerLaSuite() {
        String source = "Comments starting with <!-- are not filtered.\n\n## Impact\n\nVersions before 2.0 allow RCE."
                + "\n\nFlow: client --> server";

        assertEquals("Comments starting with <!-- are not filtered. Impact Versions before 2.0 allow RCE. Flow: client --> server",
                extrait(source));
    }

    @Test
    void comparaisonEnDebutDeLigneEtTexteDUneBarriereGardes() {
        assertEquals("Affected: > 2.0.0, < 2.5.0", extrait("Affected:\n> 2.0.0, < 2.5.0"));
        assertEquals("npm install lodash@4.17.21 then restart",
                extrait("``` npm install lodash@4.17.21\n\nthen restart"));
        assertEquals("lodash@4.17.21", extrait("``` lodash@4.17.21"));
    }

    @Test
    void retourALaLigneSansCollerLesMots() {
        assertEquals("The affected version is 2.0.1 and later.", extrait("The affected version is\n2.0.1 and later."));
        assertEquals("Do not upgrade.", extrait("Do\r\nnot upgrade."));
        assertEquals("Fixed in 1.2 and 1.3 or 1.4", extrait("Fixed in 1.2  \nand 1.3\\\nor 1.4"));
        assertEquals("Impact Users of lib before 4.0 are affected.",
                extrait("**Impact**\nUsers of lib\rbefore 4.0 are affected."));
        assertEquals("handlers from <img> tags", extrait("handlers from\n<img> tags"));
    }

    @Test
    void chaqueComparaisonCiteeGardeSonChevron() {
        assertEquals("Affected versions: > 1.0.0, < 1.5 > 2.0.0, < 2.5 >= 3 > v4",
                extrait("Affected versions:\n> 1.0.0, < 1.5\n> 2.0.0, < 2.5\n>= 3\n>\n> v4"));
        assertEquals("1. in quote 2. nested 3) three", extrait("> 1. in quote\n> 2. nested\n\n> 3) three"));
    }

    @Test
    void renvoiNumeroteSepareDuNombreQuiLePrecede() {
        assertEquals("Affects versions before 2.0[1].",
                extrait("Affects versions before 2.0[1].\n\n[1]: https://exemple.org/avis"));
        assertEquals("The limit is 1000[1] bytes, see [42].",
                extrait("The limit is 1000[1] bytes, see [42](https://exemple.org/42).\n\n[1]: https://exemple.org/a"));
    }

    @Test
    void blocsDeCodeIndentesGardes() {
        assertEquals("Exemple : <script>alert(1)</script> Fin.",
                extrait("Exemple :\n\n    <script>alert(1)</script>\n\nFin."));
        assertEquals("1. Run <b>x</b> 2. Observe.",
                extrait("1. Run\n\n    ```html\n    <b>x</b>\n    ```\n\n2. Observe."));
    }

    @Test
    void codeEnLigneSurDeuxLignesGarde() {
        assertEquals("Le code <b> x </b> est cité.", extrait("Le code `<b>\nx </b>` est cité."));
    }

    @Test
    void accentsGravesEnDebutDeLigneSansOuvrirDeBloc() {
        assertEquals("foo() is vulnerable. <p>Upgrade <b>now</b>.</p>",
                extrait("```foo()``` is vulnerable.\n<p>Upgrade <b>now</b>.</p>"));
    }

    @Test
    void prf11S7ExtraitCoupeEntreDeuxMotsALaLongueurMaximale() {
        assertEquals(Optional.of("mot mot mot mot mot…"), extraire("mot ".repeat(200), 22));
    }

    @Test
    void extraitSansEspaceCoupeSansSeparerUnCaractere() {
        String extrait = extraire("😀".repeat(30), 10).orElseThrow();

        assertEquals("😀".repeat(9) + "…", extrait);
        assertTrue(extrait.codePointCount(0, extrait.length()) <= 10);
    }

    @Test
    void texteTresLongTraiteSurSonDebut() {
        assertEquals(Optional.of("a b…"), extraire("a b " + "c".repeat(1_000_000), 6));
    }

    @Test
    void texteDontSeulLeDebutEstLuSignaleCommeCoupe() {
        assertEquals("mot…", extrait("mot" + " ".repeat(30_000) + "fin"));
    }

    @Test
    void texteHostileTraiteSansDebordement() {
        for (String motif : new String[] {"**a ", "~~a ", "<script>", "<!--", "`a ", "<b ", "[a](", "&"}) {
            assertTrue(extraire(motif.repeat(5_000), LONGUEUR).isPresent(), motif);
        }
    }

    @Test
    void texteBrutGardeToutSonContenu() {
        String texte = "Article 1 : a<b et **x** `y`\n- tiret &amp;\n> cité";

        assertEquals(Optional.of("Article 1 : a<b et **x** `y` - tiret &amp; > cité"),
                ExtraitSource.extraireDuTexteBrut(texte, LONGUEUR));
        assertEquals(Optional.empty(), ExtraitSource.extraireDuTexteBrut(" \n ", LONGUEUR));
    }

    /**
     * INV-4 : couper le texte réduit stocké, suspension comprise, donne pour toute longueur d'extrait le même résultat que
     * couper le résultat de l'analyse en signalant un texte lu en partie ({@link #coupeDuTexteAnalyse}).
     */
    @Test
    void inv4TexteReduitStockeCoupeCommeLeTexteAnalyse() {
        String[] analyses = {"", "a", "mot", "deux mots", "mot ".repeat(120).strip(), "😀".repeat(40), "a b c",
                "x".repeat(500), "Une faille dans lib. Mettre à jour en 2.0."};
        for (String analyse : analyses) {
            for (boolean debutSeul : new boolean[] {false, true}) {
                String stocke = debutSeul && !analyse.isEmpty() ? analyse + TexteSource.SUSPENSION : analyse;
                for (int longueur = 1; longueur <= analyse.length() + 3; longueur++) {
                    assertEquals(coupeDuTexteAnalyse(analyse, longueur, debutSeul),
                            ExtraitSource.extraireDuTexteReduit(stocke, longueur),
                            "« " + analyse + " », lu en partie : " + debutSeul + ", longueur " + longueur);
                }
            }
        }
    }

    /**
     * Lecture bornée (PRF-07-S4) : couper le début d'un texte réduit, long de la longueur de l'extrait plus un caractère,
     * donne le même extrait que couper le texte réduit entier.
     */
    @Test
    void extraitDuDebutDuTexteReduitEgalALExtraitDuTexteEntier() {
        String[] reduits = {"a", "mot", "deux mots", "mot ".repeat(120).strip(), "😀".repeat(40), "x".repeat(500),
                "Une faille dans lib. Mettre à jour en 2.0." + TexteSource.SUSPENSION, "mot ".repeat(200) + TexteSource.SUSPENSION};
        for (String reduit : reduits) {
            for (int longueur = 1; longueur <= reduit.length() + 3; longueur++) {
                assertEquals(ExtraitSource.extraireDuTexteReduit(reduit, longueur),
                        ExtraitSource.extraireDuTexteReduit(TexteSource.debut(reduit, longueur + 1), longueur),
                        "« " + reduit + " », longueur " + longueur);
            }
        }
    }

    /** INV-4 : le texte réduit d'un avis plus long que l'entrée analysée se termine par la suspension. */
    @Test
    void inv4TexteLuEnPartieTermineParLaSuspension() {
        String markdown = "**Impact** " + "mot ".repeat(TexteSource.ENTREE_MAX);

        String reduit = TexteSource.reduire(markdown);
        assertTrue(reduit.startsWith("Impact mot mot ") && reduit.endsWith(TexteSource.SUSPENSION), reduit.substring(0, 20));
        assertEquals(Optional.of("Impact mot…"), extraire(markdown, 12));
        assertEquals("", TexteSource.reduire("---" + " ".repeat(TexteSource.ENTREE_MAX) + "fin"),
                "aucun texte lisible dans le début lu : ni texte ni suspension");
    }

    /** Coupe du texte issu de l'analyse, la suspension signalant aussi un texte lu en partie : calcul de référence. */
    private static Optional<String> coupeDuTexteAnalyse(String texte, int longueurMax, boolean debutSeul) {
        if (texte.isEmpty()) {
            return Optional.empty();
        }
        if (texte.codePointCount(0, texte.length()) <= longueurMax - (debutSeul ? 1 : 0)) {
            return Optional.of(debutSeul ? texte + TexteSource.SUSPENSION : texte);
        }
        String debut = TexteSource.debut(texte, longueurMax - 1);
        int espace = debut.lastIndexOf(' ');
        String garde = texte.charAt(debut.length()) == ' ' || espace < 1 ? debut : debut.substring(0, espace);
        return Optional.of(garde.stripTrailing() + TexteSource.SUSPENSION);
    }
}
