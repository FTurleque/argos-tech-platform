package io.argos.ingestion.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.rometools.rome.io.FeedException;
import com.sun.management.ThreadMXBean;

import io.argos.ingestion.web.RecuperationRefusee.Motif;

/** Lecture des flux et des pages (WEB-01, WEB-02, WEB-04) : texte brut, DOCTYPE refusé, aperçu. */
class LecteursTest {

    /** Sous la profondeur maximale de l'analyseur HTML (512). */
    private static final int NIVEAUX_IMBRIQUES = 500;
    private static final int MOTS = 50_000;
    private static final int PARAGRAPHES = 10_000;
    private static final long ALLOCATION_MAX = 64L * 1024 * 1024;
    /** Borne des éléments d'un flux soumis à l'analyse (R-19). */
    private static final int ELEMENTS_ANALYSES_MAX = 10_000;
    /** Éléments {@code <item/>} tenant dans 8 Mio. */
    private static final int ELEMENTS_VIDES = 1_198_000;
    /** Borne de l'imbrication d'un flux soumis à l'analyse (R-19). */
    private static final int PROFONDEUR_FLUX_MAX = 512;
    /** Niveaux {@code rss}, {@code channel} et {@code item}. */
    private static final int NIVEAUX_JUSQUA_L_ELEMENT = 3;
    /** Paires « Aa » ou « BB » d'un nom : de quoi distinguer {@link #CATEGORIES_EN_COLLISION} noms. */
    private static final int PAIRES_PAR_NOM = 12;
    private static final int CATEGORIES_EN_COLLISION = 4_000;

    private final LecteurFlux flux = new LecteurFlux();
    private final LecteurPage page = new LecteurPage();

