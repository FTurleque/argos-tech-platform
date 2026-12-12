package io.argos.aigateway;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jboss.logging.Logger;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.aigateway.PromptIa.ChampSortie;

/**
 * Validation d'une sortie de modèle contre le schéma de sa tâche (IAG-04, QS-15). La sortie doit être
 * un objet JSON ; chaque champ obligatoire est présent, du bon type et dans ses bornes. Les champs non
 * déclarés sont ignorés et les caractères de contrôle retirés : seule une sortie conforme, réduite aux
 * champs du schéma, est rendue au module appelant. Un champ texte en écriture étrangère ou en anglais n'est pas conforme
 * ({@link LangueSortie}, IAG-08), un résumé sans marque de français ou qui recopie une entrée ({@link CopieEntree}) non
 * plus : toutes les consignes exigent le français.
 */
final class ValidationSortie {

    private static final Logger LOG = Logger.getLogger(ValidationSortie.class);
    private static final int ENTIER_MAX = 1000;
    /** Nom du champ texte d'un résumé : seul soumis à l'exigence de français et au refus de la copie de l'entrée. */
    private static final String CHAMP_RESUME = "resume";
    /** Étiquette du titre en tête d'un résumé : le modèle recopie les noms des entrées qu'il a reçues. */
    private static final Pattern ETIQUETTE_TITRE = Pattern.compile("^Titre\\s*:\\s*");
    /** Étiquette du texte, dans un résumé qui commence par celle du titre. */
    private static final Pattern ETIQUETTE_TEXTE = Pattern.compile("\\bTexte\\s*:\\s*");

    private ValidationSortie() {
    }

    /** Champs validés, ou vide si la sortie n'est pas conforme. */
    static Optional<Map<String, String>> valider(ObjectMapper json, PromptIa prompt, String texte,
            Collection<String> entrees) {
        Optional<JsonNode> racine = lireObjet(json, texte);
        if (racine.isEmpty()) {
            return Optional.empty();
        }
        Map<String, String> champs = new LinkedHashMap<>();
        for (ChampSortie champ : prompt.champs()) {
            JsonNode noeud = racine.get().get(champ.nom());
            if (noeud == null || noeud.isNull()) {
                if (champ.obligatoire()) {
                    return Optional.empty();
                }
                continue;
            }
            Optional<String> valeur = valeurDuChamp(champ, noeud, entrees);
            if (valeur.isEmpty()) {
                return Optional.empty();
            }
            champs.put(champ.nom(), valeur.get());
        }
        return Optional.of(champs);
    }

    /**
     * Objet JSON racine de la sortie ; vide si elle n'est pas du JSON ou pas un objet. La cause est journalisée sans
     * le texte du modèle, qui peut reprendre des données des entrées.
     */
    private static Optional<JsonNode> lireObjet(ObjectMapper json, String texte) {
        JsonNode racine;
        try {
            racine = json.readTree(texte);
        } catch (JsonProcessingException illisible) {
            JsonLocation position = illisible.getLocation();
            LOG.debugf("sortie de modèle illisible en JSON (%s, ligne %d, colonne %d)", illisible.getClass().getSimpleName(),
                    position == null ? -1 : position.getLineNr(), position == null ? -1 : position.getColumnNr());
            return Optional.empty();
        } catch (IllegalArgumentException absente) {
            LOG.debugf(absente, "sortie de modèle absente : %s", absente.getMessage());
            return Optional.empty();
        }
        if (racine == null || !racine.isObject()) {
            LOG.debug("sortie de modèle qui n'est pas un objet JSON");
            return Optional.empty();
        }
        return Optional.of(racine);
    }

    /** Valeur du champ validée selon son type ; vide si elle n'est pas conforme. */
    private static Optional<String> valeurDuChamp(ChampSortie champ, JsonNode noeud, Collection<String> entrees) {
        return switch (champ.type()) {
            case TEXTE -> texte(noeud, champ, entrees);
            case DATE -> date(noeud);
            case ENTIERS -> entiers(noeud, champ.longueurMax());
        };
    }

    private static Optional<String> texte(JsonNode noeud, ChampSortie champ, Collection<String> entrees) {
        if (!noeud.isTextual()) {
            return Optional.empty();
        }
        String nettoye = noeud.asText().replaceAll("[\\p{Cntrl}&&[^\\n]]", " ").strip();
        if (nettoye.isEmpty() || nettoye.length() > champ.longueurMax()) {
            return Optional.empty();
        }
        boolean resume = CHAMP_RESUME.equals(champ.nom());
        if (resume) {
            nettoye = sansEtiquettes(nettoye);
        }
        if (!(resume ? LangueSortie.francais(nettoye) : LangueSortie.nonAnglais(nettoye))) {
            LOG.debug("sortie de modèle qui n'est pas du français en alphabet latin : rejetée");
            return Optional.empty();
        }
        if (resume && CopieEntree.reprend(nettoye, entrees)) {
            LOG.debug("sortie de modèle qui recopie une entrée : rejetée");
            return Optional.empty();
        }
        return Optional.of(nettoye);
    }

    /** Résumé sans les étiquettes « Titre : » et « Texte : » recopiées des entrées ; inchangé s'il ne commence pas ainsi. */
    private static String sansEtiquettes(String resume) {
        Matcher titre = ETIQUETTE_TITRE.matcher(resume);
        return titre.find() ? ETIQUETTE_TEXTE.matcher(resume.substring(titre.end())).replaceAll("").strip() : resume;
    }

    private static Optional<String> date(JsonNode noeud) {
        if (!noeud.isTextual()) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(noeud.asText().strip()).toString());
        } catch (DateTimeParseException invalide) {
            LOG.debugf("date de sortie non conforme au format AAAA-MM-JJ (position %d)", invalide.getErrorIndex());
            return Optional.empty();
        }
    }

    private static Optional<String> entiers(JsonNode noeud, int nombreMax) {
        if (!noeud.isArray() || noeud.size() > nombreMax) {
            return Optional.empty();
        }
        List<String> valeurs = new ArrayList<>();
        for (JsonNode element : noeud) {
            if (!element.isInt() || element.asInt() < 1 || element.asInt() > ENTIER_MAX) {
                return Optional.empty();
            }
            valeurs.add(Integer.toString(element.asInt()));
        }
        return Optional.of(String.join(",", valeurs));
    }
}
