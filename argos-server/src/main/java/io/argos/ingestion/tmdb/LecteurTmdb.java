package io.argos.ingestion.tmdb;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;

import io.argos.ingestion.tmdb.DonneesTmdb.Credit;
import io.argos.ingestion.tmdb.DonneesTmdb.Lien;
import io.argos.ingestion.tmdb.DonneesTmdb.Nom;
import io.argos.ingestion.tmdb.DonneesTmdb.Offre;
import io.argos.ingestion.tmdb.DonneesTmdb.Oeuvre;
import io.argos.ingestion.tmdb.DonneesTmdb.OeuvreLiee;
import io.argos.ingestion.tmdb.DonneesTmdb.Resultat;
import io.argos.ingestion.tmdb.DonneesTmdb.Sortie;
import io.argos.ingestion.tmdb.DonneesTmdb.Video;

/**
 * Lecture défensive des réponses de TMDB : tout est donnée externe non fiable. Un champ mal formé est ignoré sans refuser
 * la réponse entière ; seule une structure absente (racine qui n'est pas un objet, liste attendue manquante) la refuse. Les
 * textes sont réduits à du texte brut borné, les identifiants doivent être numériques, les listes sont bornées, une
 * adresse n'est gardée que si elle est de TMDB, et le lien d'une vidéo se construit d'après l'hébergeur et sa clé.
 *
 * <p>Un bloc de détails absent de la réponse (sorties, vidéos, offres) est rendu par {@code null}, qui n'est pas une liste
 * vide : le premier dit que TMDB n'a rien annoncé sur ce bloc, la seconde qu'il n'y a plus rien. Les sorties d'un même pays
 * et type gardent la date la plus ancienne, quel que soit l'ordre de la réponse ; les offres sont bornées par pays, jamais
 * pour toute la réponse.
 */
final class LecteurTmdb {

    private static final int RESULTATS_MAX = 20;
    private static final int VIDEOS_MAX = 20;
    private static final int OFFRES_PAR_PAYS_MAX = 60;
    private static final int LIENS_MAX = 20;
    private static final int CREDITS_MAX = 1000;
    private static final int OEUVRES_MAX = 1000;
    private static final int ALIAS_MAX = 20;
    private static final int LIEN_MAX = 2000;
    private static final int TYPE_SORTIE_MAX = 6;
    private static final int ANNEE = 4;
    private static final int DATE = 10;
    private static final String PREFIXE_TMDB = "https://www.themoviedb.org/";
    private static final Pattern PAYS = Pattern.compile("[A-Z]{2}");
    private static final Pattern CLE_VIDEO = Pattern.compile("[A-Za-z0-9_-]{1,32}");
    private static final Pattern ANNEE_ISO = Pattern.compile("\\d{4}");
    private static final Set<String> HEBERGEURS = Set.of("YouTube", "Vimeo");
    private static final Set<String> TYPES_VIDEO = Set.of("Trailer", "Teaser");
    private static final List<String[]> OFFRES = List.of(new String[] {"flatrate", "FLATRATE"}, new String[] {"ads", "ADS"},
            new String[] {"rent", "RENT"}, new String[] {"buy", "BUY"});
    private static final Set<String> SCENARISTES = Set.of("Screenplay", "Writer", "Story", "Teleplay");
    private static final Set<String> COMPOSITEURS = Set.of("Original Music Composer", "Composer", "Music");

    private LecteurTmdb() {
    }

    /** Résultats d'une recherche multiple : films, séries et personnes seulement. */
    static List<Resultat> recherche(JsonNode racine) {
        List<Resultat> resultats = new ArrayList<>();
        for (JsonNode element : liste(racine, "results")) {
            Optional<Resultat> resultat = resultat(element);
            if (resultat.isPresent() && resultats.size() < RESULTATS_MAX) {
                resultats.add(resultat.get());
            }
        }
        return resultats;
    }

    private static Optional<Resultat> resultat(JsonNode element) {
        Long identifiant = identifiant(element.path("id"));
        String nom = texte(element.path("media_type").asText("").equals("movie") ? element.path("title") : element.path("name"));
        TypeTmdb type = switch (element.path("media_type").asText("")) {
            case "movie" -> TypeTmdb.FILM;
            case "tv" -> TypeTmdb.SERIE;
            case "person" -> TypeTmdb.PERSONNE;
            default -> null;
        };
        if (type == null || identifiant == null || nom.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Resultat(type, identifiant, nom, indice(type, element)));
    }

