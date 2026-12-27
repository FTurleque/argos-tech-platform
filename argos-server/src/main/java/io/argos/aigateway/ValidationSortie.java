package io.argos.aigateway;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jboss.logging.Logger;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.aigateway.PromptIa.ChampSortie;
import io.argos.aigateway.SortieNonConforme.Motif;

/**
 * Validation d'une sortie de modèle contre le schéma de sa tâche (IAG-04, QS-15). La sortie doit être
 * un objet JSON ; chaque champ obligatoire est présent, du bon type et dans ses bornes. Les champs non
 * déclarés sont ignorés et les caractères de contrôle retirés : seule une sortie conforme, réduite aux
 * champs du schéma, est rendue au module appelant. Un champ texte en écriture étrangère ou en anglais n'est pas conforme
 * ({@link LangueSortie}, IAG-08), un résumé sans marque de français ou qui recopie une entrée ({@link CopieEntree}) non
 * plus : toutes les consignes exigent le français. Un résumé qui contient un lien absent des entrées ne l'est pas non plus
 * (IAG-15). Le premier contrôle qui échoue rejette la sortie entière et donne son
 * {@link SortieNonConforme.Motif}.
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
    /** Étiquette d’entrée où qu’elle soit, espaces insécables compris : un résumé fait d’elles seules est vide. */
    private static final Pattern ETIQUETTE = Pattern.compile("\\b(?:Titre|Texte)[\\s\\h]*:");

    /** Lien en clair d'un résumé : adresse en http(s) ou commençant par www. */
    private static final Pattern LIEN = Pattern.compile("(?i)\\b(?:https?://|www\\.)[^\\s<>‹›\"«»()]+");
    /** Ponctuation, crochet, apostrophe ou marque de mise en forme collés à la fin d'un lien. */
    private static final Pattern PONCTUATION_FINALE = Pattern.compile("[.,;:!?…\\]}'’`*]+$");
    /** Schéma d'un lien en www. : un résumé peut l'omettre sans changer d'adresse. */
    private static final Pattern SCHEMA_AVANT_WWW = Pattern.compile("^https?://(?=www\\.)");

    private ValidationSortie() {
    }

    /** Champs validés d'une sortie conforme. */
    static Map<String, String> valider(ObjectMapper json, PromptIa prompt, String texte, Collection<String> entrees)
            throws SortieNonConforme {
        JsonNode racine = lireObjet(json, texte);
        Map<String, String> champs = new LinkedHashMap<>();
        for (ChampSortie champ : prompt.champs()) {
            JsonNode noeud = racine.get(champ.nom());
            if (noeud != null && !noeud.isNull()) {
                champs.put(champ.nom(), valeurDuChamp(champ, noeud, entrees));
            } else {
                exiger(!champ.obligatoire(), Motif.SCHEMA);
            }
        }
        return champs;
    }

    private static void exiger(boolean conforme, Motif motif) throws SortieNonConforme {
        if (!conforme) {
            throw new SortieNonConforme(motif);
        }
    }

    /**
     * Objet JSON racine de la sortie. La position d'une erreur de lecture est journalisée sans le texte du modèle, qui
     * peut reprendre des données des entrées.
     */
    private static JsonNode lireObjet(ObjectMapper json, String texte) throws SortieNonConforme {
        JsonNode racine;
        try {
            racine = json.readTree(texte);
        } catch (JsonProcessingException illisible) {
            JsonLocation position = illisible.getLocation();
            LOG.debugf("sortie de modèle illisible en JSON (%s, ligne %d, colonne %d)", illisible.getClass().getSimpleName(),
                    position == null ? -1 : position.getLineNr(), position == null ? -1 : position.getColumnNr());
            throw new SortieNonConforme(Motif.JSON_ILLISIBLE);
        } catch (IllegalArgumentException absente) {
            LOG.debugf(absente, "sortie de modèle absente : %s", absente.getMessage());
            throw new SortieNonConforme(Motif.JSON_ILLISIBLE);
        }
        exiger(racine != null && !racine.isMissingNode(), Motif.JSON_ILLISIBLE);
        exiger(racine.isObject(), Motif.SCHEMA);
        return racine;
    }

    /** Valeur du champ validée selon son type. */
    private static String valeurDuChamp(ChampSortie champ, JsonNode noeud, Collection<String> entrees)
            throws SortieNonConforme {
        return switch (champ.type()) {
            case TEXTE -> texte(noeud, champ, entrees);
            case DATE -> date(noeud);
            case ENTIERS -> entiers(noeud, champ.longueurMax());
        };
    }

    private static String texte(JsonNode noeud, ChampSortie champ, Collection<String> entrees) throws SortieNonConforme {
        exiger(noeud.isTextual(), Motif.SCHEMA);
        String nettoye = noeud.asText().replaceAll("[\\p{Cntrl}&&[^\\n]]", " ").strip();
        exiger(!nettoye.isEmpty(), Motif.SCHEMA);
        exiger(nettoye.length() <= champ.longueurMax(), Motif.HORS_BORNE);
        boolean resume = CHAMP_RESUME.equals(champ.nom());
        if (resume) {
            nettoye = sansEtiquettes(nettoye);
            exiger(ETIQUETTE.matcher(nettoye).replaceAll("").codePoints().anyMatch(Character::isLetter), Motif.SCHEMA);
        }
        exiger(resume ? LangueSortie.francais(nettoye) : LangueSortie.nonAnglais(nettoye), Motif.LANGUE);
        exiger(!resume || !CopieEntree.reprend(nettoye, entrees), Motif.COPIE_ENTREE);
        exiger(!resume || liensConnus(nettoye, entrees), Motif.LIEN_INCONNU);
        return nettoye;
    }

    /** Vrai si chaque lien du résumé est, à la casse près, un lien entier d'une entrée. */
    private static boolean liensConnus(String resume, Collection<String> entrees) {
        Set<String> connus = new HashSet<>();
        for (String entree : entrees) {
            for (String lien : liens(entree)) {
                connus.add(lien);
                connus.add(SCHEMA_AVANT_WWW.matcher(lien).replaceFirst(""));
            }
        }
        return connus.containsAll(liens(resume));
    }

    /** Liens d'un texte, en minuscules et sans les signes collés à leur fin : même extraction pour une entrée et un résumé. */
    private static Set<String> liens(String texte) {
        Set<String> trouves = new HashSet<>();
        Matcher liens = LIEN.matcher(texte);
        while (liens.find()) {
            trouves.add(PONCTUATION_FINALE.matcher(liens.group()).replaceFirst("").toLowerCase(Locale.ROOT));
        }
        return trouves;
    }

    /** Résumé sans les étiquettes « Titre : » et « Texte : » recopiées des entrées ; inchangé s'il ne commence pas ainsi. */
    private static String sansEtiquettes(String resume) {
        Matcher titre = ETIQUETTE_TITRE.matcher(resume);
        return titre.find() ? ETIQUETTE_TEXTE.matcher(resume.substring(titre.end())).replaceAll("").strip() : resume;
    }

    private static String date(JsonNode noeud) throws SortieNonConforme {
        exiger(noeud.isTextual(), Motif.SCHEMA);
        try {
            return LocalDate.parse(noeud.asText().strip()).toString();
        } catch (DateTimeParseException invalide) {
            LOG.debugf("date de sortie non conforme au format AAAA-MM-JJ (position %d)", invalide.getErrorIndex());
            throw new SortieNonConforme(Motif.SCHEMA);
        }
    }

    private static String entiers(JsonNode noeud, int nombreMax) throws SortieNonConforme {
        exiger(noeud.isArray(), Motif.SCHEMA);
        exiger(noeud.size() <= nombreMax, Motif.HORS_BORNE);
        List<String> valeurs = new ArrayList<>();
        for (JsonNode element : noeud) {
            exiger(element.isInt() && element.asInt() >= 1 && element.asInt() <= ENTIER_MAX, Motif.SCHEMA);
            valeurs.add(Integer.toString(element.asInt()));
        }
        return String.join(",", valeurs);
    }
}
