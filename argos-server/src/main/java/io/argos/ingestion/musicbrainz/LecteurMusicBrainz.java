package io.argos.ingestion.musicbrainz;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;

import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Credit;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Edition;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Genre;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Groupe;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Identite;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Resultat;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.SousLabel;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Tranche;

/**
 * Lecture défensive des réponses de MusicBrainz : tout est donnée externe non fiable. Un champ mal formé est ignoré sans
 * refuser la réponse entière ; seule une structure absente (racine qui n'est pas un objet, liste attendue manquante) la
 * refuse. Les textes sont réduits à du texte brut borné, les identifiants doivent avoir la forme d'un MBID, les dates
 * gardent la précision de MusicBrainz et les listes sont bornées.
 */
final class LecteurMusicBrainz {

    /** Nombre maximal d'éléments lus par réponse : celui d'une page de MusicBrainz. */
    static final int ELEMENTS_MAX = 100;

    private static final int ALIAS_MAX = 20;
    private static final int LABELS_MAX = 10;
    private static final int ARTISTES_MAX = 20;
    private static final int ANNEE = 4;
    private static final Pattern MBID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    private static final Pattern DATE = Pattern.compile("\\d{4}(-\\d{2}(-\\d{2})?)?");
    private static final Pattern ANNEE_SEULE = Pattern.compile("\\d{4}");
    private static final Pattern PAYS = Pattern.compile("[A-Z]{2}");
    private static final Map<String, String> TYPES_DE_GROUPE = Map.of("Album", "ALBUM", "EP", "EP", "Single", "SINGLE");
    private static final Set<String> PRODUCTEURS = Set.of("producer");
    private static final Set<String> ARRANGEURS = Set.of("arranger", "orchestrator", "instrument arranger", "vocal arranger");
    private static final Set<String> COMPOSITEURS = Set.of("composer", "writer");
    private static final String RELATION_PROPRIETE = "label ownership";

    private LecteurMusicBrainz() {
    }

    /** Identifiant au format MBID ; vide si la valeur n'en a pas la forme. */
    static Optional<String> mbid(JsonNode valeur) {
        String texte = valeur.asText("");
        return MBID.matcher(texte).matches() ? Optional.of(texte) : Optional.empty();
    }

    /** Vrai si le texte a la forme d'un MBID. */
    static boolean estMbid(String texte) {
        return texte != null && MBID.matcher(texte).matches();
    }

    /** Résultats d'une recherche d'artistes ou de labels. */
    static List<Resultat> recherche(JsonNode racine, Genre genre) {
        exigerObjet(racine);
        List<Resultat> resultats = new ArrayList<>();
        for (JsonNode element : tableauExige(racine, genre == Genre.ARTISTE ? "artists" : "labels")) {
            Optional<String> mbid = mbid(element.path("id"));
            String nom = texte(element.path("name"));
            if (mbid.isPresent() && !nom.isEmpty() && resultats.size() < ELEMENTS_MAX) {
                JsonNode periode = element.path("life-span");
                resultats.add(new Resultat(mbid.get(), nom, texte(element.path("type")), pays(element.path("country")),
                        annee(periode.path("begin")), annee(periode.path("end")), texte(element.path("disambiguation"))));
            }
        }
        return resultats;
    }