    private static String indice(TypeTmdb type, JsonNode element) {
        List<String> parties = new ArrayList<>();
        if (type == TypeTmdb.PERSONNE) {
            parties.add(texte(element.path("known_for_department")));
            JsonNode connu = element.path("known_for").path(0);
            parties.add(texte(connu.has("title") ? connu.path("title") : connu.path("name")));
        } else {
            String titre = texte(element.path(type == TypeTmdb.FILM ? "title" : "name"));
            String original = texte(element.path(type == TypeTmdb.FILM ? "original_title" : "original_name"));
            String annee = texte(element.path(type == TypeTmdb.FILM ? "release_date" : "first_air_date"));
            parties.add(annee.length() >= ANNEE && ANNEE_ISO.matcher(annee.substring(0, ANNEE)).matches()
                    ? annee.substring(0, ANNEE) : "");
            parties.add(original.equals(titre) ? "" : original);
        }
        return borner(String.join(" · ", parties.stream().filter(partie -> !partie.isEmpty()).toList()));
    }

    /** Détails d'un film ou d'une série ; sans titre, la réponse est inexploitable. */
    static Oeuvre oeuvre(TypeTmdb type, long id, JsonNode racine) {
        objet(racine);
        boolean film = type == TypeTmdb.FILM;
        String titre = texte(racine.path(film ? "title" : "name"));
        if (titre.isEmpty()) {
            throw new ErreurTmdb(ErreurTmdb.Motif.REPONSE_INVALIDE, "TMDB : réponse sans titre");
        }
        List<Sortie> sorties = film ? sortiesDeFilm(racine.path("release_dates").path("results"))
                : sortiesDeSerie(racine);
        JsonNode videos = racine.path("videos").path("results");
        JsonNode offres = racine.path("watch/providers").path("results");
        return new Oeuvre(type, id, titre, lien(racine.path("belongs_to_collection")), liens(racine.path("production_companies")),
                sorties, videos.isArray() ? videos(videos) : null, offres.isObject() ? offres(offres) : null);
    }

    /** Sorties d'un film par pays et type ; {@code null} si la réponse n'a pas de bloc de dates de sortie. */
    private static List<Sortie> sortiesDeFilm(JsonNode pays) {
        if (!pays.isArray()) {
            return null;
        }
        Map<String, Sortie> parCle = new LinkedHashMap<>();
        for (JsonNode groupe : pays) {
            String code = texte(groupe.path("iso_3166_1"));
            if (!PAYS.matcher(code).matches()) {
                continue;
            }
            for (JsonNode sortie : tableau(groupe.path("release_dates"))) {
                int type = sortie.path("type").asInt(0);
                LocalDate date = date(sortie.path("release_date"));
                if (type >= 1 && type <= TYPE_SORTIE_MAX && date != null) {
                    parCle.merge(code + ":" + type, new Sortie(code, type, date),
                            (connue, nouvelle) -> nouvelle.date().isBefore(connue.date()) ? nouvelle : connue);
                }
            }
        }
        return new ArrayList<>(parCle.values());
    }

    private static List<Sortie> sortiesDeSerie(JsonNode racine) {
        LocalDate date = date(racine.path("first_air_date"));
        if (date == null) {
            return null;
        }
        Map<String, Sortie> parCle = new LinkedHashMap<>();
        for (JsonNode pays : tableau(racine.path("origin_country"))) {
            String code = texte(pays);
            if (PAYS.matcher(code).matches()) {
                parCle.putIfAbsent(code, new Sortie(code, TYPE_SORTIE_MAX, date));
            }
        }
        return new ArrayList<>(parCle.values());
    }