    private static byte[] utf8(String texte) {
        return texte.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void premiersElementsCopiesSansRetenirLeResteDuFlux() {
        List<LecteurFlux.ElementFlux> elements = IntStream.range(0, 5)
                .mapToObj(rang -> new LecteurFlux.ElementFlux("g-" + rang, "Article " + rang, null, "", null)).toList();
        LecteurFlux.Flux fluxLu = new LecteurFlux.Flux("Blog", "Java", elements);

        LecteurFlux.Flux gardes = fluxLu.premiers(3);

        assertEquals(List.of("g-0", "g-1", "g-2"), gardes.elements().stream().map(LecteurFlux.ElementFlux::identifiant).toList());
        assertEquals("Blog", gardes.titre());
        assertEquals("Java", gardes.categorie());
        // List.copyOf rend une liste immuable propre telle quelle et copie une vue subList, qui retiendrait tout le flux.
        assertSame(gardes.elements(), List.copyOf(gardes.elements()));
        assertSame(fluxLu, fluxLu.premiers(5), "flux assez court rendu tel quel");
    }

    @Test
    void fluxAtomEtRssLusEnTexteBrut() {
        LecteurFlux.Flux atom = flux.lire(utf8("""
                <?xml version="1.0" encoding="utf-8"?>
                <feed xmlns="http://www.w3.org/2005/Atom"><title>Blog</title><id>urn:blog</id><updated>2026-11-10T10:00:00Z</updated>
                  <entry><title>Version 2.0</title><id>urn:a1</id><link href="https://blog.exemple.test/v2"/>
                    <updated>2026-11-10T10:00:00Z</updated>
                    <content type="html">&lt;p&gt;Nouveautés&lt;/p&gt;&lt;script&gt;alert(1)&lt;/script&gt;</content></entry>
                </feed>"""));
        assertEquals("Blog", atom.titre());
        assertEquals(1, atom.elements().size());
        LecteurFlux.ElementFlux element = atom.elements().get(0);
        assertEquals("https://blog.exemple.test/v2", element.lien());
        assertFalse(element.texte().contains("<"), "balises retirées");
        assertTrue(element.texte().contains("Nouveautés"));

        LecteurFlux.Flux rss = flux.lire(utf8("""
                <rss version="2.0"><channel><title>Notes</title><link>https://exemple.test</link><description>d</description>
                <item><title>Patch</title><link>javascript:alert(1)</link><guid>p-1</guid><description>Correctif</description></item>
                </channel></rss>"""));
        assertNull(rss.elements().get(0).lien(), "lien non http(s) écarté");
    }

    /**
     * Des entités doublement encodées sont décodées en texte : le champ stocké contient alors des
     * caractères de balisage en clair ({@code <script>}). Ce texte est une donnée, jamais du HTML :
     * l'IHM doit l'échapper à l'affichage (fiche {@code veille-rss-web}, WEB-04).
     */
    @Test
    void entitesDecodeesConserveesEnTexteBrutAEchapperALAffichage() {
        LecteurFlux.Flux atom = flux.lire(utf8("""
                <?xml version="1.0" encoding="utf-8"?>
                <feed xmlns="http://www.w3.org/2005/Atom"><title>Blog</title><id>urn:blog</id><updated>2026-11-10T10:00:00Z</updated>
                  <entry><title type="html">Alerte &amp;lt;img src=x onerror=alert(1)&amp;gt;</title><id>urn:a2</id>
                    <updated>2026-11-10T10:00:00Z</updated>
                    <content type="html">&amp;lt;script&amp;gt;alert(1)&amp;lt;/script&amp;gt;</content></entry>
                </feed>"""));
        LecteurFlux.ElementFlux element = atom.elements().get(0);
        assertEquals("<script>alert(1)</script>", element.texte());
        assertEquals("Alerte <img src=x onerror=alert(1)>", element.titre());
    }

    @Test
    void pageHtmlOuDoctypeRefusesCommeFlux() {
        assertEquals(Motif.FLUX_INVALIDE, assertThrows(RecuperationRefusee.class,
                () -> flux.lire(utf8("<html><body><p>Pas un flux</p></body></html>"))).motif());
        assertEquals(Motif.FLUX_INVALIDE, assertThrows(RecuperationRefusee.class,
                () -> flux.lire(utf8("""
                        <?xml version="1.0"?><!DOCTYPE rss [<!ENTITY x SYSTEM "file:///etc/passwd">]>
                        <rss version="2.0"><channel><title>&x;</title></channel></rss>"""))).motif());
    }

    /** La construction ROME refuse d'elle-même un DOCTYPE, sans compter sur la lecture qui la précède. */
    @Test
    void doctypeRefuseAussiParLaConstructionRome() {
        String document = """
                <?xml version="1.0"?><!DOCTYPE rss [<!ENTITY x SYSTEM "file:///etc/passwd">]>
                <rss version="2.0"><channel><title>&x;</title></channel></rss>""";

        assertThrows(FeedException.class, () -> FluxSansCategories.construire(new StringReader(document)));
    }

    /** WEB-03 : l'erreur d'analyse d'un flux ne porte au journal qu'une reprise bornée de ce que le serveur a écrit. */
    @Test
    void erreurDAnalyseDUnFluxTronquee() {
        List<byte[]> contenus = List.of(
                utf8("﻿<?xml version=\"1.0\" encoding=\"" + "z".repeat(3000) + "\"?><rss version=\"2.0\"/>"),
                utf8("<rss version=\"2.0\"><" + "z".repeat(900) + "></rss>"));
        for (byte[] contenu : contenus) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> flux.lire(contenu));
            assertEquals(Motif.FLUX_INVALIDE, refus.motif());
            ChaineDesCauses.assertRepriseBornee(refus);
        }
    }

    /** WEB-17-S1, WEB-17-S2, R-19 : un flux de plus de 10 000 éléments est refusé ; à 10 000, il est lu. */
    @Test
    void web17S1EtS2DixMilleElementsLusDixMilleUnRefuses() {
        assertEquals(ELEMENTS_ANALYSES_MAX, flux.lire(rssDe(ELEMENTS_ANALYSES_MAX)).elements().size());
        assertEquals(ELEMENTS_ANALYSES_MAX, flux.lire(atomDe(ELEMENTS_ANALYSES_MAX)).elements().size());
        for (byte[] contenu : List.of(rssDe(ELEMENTS_ANALYSES_MAX + 1), atomDe(ELEMENTS_ANALYSES_MAX + 1))) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> flux.lire(contenu));
            assertEquals("FLUX_TROP_LONG", refus.motif().name());
        }
    }

    /** R-19 : le refus précède la construction de l'arbre d'un flux de 8 Mio d'éléments vides. */
    @Test
    void fluxGeantRefuseSansConstruireSonArbre() {
        byte[] contenu = utf8("<rss version=\"2.0\"><channel>" + "<item/>".repeat(ELEMENTS_VIDES) + "</channel></rss>");
        ThreadMXBean fil = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long avant = fil.getCurrentThreadAllocatedBytes();

        assertThrows(RecuperationRefusee.class, () -> flux.lire(contenu));

        long alloue = fil.getCurrentThreadAllocatedBytes() - avant;
        assertTrue(alloue < ALLOCATION_MAX, "octets alloués : " + alloue);
    }

    /** WEB-18-S1, WEB-18-S2, R-19 : un flux imbriqué sur plus de 512 niveaux est refusé ; à 512, il est lu. */
    @Test
    void web18S1EtS2CinqCentDouzeNiveauxLusCinqCentTreizeRefuses() {
        assertEquals(1, flux.lire(rssImbrique(PROFONDEUR_FLUX_MAX)).elements().size());
        byte[] tropProfond = rssImbrique(PROFONDEUR_FLUX_MAX + 1);

        RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> flux.lire(tropProfond));

        assertEquals("FLUX_TROP_PROFOND", refus.motif().name());
    }

    /**
     * R-19 : le refus tombe au premier niveau de trop, sans lire la suite, donc avant la construction de l'arbre : un
     * document coupé à cet endroit est refusé pour sa profondeur.
     */
    @Test
    void fluxTropProfondRefuseSansLireLaSuite() {
        byte[] coupe = utf8("<rss version=\"2.0\"><channel>" + "<a>".repeat(PROFONDEUR_FLUX_MAX));

        RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> flux.lire(coupe));

        assertEquals("FLUX_TROP_PROFOND", refus.motif().name());
    }

    /** Flux RSS d'un élément dont le balisage le plus profond est au niveau {@code profondeur}, la racine au niveau 1. */
    private static byte[] rssImbrique(int profondeur) {
        int sousLElement = profondeur - NIVEAUX_JUSQUA_L_ELEMENT;
        return utf8("<rss version=\"2.0\"><channel><item><title>a</title>" + "<a>".repeat(sousLElement)
                + "</a>".repeat(sousLElement) + "</item></channel></rss>");
    }

    /**
     * R-19 : ROME range les catégories RSS dans un ensemble, et des noms de même {@code hashCode} rendent ce rangement
     * quadratique. Elles ne sont pas lues : leur coût reste celui du texte, sur un élément comme sur le canal.
     */
    @Test
    void categoriesEnCollisionIgnoreesALaLecture() {
        String categories = IntStream.range(0, CATEGORIES_EN_COLLISION)
                .mapToObj(rang -> "<category>" + nomEnCollision(rang) + "</category>").collect(Collectors.joining());
        List<byte[]> contenus = List.of(
                utf8("<rss version=\"2.0\"><channel><item><title>a</title>" + categories + "</item></channel></rss>"),
                utf8("<rss version=\"2.0\"><channel>" + categories + "<item><title>a</title></item></channel></rss>"));
        ThreadMXBean fil = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        for (byte[] contenu : contenus) {
            long avant = fil.getCurrentThreadAllocatedBytes();

            assertEquals(1, flux.lire(contenu).elements().size());

            long alloue = fil.getCurrentThreadAllocatedBytes() - avant;
            assertTrue(alloue < ALLOCATION_MAX, () -> "octets alloués : " + alloue);
        }
    }

    /** Les catégories ignorées, dont celles écrites en CDATA ou qui en imbriquent d'autres, ne changent rien au reste. */
    @Test
    void fluxACategoriesLuAvecSesAutresChamps() {
        LecteurFlux.Flux rss = flux.lire(utf8("""
                <rss version="2.0"><channel><category><![CDATA[Actualités]]></category><title>Notes</title>
                <item><category><![CDATA[Sécurité]]></category><title><![CDATA[Patch]]></title>
                  <category domain="d">Java<!-- note --><category>Imbriquée</category></category>
                  <link>https://exemple.test/p1</link><description>Correctif</description></item>
                </channel></rss>"""));
        LecteurFlux.Flux atom = flux.lire(utf8("""
                <feed xmlns="http://www.w3.org/2005/Atom"><title>Blog</title><category term="a"/>
                  <entry><category term="b" label="B"/><title>Version</title><id>urn:v</id><content>Texte</content></entry>
                </feed>"""));

        assertEquals("Notes", rss.titre());
        LecteurFlux.ElementFlux element = rss.elements().get(0);
        assertEquals("Patch", element.titre());
        assertEquals("https://exemple.test/p1", element.lien());
        assertEquals("Correctif", element.texte());
        assertEquals("Blog", atom.titre());
        assertEquals("Texte", atom.elements().get(0).texte());
    }

    /**
     * Les déclarations d'espaces de noms d'une catégorie écartée ne passent pas à l'élément suivant : sinon elles s'y
     * accumulent (R-19), et deux déclarations d'un même préfixe font refuser le flux.
     */
    @Test
    void espacesDeNomsDUneCategorieEcarteeNonReportes() {
        List<String> categories = List.of(
                "<category xmlns=\"urn:x\">c</category>",
                "<category xmlns=\"http://www.w3.org/2005/Atom\" term=\"c\"/>",
                "<x:category xmlns:x=\"urn:un\"/><x:category xmlns:x=\"urn:deux\"/>",
                "<category><sous xmlns=\"urn:x\"/></category>");
        for (String categorie : categories) {
            LecteurFlux.Flux fluxLu = flux.lire(utf8("<rss version=\"2.0\"><channel><title>t</title><item>" + categorie
                    + "<title>a</title><link>https://exemple.test/a</link></item></channel></rss>"));

            assertEquals("a", fluxLu.elements().get(0).titre(), categorie);
            assertEquals("https://exemple.test/a", fluxLu.elements().get(0).lien(), categorie);
        }
    }

    /** Un élément conservé garde ses propres déclarations, y compris après une catégorie écartée. */
    @Test
    void espacesDeNomsDUnElementConserveGardes() {
        LecteurFlux.Flux fluxLu = flux.lire(utf8("<rss version=\"2.0\"><channel><title>t</title><item><category xmlns:c=\"urn:c\"/>"
                + "<title>a</title><c:encoded xmlns:c=\"http://purl.org/rss/1.0/modules/content/\">Corps</c:encoded>"
                + "</item></channel></rss>"));

        assertEquals("Corps", fluxLu.elements().get(0).texte());
    }

    /** « Aa » et « BB » ont le même {@code hashCode}, donc aussi toutes leurs concaténations de même longueur. */
    private static String nomEnCollision(int rang) {
        return IntStream.range(0, PAIRES_PAR_NOM).mapToObj(bit -> (rang >> bit & 1) == 0 ? "Aa" : "BB")
                .collect(Collectors.joining());
    }

    /** Le comptage des éléments lit le document comme ROME : codage déclaré, texte avant le prologue, entités HTML. */
    @Test
    void fluxRepareOuEnCodageDeclareToujoursLu() {
        byte[] repare = utf8("\n  <?xml version=\"1.0\"?><rss version=\"2.0\"><channel><title>t</title>"
                + "<item><title>A&nbsp;B</title></item></channel></rss>");
        String enLatin = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?>"
                + "<rss version=\"2.0\"><channel><item><title>été</title></item></channel></rss>";
        byte[] latin = enLatin.getBytes(StandardCharsets.ISO_8859_1);

        assertEquals(1, flux.lire(repare).elements().size());
        assertEquals("été", flux.lire(latin).elements().get(0).titre());
    }

    private static byte[] rssDe(int elements) {
        return utf8("<rss version=\"2.0\"><channel><title>t</title><link>https://exemple.test</link><description>d</description>"
                + "<item><title>a</title></item>".repeat(elements) + "</channel></rss>");
    }

    private static byte[] atomDe(int elements) {
        return utf8("<feed xmlns=\"http://www.w3.org/2005/Atom\"><title>t</title><id>urn:t</id>"
                + "<entry><title>a</title></entry>".repeat(elements) + "</feed>");
    }

    @Test
    void pageLueParBlocsEtApercuDuChangement() {
        LecteurPage.Instantane avant = page.lire(utf8("<html><head><title>Notes</title><script>x()</script></head>"
                + "<body><h1>Notes de version</h1><p>Version 1.0</p></body></html>"), "text/html; charset=utf-8",
                "https://exemple.test/notes");
        LecteurPage.Instantane apres = page.lire(utf8("<html><body><h1>Notes de version</h1><p>Version 1.1 : correctifs</p>"
                + "<p>Version 1.0</p></body></html>"), "text/html", "https://exemple.test/notes");
        assertEquals("Notes", avant.titre());
        assertFalse(avant.texte().contains("x()"));
        assertNotEquals(avant.empreinte(), apres.empreinte());
        assertEquals("Ajouté : Version 1.1 : correctifs", LecteurPage.apercu(avant.texte(), apres.texte()));
        assertEquals(Motif.PAGE_INVALIDE, assertThrows(RecuperationRefusee.class,
                () -> page.lire(utf8("{}"), "application/json", "https://exemple.test/")).motif());
    }

    /**
     * R-12 : chaque bloc imbriqué répète le texte de ses descendants ; seuls les blocs nécessaires à l'instantané sont
     * extraits, quelle que soit la profondeur.
     */
    @Test
    void pageABlocsImbriquesLueSansCopierLeTexteAChaqueNiveau() {
        byte[] imbriquee = utf8("<html><body>" + "<blockquote>n ".repeat(NIVEAUX_IMBRIQUES) + "mot ".repeat(MOTS));
        ThreadMXBean fils = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long avant = fils.getCurrentThreadAllocatedBytes();
        LecteurPage.Instantane instantane = page.lire(imbriquee, "text/html", "https://exemple.test/");
        long alloues = fils.getCurrentThreadAllocatedBytes() - avant;

        assertEquals(LecteurPage.TEXTE_MAX, instantane.texte().length());
        assertTrue(instantane.texte().startsWith("n n n "));
        assertTrue(alloues < ALLOCATION_MAX, () -> "octets alloués par la lecture : " + alloues);
    }

    /** L'instantané d'une page longue est le début du texte de tous ses blocs distincts, dans l'ordre. */
    @Test
    void pageLongueTronqueeAuDebutDeSesBlocs() {
        List<String> paragraphes = IntStream.range(0, PARAGRAPHES).mapToObj(rang -> "Paragraphe " + rang).toList();
        String corps = paragraphes.stream().map(paragraphe -> "<p>" + paragraphe + "</p><p>" + paragraphe + "</p>")
                .collect(Collectors.joining());

        LecteurPage.Instantane instantane = page.lire(utf8("<html><body>" + corps), "text/html", "https://exemple.test/");

        assertEquals(String.join("\n", paragraphes).substring(0, LecteurPage.TEXTE_MAX), instantane.texte());
    }

    private static String categorieRss(String canal) {
        return flux(utf8("<rss version=\"2.0\" xmlns:media=\"http://search.yahoo.com/mrss/\"><channel><title>t</title>" + canal
                + "</channel></rss>"));
    }

    private static String flux(byte[] contenu) {
        return new LecteurFlux().lire(contenu).categorie();
    }

    /** WEB-11-S2 : la catégorie du flux est la première que déclare le canal RSS, avant ou après ses éléments. */
    @Test
    void web11S2CategorieDuCanalRssRelevee() {
        String article = "<item><category>Article</category><title>a</title></item>";
        assertEquals("Intelligence artificielle",
                categorieRss("<category>Intelligence artificielle</category><category>Autre</category>" + article));
        assertEquals("IA", categorieRss(article + "<category domain=\"d\"><![CDATA[IA]]></category>"));
        assertEquals("R&D", categorieRss("<category>R&amp;D</category>" + article));
        assertNull(categorieRss(article), "la catégorie d'un article n'est pas celle du flux");
        assertNull(categorieRss("<image><category>Image</category></image>" + article));
    }

    /** WEB-11-S2 : la catégorie d'un flux Atom est l'attribut {@code term} de sa première catégorie. */
    @Test
    void web11S2CategorieDuFluxAtomRelevee() {
        String entete = "<feed xmlns=\"http://www.w3.org/2005/Atom\"><title>t</title><id>urn:t</id>";
        String article = "<entry><category term=\"article\"/><title>a</title><id>urn:a</id></entry>";
        assertEquals("java", flux(utf8(entete + article + "<category term=\"java\" label=\"Java\"/></feed>")));
        assertNull(flux(utf8(entete + article + "</feed>")));
        assertEquals("", flux(utf8(entete + "<category label=\"Java\"/>" + article + "</feed>")));
    }

    /** WEB-11-S3, WEB-04 : une catégorie trop longue n'est pas relevée ; un balisage imbriqué n'est ni lu ni interprété. */
    @Test
    void web11S3CategorieHostileSansEffetSurLaLecture() {
        String article = "<item><title>a</title></item>";
        assertNull(categorieRss("<category>" + "x".repeat(FluxSansCategories.CATEGORIE_MAX + 1) + "</category>" + article));
        assertNull(categorieRss("<category>" + "x &amp; ".repeat(50_000) + "</category>" + article));
        assertEquals("IA", categorieRss("<category>I<script>alert(1)</script>A</category>" + article));
        assertEquals("<script>alert(1)</script>",
                categorieRss("<category>&lt;script&gt;alert(1)&lt;/script&gt;</category>" + article));
        assertNull(categorieRss("<media:category>Podcast</media:category>" + article), "autre espace de noms");
    }
}
