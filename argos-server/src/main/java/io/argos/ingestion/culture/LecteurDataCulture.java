package io.argos.ingestion.culture;

import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jboss.logging.Logger;
import org.jsoup.Jsoup;

import io.argos.commun.Conversions;

/**
 * Lecture d'une réponse de l'API d'un portail Opendatasoft, celui de data.culture.gouv.fr (Licence
 * Ouverte Etalab, Q-1) : point d'accès {@code /api/explore/v2.1/catalog/datasets/<jeu>/records}, corps
 * {@code {"total_count": n, "results": [ {champ: valeur, ...}, ... ]}}.
 *
 * <p>Le nom des champs lus est fourni par la configuration ({@link Champs}) : chaque jeu de données a
 * ses propres noms. Chaque valeur est un contenu externe non fiable : elle est réduite à du texte brut
 * (balises, scripts et styles retirés) et tronquée. Une valeur de discipline ou de territoire peut être
 * une chaîne ou une liste de chaînes ; elle est rendue telle quelle, la correspondance avec les listes
 * du profil relevant de l'appelant. Aucune adresse lue dans le contenu n'est jamais récupérée.
 */
public final class LecteurDataCulture {

    /** Noms des champs d'un enregistrement. */
    public record Champs(String identifiant, String titre, String organisme, String criteres, String lien,
            String discipline, String territoire, String dateLimite) {
    }

    /** Enregistrement lu, en texte brut ; seuls l'identifiant et le titre sont toujours présents. */
    public record Enregistrement(String identifiant, String titre, String organisme, String criteres, String lien,
            List<String> disciplines, List<String> territoires, LocalDate dateLimite) {
    }

    /** Contenu qui n'est pas une réponse attendue de l'API. */
    public static class ReponseInvalide extends RuntimeException {

        private static final long serialVersionUID = 1L;

        public ReponseInvalide(String message, Throwable cause) {
            super(message, cause);
        }
    }

    static final int TITRE_MAX = 1000;
    static final int ORGANISME_MAX = 300;
    static final int CRITERES_MAX = 20_000;
    static final int VALEUR_MAX = 200;
    /** Longueur maximale, en caractères, du lien d'un enregistrement. */
    private static final int LIEN_MAX = 2000;
    /** Nombre maximal de disciplines ou de territoires retenus par enregistrement. */
    private static final int VALEURS_MAX = 50;
    /** Longueur, en caractères, d'une date {@code AAAA-MM-JJ}. */
    private static final int LONGUEUR_DATE = 10;

    private static final Logger LOG = Logger.getLogger(LecteurDataCulture.class);

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);

    private LecteurDataCulture() {
    }

    /** Lit au plus {@code max} enregistrements ; ceux sans identifiant ni titre sont ignorés. */
    public static List<Enregistrement> lire(byte[] contenu, Champs champs, int max) {
        JsonNode racine;
        try {
            racine = MAPPER.readTree(contenu);
        } catch (IOException erreur) {
            throw new ReponseInvalide("La réponse n'est pas un document JSON valide.", erreur);
        }
        JsonNode resultats = racine == null ? null : racine.get("results");
        if (resultats == null || !resultats.isArray()) {
            throw new ReponseInvalide("La réponse ne contient pas de liste « results ».", null);
        }
        List<Enregistrement> lus = new ArrayList<>();
        for (JsonNode noeud : resultats) {
            if (lus.size() >= max) {
                break;
            }
            if (!noeud.isObject()) {
                continue;
            }
            String titre = Conversions.couper(texte(noeud.get(champs.titre())), TITRE_MAX);
            String identifiant = Conversions.couper(texte(noeud.get(champs.identifiant())), VALEUR_MAX);
            if (titre.isEmpty()) {
                continue;
            }
            if (identifiant.isEmpty()) {
                identifiant = titre;
            }
            lus.add(new Enregistrement(identifiant, titre,
                    vide(Conversions.couper(texte(noeud.get(champs.organisme())), ORGANISME_MAX)),
                    Conversions.couper(texte(noeud.get(champs.criteres())), CRITERES_MAX),
                    vide(Conversions.couper(texte(noeud.get(champs.lien())), LIEN_MAX)),
                    valeurs(noeud.get(champs.discipline())), valeurs(noeud.get(champs.territoire())),
                    date(texte(noeud.get(champs.dateLimite()))).orElse(null)));
        }
        return lus;
    }

    /** Texte brut d'une valeur scalaire : balises retirées, espaces normalisés. */
    static String texte(JsonNode valeur) {
        if (valeur == null || valeur.isNull() || valeur.isContainerNode()) {
            return "";
        }
        return Jsoup.parse(valeur.asText()).text().strip();
    }

    private static List<String> valeurs(JsonNode valeur) {
        List<String> resultat = new ArrayList<>();
        if (valeur == null || valeur.isNull()) {
            return resultat;
        }
        if (valeur.isArray()) {
            for (JsonNode element : valeur) {
                ajouter(resultat, texte(element));
            }
            return resultat;
        }
        // Valeurs multiples séparées par « ; » ou « , » dans une même chaîne.
        for (String partie : texte(valeur).split("[;,]")) {
            ajouter(resultat, partie.strip());
        }
        return resultat;
    }

    /** Ajoute la valeur tronquée, si elle n'est pas vide et que la liste n'est pas pleine. */
    private static void ajouter(List<String> valeurs, String texte) {
        String valeurCoupee = Conversions.couper(texte, VALEUR_MAX);
        if (!valeurCoupee.isEmpty() && valeurs.size() < VALEURS_MAX) {
            valeurs.add(valeurCoupee);
        }
    }

    /** Date limite : {@code AAAA-MM-JJ} ou horodatage ISO-8601 ; absente si illisible (« date à confirmer »). */
    static Optional<LocalDate> date(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(valeur.length() <= LONGUEUR_DATE ? LocalDate.parse(valeur)
                    : OffsetDateTime.parse(valeur).toLocalDate());
        } catch (DateTimeParseException horsFormatIso) {
            // Contenu externe : la valeur lue n'est pas recopiée au journal, seule la position de l'erreur l'est.
            LOG.debugf("date limite hors format ISO-8601 (position %d) : lecture de la date en tête",
                    horsFormatIso.getErrorIndex());
            return dateEnTete(valeur);
        }
    }

    /** Date {@code AAAA-MM-JJ} en tête d'une valeur qui n'est pas une date ISO-8601 complète. */
    private static Optional<LocalDate> dateEnTete(String valeur) {
        try {
            return Optional.of(LocalDate.parse(valeur.substring(0, Math.min(valeur.length(), LONGUEUR_DATE))));
        } catch (DateTimeParseException illisible) {
            LOG.debugf("date limite illisible (position %d) : date à confirmer", illisible.getErrorIndex());
            return Optional.empty();
        }
    }

    private static String vide(String valeur) {
        return valeur.isEmpty() ? null : valeur;
    }
}
