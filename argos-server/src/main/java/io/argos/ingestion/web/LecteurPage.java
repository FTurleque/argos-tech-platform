package io.argos.ingestion.web;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import io.argos.ingestion.web.RecuperationRefusee.Motif;

/**
 * Lecture d'une page surveillée avec jsoup (MIT, ADR-0028) : le texte visible est découpé en blocs
 * (titres, paragraphes, éléments de liste, cellules…) ; scripts, styles et balises sont ignorés.
 * L'empreinte SHA-256 des blocs détecte un changement de contenu (WEB-02), l'aperçu cite les
 * blocs ajoutés, à défaut les blocs retirés.
 */
@ApplicationScoped
public class LecteurPage {

    /** Instantané d'une page : titre, texte par blocs séparés d'un saut de ligne, empreinte. */
    public record Instantane(String titre, String texte, String empreinte) {
    }

    static final int TEXTE_MAX = 100_000;
    static final int APERCU_MAX = 500;
    private static final String BLOCS = "h1, h2, h3, h4, h5, h6, p, li, pre, blockquote, dt, dd, td, th, figcaption";

    /** Lit une page HTML ; lève {@link RecuperationRefusee} ({@code PAGE_INVALIDE}) sinon. */
    public Instantane lire(byte[] contenu, String typeContenu, String adresse) {
        String type = typeContenu == null ? "" : typeContenu.toLowerCase(Locale.ROOT);
        if (!type.isEmpty() && !type.startsWith("text/html") && !type.startsWith("application/xhtml+xml")) {
            throw new RecuperationRefusee(Motif.PAGE_INVALIDE, "L'adresse ne renvoie pas une page HTML.");
        }
        Document document;
        try {
            document = Jsoup.parse(new ByteArrayInputStream(contenu), null, adresse);
        } catch (IOException erreur) {
            throw new RecuperationRefusee(Motif.PAGE_INVALIDE, "Page illisible.", erreur);
        }
        document.select("script, style, noscript, template, iframe, object, embed").remove();
        Set<String> blocs = blocsDistincts(document.body());
        if (blocs.isEmpty()) {
            String texteBloc = document.body().text().strip();
            if (!texteBloc.isEmpty()) {
                blocs.add(texteBloc);
            }
        }
        String texte = LecteurFlux.texteBorne(String.join("\n", blocs), TEXTE_MAX);
        return new Instantane(LecteurFlux.texteBorne(document.title().strip(), 200), texte, empreinte(texte));
    }

    /**
     * Textes distincts des blocs, dans l'ordre de la page, jusqu'à couvrir {@value #TEXTE_MAX} caractères. Le texte d'un
     * bloc contient celui de ses descendants : extraire tous les blocs d'une page imbriquée épuiserait le tas (R-12).
     */
    private static Set<String> blocsDistincts(Element corps) {
        Set<String> blocs = new LinkedHashSet<>();
        int longueur = 0;
        for (Element bloc : corps.select(BLOCS)) {
            String texteBloc = bloc.text().strip();
            if (!texteBloc.isEmpty() && blocs.add(texteBloc)) {
                longueur += texteBloc.length() + 1;
                if (longueur > TEXTE_MAX) {
                    break;
                }
            }
        }
        return blocs;
    }

    /** Aperçu d'un changement : blocs ajoutés, sinon blocs retirés, borné à {@value #APERCU_MAX} caractères. */
    public static String apercu(String avant, String apres) {
        Set<String> anciens = new LinkedHashSet<>(blocs(avant));
        Set<String> nouveaux = new LinkedHashSet<>(blocs(apres));
        List<String> ajoutes = new ArrayList<>();
        for (String bloc : nouveaux) {
            if (!anciens.contains(bloc)) {
                ajoutes.add(bloc);
            }
        }
        if (!ajoutes.isEmpty()) {
            return LecteurFlux.texteBorne("Ajouté : " + String.join(" / ", ajoutes), APERCU_MAX);
        }
        List<String> retires = new ArrayList<>();
        for (String bloc : anciens) {
            if (!nouveaux.contains(bloc)) {
                retires.add(bloc);
            }
        }
        if (!retires.isEmpty()) {
            return LecteurFlux.texteBorne("Retiré : " + String.join(" / ", retires), APERCU_MAX);
        }
        return "Contenu réordonné.";
    }

    /** Empreinte SHA-256 hexadécimale d'un texte. */
    public static String empreinte(String texte) {
        try {
            MessageDigest condensat = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(condensat.digest(texte.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException erreur) {
            throw new IllegalStateException("SHA-256 indisponible", erreur);
        }
    }

    private static List<String> blocs(String texte) {
        if (texte == null || texte.isEmpty()) {
            return List.of();
        }
        return List.of(texte.split("\n"));
    }
}
