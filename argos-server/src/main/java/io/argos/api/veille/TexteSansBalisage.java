package io.argos.api.veille;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.commonmark.node.Block;
import org.commonmark.node.Code;
import org.commonmark.node.Delimited;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.LinkReferenceDefinition;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.SourceSpan;
import org.commonmark.node.Text;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;

/**
 * Réduit à du texte le Markdown (CommonMark) d'un avis. La mise en forme (titres, emphase, listes à puces, liens web)
 * devient du texte ; le code et le HTML restent écrits tels quels. Un fait ne doit pas être altéré : quand un signe peut
 * porter du sens, il est gardé (lien dont la cible n'est pas une adresse web, renvoi numéroté, identifiant entre
 * soulignés, astérisques au milieu d'un mot, comparaison de versions en tête de ligne, numéro d'une liste).
 */
final class TexteSansBalisage {

    private static final Parser ANALYSEUR =
            Parser.builder().includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES).build();
    private static final Pattern ADRESSE_WEB = Pattern.compile("(?i)https?://.*+");
    private static final Pattern NUMERO_DE_LISTE = Pattern.compile("^\\s*+(\\d++[.)])");
    /** Après un chevron, un signe égal ou un numéro de version : une comparaison, pas une citation. */
    private static final Pattern SUITE_DE_COMPARAISON = Pattern.compile("=|v?+\\d");
    private static final Pattern NOMBRE = Pattern.compile("\\d++");
    private static final Pattern BLANCS = Pattern.compile("\\s++");
    private static final String SEPARATION = " ";

    /** Ce qu'un nœud écrit avant et après ses enfants, et s'ils sont parcourus. */
    private record Rendu(String avant, boolean avecEnfants, String apres) {

        static Rendu feuille(String texte, String apres) {
            return new Rendu(texte, false, apres);
        }

        static Rendu enveloppe(String avant, String apres) {
            return new Rendu(avant, true, apres);
        }
    }

    /** Travail restant : un nœud à rendre, ou un texte à écrire une fois ses enfants rendus. */
    private record Etape(Node noeud, String texte) {
    }

    private final String source;

    private TexteSansBalisage(String source) {
        this.source = source;
    }

    static String reduire(String texte) {
        String lignes = String.join("\n", texte.split("\\R"));
        String rendu = new TexteSansBalisage(lignes).ecrire(ANALYSEUR.parse(lignes));
        return BLANCS.matcher(rendu).replaceAll(SEPARATION).strip();
    }

    /** Parcours sans récursion : la profondeur d'imbrication est celle que choisit l'auteur du texte. */
    private String ecrire(Node racine) {
        StringBuilder sortie = new StringBuilder();
        Deque<Etape> aFaire = new ArrayDeque<>();
        aFaire.push(new Etape(racine, null));
        while (!aFaire.isEmpty()) {
            Etape etape = aFaire.pop();
            if (etape.noeud() == null) {
                sortie.append(etape.texte());
                continue;
            }
            Rendu rendu = rendre(etape.noeud());
            sortie.append(rendu.avant());
            aFaire.push(new Etape(null, rendu.apres()));
            if (rendu.avecEnfants()) {
                empilerEnfants(etape.noeud(), aFaire);
            }
        }
        return sortie.toString();
    }

    private static void empilerEnfants(Node parent, Deque<Etape> aFaire) {
        for (Node enfant = parent.getLastChild(); enfant != null; enfant = enfant.getPrevious()) {
            aFaire.push(new Etape(enfant, null));
        }
    }

    private Rendu rendre(Node noeud) {
        if (noeud instanceof Text texte) {
            return Rendu.feuille(chevron(texte) + texte.getLiteral(), "");
        }
        if (noeud instanceof SoftLineBreak || noeud instanceof HardLineBreak) {
            return Rendu.feuille(SEPARATION, "");
        }
        if (noeud instanceof Code code) {
            return Rendu.feuille(code.getLiteral(), "");
        }
        if (noeud instanceof HtmlInline html) {
            return Rendu.feuille(html.getLiteral(), "");
        }
        if (noeud instanceof HtmlBlock html) {
            return Rendu.feuille(html.getLiteral(), SEPARATION);
        }
        if (noeud instanceof IndentedCodeBlock code) {
            return Rendu.feuille(code.getLiteral(), SEPARATION);
        }
        if (noeud instanceof FencedCodeBlock code) {
            return Rendu.feuille(contenu(code), SEPARATION);
        }
        return rendreMiseEnForme(noeud);
    }

    private Rendu rendreMiseEnForme(Node noeud) {
        if (noeud instanceof Link lien) {
            return lien(lien, lien.getDestination());
        }
        if (noeud instanceof Image image) {
            return lien(image, image.getDestination());
        }
        if (noeud instanceof LinkReferenceDefinition reference) {
            return reference(reference);
        }
        if (noeud instanceof ListItem element) {
            return element(element);
        }
        if (noeud instanceof Delimited emphase) {
            return emphase(noeud, emphase.getOpeningDelimiter());
        }
        return Rendu.enveloppe("", noeud instanceof Block ? SEPARATION : "");
    }

    /** Le mot qui suit la barrière nomme un langage ; une phrase, ou une barrière sans contenu, est gardée. */
    private static String contenu(FencedCodeBlock code) {
        String suite = code.getInfo() == null ? "" : code.getInfo().strip();
        boolean aGarder = suite.chars().anyMatch(Character::isWhitespace) || code.getLiteral().isBlank();
        return aGarder ? suite + SEPARATION + code.getLiteral() : code.getLiteral();
    }

    private Rendu lien(Node noeud, String cible) {
        if (!ADRESSE_WEB.matcher(cible).matches()) {
            return Rendu.feuille(recopie(noeud), "");
        }
        return estUnRenvoi(noeud) ? Rendu.enveloppe("[", "]") : Rendu.enveloppe("", "");
    }

    /** Un lien dont le texte est un nombre garde ses crochets, faute de quoi il se lirait avec ce qui le précède. */
    private static boolean estUnRenvoi(Node lien) {
        return lien.getFirstChild() instanceof Text texte && texte.getNext() == null
                && NOMBRE.matcher(texte.getLiteral()).matches();
    }

    private Rendu reference(LinkReferenceDefinition reference) {
        return ADRESSE_WEB.matcher(reference.getDestination()).matches()
                ? Rendu.feuille("", "")
                : Rendu.feuille(recopie(reference), SEPARATION);
    }

    private Rendu element(ListItem element) {
        if (!(element.getParent() instanceof OrderedList)) {
            return Rendu.enveloppe("", SEPARATION);
        }
        Matcher numero = NUMERO_DE_LISTE.matcher(recopie(element));
        return Rendu.enveloppe(numero.find() ? numero.group(1) + SEPARATION : "", SEPARATION);
    }

    /** Chevron d'une comparaison de versions en tête de ligne, que la norme lit comme une marque de citation. */
    private String chevron(Text texte) {
        if (texte.getSourceSpans().isEmpty() || !SUITE_DE_COMPARAISON.matcher(texte.getLiteral()).lookingAt()) {
            return "";
        }
        int debut = texte.getSourceSpans().get(0).getInputIndex();
        if (!suitUneMarqueDeCitation(debut)) {
            return "";
        }
        return source.charAt(debut - 1) == '>' ? ">" : "> ";
    }

    /** Vrai si seuls des chevrons et des blancs, dont au moins un chevron, séparent la position du début de sa ligne. */
    private boolean suitUneMarqueDeCitation(int position) {
        boolean chevronVu = false;
        int avant = position - 1;
        while (avant >= 0 && "> \t".indexOf(source.charAt(avant)) >= 0) {
            chevronVu |= source.charAt(avant) == '>';
            avant--;
        }
        return chevronVu && (avant < 0 || source.charAt(avant) == '\n');
    }

    /** Un souligné appartient à un identifiant ; des signes au milieu d'un mot ou d'un nombre sont un calcul. */
    private Rendu emphase(Node noeud, String delimiteur) {
        List<SourceSpan> positions = noeud.getSourceSpans();
        SourceSpan derniere = positions.get(positions.size() - 1);
        boolean porteUnSens = delimiteur.startsWith("_")
                || estDUnMot(positions.get(0).getInputIndex() - 1)
                || estDUnMot(derniere.getInputIndex() + derniere.getLength());
        return porteUnSens ? Rendu.enveloppe(delimiteur, delimiteur) : Rendu.enveloppe("", "");
    }

    private boolean estDUnMot(int position) {
        return position >= 0 && position < source.length() && Character.isLetterOrDigit(source.charAt(position));
    }

    /** Texte de la source dont le nœud est issu. */
    private String recopie(Node noeud) {
        return noeud.getSourceSpans().stream()
                .map(position -> source.substring(position.getInputIndex(), position.getInputIndex() + position.getLength()))
                .collect(Collectors.joining("\n"));
    }
}