    private static List<Video> videos(JsonNode liste) {
        List<Video> videos = new ArrayList<>();
        Set<String> vues = new HashSet<>();
        for (JsonNode video : tableau(liste)) {
            String site = texte(video.path("site"));
            String cle = video.path("key").asText("");
            String nom = texte(video.path("name"));
            boolean retenue = HEBERGEURS.contains(site) && CLE_VIDEO.matcher(cle).matches()
                    && TYPES_VIDEO.contains(texte(video.path("type")));
            if (retenue && vues.add(site + ":" + cle) && videos.size() < VIDEOS_MAX) {
                videos.add(new Video(site, cle, nom.isEmpty() ? "Bande-annonce" : nom, instant(video.path("published_at"))));
            }
        }
        return videos;
    }

    private static List<Offre> offres(JsonNode parPays) {
        List<Offre> offres = new ArrayList<>();
        Set<String> vues = new HashSet<>();
        parPays.fieldNames().forEachRemaining(code -> {
            if (PAYS.matcher(code).matches()) {
                lireOffres(code, parPays.path(code), offres, vues);
            }
        });
        return offres;
    }

    private static void lireOffres(String pays, JsonNode noeud, List<Offre> offres, Set<String> vues) {
        String page = noeud.path("link").asText("");
        String lien = page.startsWith(PREFIXE_TMDB) && page.length() <= LIEN_MAX ? page : null;
        int duPays = 0;
        for (String[] genre : OFFRES) {
            for (JsonNode fournisseur : tableau(noeud.path(genre[0]))) {
                Long identifiant = identifiant(fournisseur.path("provider_id"));
                String plateforme = texte(fournisseur.path("provider_name"));
                if (identifiant != null && identifiant <= Integer.MAX_VALUE && !plateforme.isEmpty()
                        && duPays < OFFRES_PAR_PAYS_MAX && vues.add(pays + ":" + identifiant + ":" + genre[1])) {
                    offres.add(new Offre(pays, identifiant.intValue(), plateforme, genre[1], lien));
                    duPays++;
                }
            }
        }
    }

    /** Crédits combinés d'une personne : une ligne par œuvre et par fonction reconnue. */
    static List<Credit> credits(JsonNode racine) {
        objet(racine);
        if (!racine.path("cast").isArray() && !racine.path("crew").isArray()) {
            throw new ErreurTmdb(ErreurTmdb.Motif.REPONSE_INVALIDE, "TMDB : crédits sans liste d'acteurs ni d'équipe");
        }
        List<Credit> credits = new ArrayList<>();
        for (JsonNode role : tableau(racine.path("cast"))) {
            String personnage = role.path("character").asText("").toLowerCase(Locale.ROOT);
            ajouter(credits, role, personnage.contains("(voice)") ? FonctionTmdb.DOUBLAGE : FonctionTmdb.INTERPRETATION, 0);
        }
        int acteurs = credits.size();
        for (JsonNode equipe : tableau(racine.path("crew"))) {
            fonctionDeLEquipe(equipe.path("job").asText("")).ifPresent(fonction -> ajouter(credits, equipe, fonction, acteurs));
        }
        return credits;
    }

    private static Optional<FonctionTmdb> fonctionDeLEquipe(String metier) {
        if ("Director".equals(metier)) {
            return Optional.of(FonctionTmdb.REALISATION);
        }
        if (SCENARISTES.contains(metier)) {
            return Optional.of(FonctionTmdb.SCENARIO);
        }
        return COMPOSITEURS.contains(metier) ? Optional.of(FonctionTmdb.COMPOSITION) : Optional.empty();
    }

    /** Ajoute le crédit ; chaque liste (acteurs, équipe) a son plafond, {@code debut} étant le rang où commence la liste. */
    private static void ajouter(List<Credit> credits, JsonNode noeud, FonctionTmdb fonction, int debut) {
        String media = noeud.path("media_type").asText("");
        TypeTmdb type = "movie".equals(media) ? TypeTmdb.FILM : "tv".equals(media) ? TypeTmdb.SERIE : null;
        Long identifiant = identifiant(noeud.path("id"));
        String titre = texte(noeud.path(type == TypeTmdb.FILM ? "title" : "name"));
        if (type != null && identifiant != null && !titre.isEmpty() && credits.size() - debut < CREDITS_MAX) {
            credits.add(new Credit(type, identifiant, titre, fonction));
        }
    }

