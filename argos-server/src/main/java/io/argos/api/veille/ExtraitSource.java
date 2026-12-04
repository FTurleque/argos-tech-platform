package io.argos.api.veille;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;

/**
 * Extrait en texte brut du texte d'une source, balisé en HTML ou en Markdown (PRF-11, PRF-11-S4). Le texte est une
 * donnée externe non fiable : les balises sont retirées, scripts et styles compris ; un code cité reste du texte. Le
 * résultat est destiné à un rendu comme texte, jamais comme HTML. La numérotation des listes est une information : elle
 * est gardée.
 */
final class ExtraitSource {

    /** Début du texte d'une source sur lequel l'extrait est pris : borne le travail fait à chaque consultation. */
    private static final int ENTREE_MAX = 20_000;
    private static final String SUSPENSION = "…";
    private static final Pattern CLOTURE_CODE = Pattern.compile("^\\s{0,3}+(?:```|~~~).*+$");
    private static final Pattern SOULIGNE_TITRE = Pattern.compile("^\\s{0,3}+(?:=++|-++)\\s*+$");
    private static final Pattern MARQUE_DE_LIGNE = Pattern.compile("^\\s{0,3}+(?:#{1,6}+\\s++|>\\s?+|[-*+]\\s++)");
    private static final Pattern CODE_EN_LIGNE = Pattern.compile("`([^`]*+)`");
    private static final Pattern LIEN = Pattern.compile("!?+\\[([^\\[\\]]*+)]\\([^()\\s]*+(?:\\s++\"[^\"]*+\")?+\\)");
    private static final Pattern ADRESSE_ENCADREE = Pattern.compile("<(https?://[^<>\\s]++)>");
    private static final Pattern EMPHASE = Pattern.compile("\\*\\*|~~|`");

    private ExtraitSource() {
    }

    /** Extrait d'au plus {@code longueurMax} caractères ; {@code null} si la source ne donne aucun texte lisible. */
    static String de(String texte, int longueurMax) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        String brut = Jsoup.parse(sansMarkdown(borne(texte, ENTREE_MAX))).text().strip();
        return brut.isEmpty() ? null : coupe(brut, longueurMax);
    }

    private static String sansMarkdown(String texte) {
        List<String> lignes = new ArrayList<>();
        boolean dansUnBlocDeCode = false;
        for (String ligne : texte.split("\\R")) {
            if (CLOTURE_CODE.matcher(ligne).matches()) {
                dansUnBlocDeCode = !dansUnBlocDeCode;
            } else if (dansUnBlocDeCode) {
                lignes.add(echappe(ligne));
            } else if (!SOULIGNE_TITRE.matcher(ligne).matches()) {
                lignes.add(sansMarques(ligne));
            }
        }
        return String.join("\n", lignes);
    }

    private static String sansMarques(String ligne) {
        String sansPrefixe = MARQUE_DE_LIGNE.matcher(ligne).replaceFirst("");
        String codeProtege = CODE_EN_LIGNE.matcher(sansPrefixe)
                .replaceAll(trouve -> Matcher.quoteReplacement(echappe(trouve.group(1))));
        String sansLiens = LIEN.matcher(codeProtege).replaceAll("$1");
        String adresses = ADRESSE_ENCADREE.matcher(sansLiens).replaceAll("$1");
        return EMPHASE.matcher(adresses).replaceAll("");
    }

    /** Protège un code cité : l'analyse HTML le restitue comme texte au lieu de le lire comme une balise. */
    private static String echappe(String code) {
        return code.replace("&", "&amp;").replace("<", "&lt;");
    }

    /** Coupe entre deux mots quand c'est possible, sans jamais séparer un caractère. */
    private static String coupe(String texte, int longueurMax) {
        if (texte.codePointCount(0, texte.length()) <= longueurMax) {
            return texte;
        }
        String debut = borne(texte, longueurMax - 1);
        boolean motEntier = texte.charAt(debut.length()) == ' ';
        int espace = debut.lastIndexOf(' ');
        String garde = motEntier || espace < 1 ? debut : debut.substring(0, espace);
        return garde.stripTrailing() + SUSPENSION;
    }

    private static String borne(String texte, int caracteres) {
        return texte.codePointCount(0, texte.length()) <= caracteres
                ? texte
                : texte.substring(0, texte.offsetByCodePoints(0, caracteres));
    }
}