    /** Identité lue d'une consultation ; sans identifiant ni nom, la réponse est inexploitable. */
    static Identite identite(JsonNode racine, String demande) {
        exigerObjet(racine);
        Optional<String> mbid = mbid(racine.path("id"));
        String nom = texte(racine.path("name"));
        if (mbid.isEmpty() || nom.isEmpty()) {
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.REPONSE_INVALIDE, "MusicBrainz : réponse sans identité");
        }
        Set<String> alias = new LinkedHashSet<>();
        for (JsonNode element : racine.path("aliases")) {
            String autre = texte(element.path("name"));
            if (!autre.isEmpty() && !autre.equals(nom) && alias.size() < ALIAS_MAX) {
                alias.add(autre);
            }
        }
        return new Identite(mbid.get(), nom, List.copyOf(alias), !mbid.get().equals(demande));
    }

    /** Groupes de parutions d'une page ; un groupe sans identifiant ni titre est ignoré. */
    static Tranche<Groupe> groupes(JsonNode racine) {
        exigerObjet(racine);
        List<Groupe> groupes = new ArrayList<>();
        for (JsonNode element : tableauExige(racine, "release-groups")) {
            groupe(element, true).ifPresent(trouve -> ajouterSousLePlafond(groupes, trouve));
        }
        return new Tranche<>(groupes, entier(racine.path("release-group-offset")), entier(racine.path("release-group-count")));
    }

    /** Éditions d'une page, chacune avec son groupe de parutions ; une édition sans groupe est ignorée. */
    static Tranche<Edition> editions(JsonNode racine) {
        exigerObjet(racine);
        List<Edition> editions = new ArrayList<>();
        for (JsonNode element : tableauExige(racine, "releases")) {
            edition(element).ifPresent(trouvee -> ajouterSousLePlafond(editions, trouvee));
        }
        return new Tranche<>(editions, entier(racine.path("release-offset")), entier(racine.path("release-count")));
    }

    /** Groupe de parutions d'une consultation d'édition ; vide si la réponse n'en porte pas. */
    static Optional<Groupe> groupeDeLEdition(JsonNode racine) {
        exigerObjet(racine);
        return groupe(racine.path("release-group"), false);
    }

    /** Crédits de production, de composition ou d'arrangement d'un artiste sur des éditions. */
    static List<Credit> credits(JsonNode racine) {
        exigerObjet(racine);
        List<Credit> credits = new ArrayList<>();
        for (JsonNode relation : racine.path("relations")) {
            Optional<String> edition = mbid(relation.path("release").path("id"));
            Optional<String> role = role(texte(relation.path("type")).toLowerCase(Locale.ROOT));
            if ("release".equals(relation.path("target-type").asText("")) && edition.isPresent() && role.isPresent()) {
                Credit credit = new Credit(role.get(), edition.get());
                if (!credits.contains(credit)) {
                    credits.add(credit);
                }
            }
        }
        return credits;
    }

    /**
     * Labels que le label consulté possède, par une relation de propriété datée : une relation sans date de début n'est pas
     * retenue (ENT-16). Le label consulté est le propriétaire quand la direction de la relation est {@code forward}.
     */
    static List<SousLabel> sousLabels(JsonNode racine) {
        exigerObjet(racine);
        List<SousLabel> sousLabels = new ArrayList<>();
        for (JsonNode relation : racine.path("relations")) {
            Optional<String> mbid = mbid(relation.path("label").path("id"));
            String debut = date(relation.path("begin"));
            boolean possedee = RELATION_PROPRIETE.equals(relation.path("type").asText(""))
                    && "forward".equals(relation.path("direction").asText(""));
            if (possedee && mbid.isPresent() && !debut.isEmpty() && sousLabels.size() < ELEMENTS_MAX) {
                sousLabels.add(new SousLabel(mbid.get(), texte(relation.path("label").path("name")), debut,
                        date(relation.path("end"))));
            }
        }
        return sousLabels;
    }

    /** Format normalisé d'un support de MusicBrainz : vinyle, CD, cassette, numérique ou autre. */
    static String format(String support) {
        String minuscules = support.toLowerCase(Locale.ROOT);
        if (minuscules.contains("vinyl")) {
            return "VINYLE";
        }
        if (minuscules.contains("cassette")) {
            return "CASSETTE";
        }
        if (minuscules.contains("digital")) {
            return "NUMERIQUE";
        }
        return minuscules.contains("cd") ? "CD" : "AUTRE";
    }

    private static Optional<Groupe> groupe(JsonNode element, boolean avecCredit) {
        Optional<String> mbid = mbid(element.path("id"));
        String titre = texte(element.path("title"));
        if (mbid.isEmpty() || titre.isEmpty()) {
            return Optional.empty();
        }
        List<String> artistes = new ArrayList<>();
        if (avecCredit) {
            for (JsonNode credit : element.path("artist-credit")) {
                mbid(credit.path("artist").path("id")).filter(artiste -> artistes.size() < ARTISTES_MAX)
                        .ifPresent(artistes::add);
            }
        }
        return Optional.of(new Groupe(mbid.get(), titre, TYPES_DE_GROUPE.get(element.path("primary-type").asText("")),
                date(element.path("first-release-date")), List.copyOf(artistes)));
    }

    private static Optional<Edition> edition(JsonNode element) {
        Optional<String> mbid = mbid(element.path("id"));
        Optional<Groupe> groupe = groupe(element.path("release-group"), false);
        if (mbid.isEmpty() || groupe.isEmpty()) {
            return Optional.empty();
        }
        List<String> labels = new ArrayList<>();
        List<String> labelsMbid = new ArrayList<>();
        for (JsonNode information : element.path("label-info")) {
            JsonNode label = information.path("label");
            Optional<String> labelMbid = mbid(label.path("id"));
            if (labelMbid.isPresent() && labels.size() < LABELS_MAX) {
                labelsMbid.add(labelMbid.get());
                labels.add(texte(label.path("name")));
            }
        }
        return Optional.of(new Edition(mbid.get(), texte(element.path("title")), date(element.path("date")),
                pays(element.path("country")), formatDeLEdition(element.path("media")), List.copyOf(labels),
                List.copyOf(labelsMbid), groupe.get()));
    }

    /** Premier support de format reconnu ; {@code AUTRE} si aucun ne l'est. */
    private static String formatDeLEdition(JsonNode supports) {
        String retenu = "AUTRE";
        for (JsonNode support : supports) {
            String format = format(support.path("format").asText(""));
            if (!"AUTRE".equals(format)) {
                return format;
            }
            retenu = format;
        }
        return retenu;
    }

    private static Optional<String> role(String relation) {
        if (PRODUCTEURS.contains(relation)) {
            return Optional.of("PRODUCTION");
        }
        if (ARRANGEURS.contains(relation)) {
            return Optional.of("ARRANGEMENT");
        }
        return COMPOSITEURS.contains(relation) ? Optional.of("COMPOSITION") : Optional.empty();
    }

    private static <T> void ajouterSousLePlafond(List<T> elements, T element) {
        if (elements.size() < ELEMENTS_MAX) {
            elements.add(element);
        }
    }

    private static void exigerObjet(JsonNode racine) {
        if (racine == null || !racine.isObject()) {
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.REPONSE_INVALIDE, "MusicBrainz : réponse qui n'est pas un objet");
        }
    }

    private static JsonNode tableauExige(JsonNode racine, String champ) {
        JsonNode valeurDuChamp = racine.path(champ);
        if (!valeurDuChamp.isArray()) {
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.REPONSE_INVALIDE, "MusicBrainz : liste « " + champ + " » absente");
        }
        return valeurDuChamp;
    }

    private static int entier(JsonNode valeur) {
        return valeur.canConvertToInt() ? Math.max(0, valeur.asInt()) : 0;
    }

    /** Texte brut borné, sans caractère de contrôle ; vide si la valeur n'est pas un texte. */
    private static String texte(JsonNode valeur) {
        if (!valeur.isTextual()) {
            return "";
        }
        String propre = valeur.asText().replaceAll("\\p{Cntrl}", " ").strip();
        return propre.length() <= DonneesMusicBrainz.TEXTE_MAX ? propre : propre.substring(0, DonneesMusicBrainz.TEXTE_MAX);
    }

    private static String pays(JsonNode valeur) {
        String code = valeur.asText("");
        return PAYS.matcher(code).matches() ? code : "";
    }

    private static String annee(JsonNode valeur) {
        String date = valeur.asText("");
        return date.length() >= ANNEE && ANNEE_SEULE.matcher(date.substring(0, ANNEE)).matches() ? date.substring(0, ANNEE) : "";
    }

    private static String date(JsonNode valeur) {
        String date = valeur.asText("");
        return DATE.matcher(date).matches() ? date : "";
    }
}