    /** Œuvres d'une collection (champ {@code parts}) ou d'une découverte par société (champ {@code results}). */
    static List<OeuvreLiee> oeuvresLiees(JsonNode racine, String champ) {
        List<OeuvreLiee> oeuvres = new ArrayList<>();
        for (JsonNode element : liste(racine, champ)) {
            Long identifiant = identifiant(element.path("id"));
            String titre = texte(element.path("title"));
            if (identifiant != null && !titre.isEmpty() && oeuvres.size() < OEUVRES_MAX) {
                oeuvres.add(new OeuvreLiee(TypeTmdb.FILM, identifiant, titre));
            }
        }
        return oeuvres;
    }

    /** Nom d'une entité (champ {@code name} ou {@code title}) et ses autres noms. */
    static Nom nom(JsonNode racine) {
        objet(racine);
        String nom = texte(racine.has("title") ? racine.path("title") : racine.path("name"));
        if (nom.isEmpty()) {
            throw new ErreurTmdb(ErreurTmdb.Motif.REPONSE_INVALIDE, "TMDB : réponse sans nom");
        }
        List<String> alias = new ArrayList<>();
        List<JsonNode> autres = new ArrayList<>();
        tableau(racine.path("also_known_as")).forEach(autres::add);
        for (String champ : List.of("original_title", "original_name")) {
            if (racine.has(champ)) {
                autres.add(racine.path(champ));
            }
        }
        for (JsonNode autre : autres) {
            String propre = texte(autre);
            if (!propre.isEmpty() && !propre.equals(nom) && !alias.contains(propre) && alias.size() < ALIAS_MAX) {
                alias.add(propre);
            }
        }
        return new Nom(nom, alias);
    }

    private static JsonNode objet(JsonNode racine) {
        if (racine == null || !racine.isObject()) {
            throw new ErreurTmdb(ErreurTmdb.Motif.REPONSE_INVALIDE, "TMDB : réponse qui n'est pas un objet");
        }
        return racine;
    }

    private static JsonNode liste(JsonNode racine, String champ) {
        JsonNode liste = objet(racine).path(champ);
        if (!liste.isArray()) {
            throw new ErreurTmdb(ErreurTmdb.Motif.REPONSE_INVALIDE, "TMDB : réponse sans liste « " + champ + " »");
        }
        return liste;
    }

    private static Iterable<JsonNode> tableau(JsonNode noeud) {
        return noeud != null && noeud.isArray() ? noeud : List.of();
    }

    private static Lien lien(JsonNode noeud) {
        Long identifiant = identifiant(noeud.path("id"));
        String nom = texte(noeud.path("name"));
        return identifiant == null || nom.isEmpty() ? null : new Lien(identifiant, nom);
    }

    private static List<Lien> liens(JsonNode liste) {
        List<Lien> liens = new ArrayList<>();
        for (JsonNode noeud : tableau(liste)) {
            Lien lien = lien(noeud);
            if (lien != null && liens.size() < LIENS_MAX) {
                liens.add(lien);
            }
        }
        return liens;
    }

    private static Long identifiant(JsonNode noeud) {
        return noeud != null && noeud.isIntegralNumber() && noeud.asLong() > 0 ? noeud.asLong() : null;
    }

    /** Texte brut : contrôles retirés, blancs réduits, borné à {@value DonneesTmdb#TEXTE_MAX} caractères ; vide si absent. */
    static String texte(JsonNode noeud) {
        if (noeud == null || !noeud.isTextual()) {
            return "";
        }
        return borner(noeud.asText());
    }

    private static String borner(String brut) {
        String propre = brut.replaceAll("[\\p{Cntrl}\\p{Cf}&&[^\\s]]", "").replaceAll("\\s+", " ").strip();
        return propre.length() <= DonneesTmdb.TEXTE_MAX ? propre : propre.substring(0, DonneesTmdb.TEXTE_MAX).strip();
    }

    private static LocalDate date(JsonNode noeud) {
        String texte = texte(noeud);
        if (texte.length() < DATE) {
            return null;
        }
        try {
            return LocalDate.parse(texte.substring(0, DATE));
        } catch (DateTimeParseException invalide) {
            return null;
        }
    }

    private static Instant instant(JsonNode noeud) {
        try {
            return Instant.parse(texte(noeud));
        } catch (DateTimeParseException invalide) {
            return null;
        }
    }
}
