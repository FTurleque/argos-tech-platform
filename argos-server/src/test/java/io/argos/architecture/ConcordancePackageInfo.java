package io.argos.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Concordance entre la phrase « Dépendances autorisées » du {@code package-info.java} d'un module et la table des
 * frontières de {@link ModuleBoundariesTest}.
 *
 * <p>La phrase s'écrit entre « Dépendances autorisées : » et « Vérifiées par {@code ModuleBoundariesTest} ». Chaque
 * {@code {@code x}} qui nomme un module de la table y compte comme une dépendance annoncée, précisions entre
 * parenthèses comprises. Les modules techniques transverses, accessibles à tous, se citent librement par les modules
 * métier. Un module technique transverse écrit « modules techniques transverses seulement », le noyau {@code commun}
 * « aucun module », un module métier sans dépendance « aucune ».
 *
 * @param table module → modules dont il peut dépendre
 * @param transverses modules techniques transverses
 */
record ConcordancePackageInfo(Map<String, Set<String>> table, Set<String> transverses) {

    private static final String DEBUT = "Dépendances autorisées :";
    private static final String FIN = "Vérifiées par {@code ModuleBoundariesTest}";
    private static final String NOYAU = "commun";
    private static final String AUCUNE = "aucune";
    private static final String AUCUN_MODULE = "aucun module";
    private static final String TRANSVERSES_SEULEMENT = "modules techniques transverses seulement";
    private static final Pattern CITATION = Pattern.compile("\\{@code\\s+([a-z]+)}");
    private static final Pattern MARGE_JAVADOC = Pattern.compile("(?m)^[ \\t]*\\*(?!/)");
    private static final Pattern BLANCS = Pattern.compile("\\s+");

    /** Écarts du {@code package-info.java} du module sous le dossier de {@code io.argos} ; liste vide s'il concorde. */
    List<String> ecarts(String module, Path dossierArgos) throws IOException {
        Path fichier = dossierArgos.resolve(module).resolve("package-info.java");
        if (!Files.isRegularFile(fichier)) {
            return List.of(ecart(module, "fichier absent"));
        }
        return ecarts(module, Files.readString(fichier, StandardCharsets.UTF_8));
    }

    /** Écarts du texte d'un {@code package-info.java} pour le module ; liste vide s'il concorde. */
    List<String> ecarts(String module, String texte) {
        Optional<String> phrase = phraseDesDependances(texte);
        if (phrase.isEmpty()) {
            return List.of(ecart(module, "phrase « " + DEBUT + " … " + FIN + " » introuvable"));
        }
        return constat(module, phrase.get()).map(constat -> List.of(ecart(module, constat))).orElseGet(List::of);
    }

    private Optional<String> constat(String module, String phrase) {
        Set<String> cites = CITATION.matcher(phrase).results()
                .map(citation -> citation.group(1))
                .filter(table::containsKey)
                .collect(Collectors.toCollection(TreeSet::new));
        if (NOYAU.equals(module)) {
            return constatDeMention(phrase, AUCUN_MODULE, cites);
        }
        if (transverses.contains(module)) {
            return constatDeMention(phrase, TRANSVERSES_SEULEMENT, horsTransverses(cites));
        }
        if (table.get(module).isEmpty()) {
            return constatDeMention(phrase, AUCUNE, horsTransverses(cites));
        }
        return constatDeListe(horsTransverses(cites), horsTransverses(table.get(module)));
    }

    private static Optional<String> constatDeMention(String phrase, String mention, Set<String> citesEnTrop) {
        if (!phrase.startsWith(mention)) {
            return Optional.of("mention « " + mention + " » absente (phrase lue : « " + phrase + " »)");
        }
        if (!citesEnTrop.isEmpty()) {
            return Optional.of("modules cités en trop : " + citesEnTrop);
        }
        return Optional.empty();
    }

    private static Optional<String> constatDeListe(Set<String> cites, Set<String> autorises) {
        if (cites.equals(autorises)) {
            return Optional.empty();
        }
        return Optional.of("modules cités en trop : " + difference(cites, autorises)
                + ", modules non cités : " + difference(autorises, cites));
    }

    private Set<String> horsTransverses(Set<String> modules) {
        return difference(modules, transverses);
    }

    private static Set<String> difference(Set<String> modules, Set<String> retires) {
        Set<String> reste = new TreeSet<>(modules);
        reste.removeAll(retires);
        return reste;
    }

    private static Optional<String> phraseDesDependances(String texte) {
        String continu = BLANCS.matcher(MARGE_JAVADOC.matcher(texte).replaceAll("")).replaceAll(" ");
        int debut = continu.indexOf(DEBUT);
        if (debut < 0) {
            return Optional.empty();
        }
        int fin = continu.indexOf(FIN, debut);
        return fin < 0 ? Optional.empty() : Optional.of(continu.substring(debut + DEBUT.length(), fin).strip());
    }

    private String ecart(String module, String constat) {
        return "module " + module + " (io/argos/" + module + "/package-info.java) : " + constat
                + ". Phrase attendue : « " + DEBUT + " " + dependancesAttendues(module) + ". " + FIN + ". » La table ALLOWED"
                + " de ModuleBoundariesTest fait foi : une dépendance voulue s'y ajoute d'abord, puis à arc42 §5.6.";
    }

    private String dependancesAttendues(String module) {
        if (NOYAU.equals(module)) {
            return AUCUN_MODULE;
        }
        if (transverses.contains(module)) {
            return TRANSVERSES_SEULEMENT;
        }
        if (table.get(module).isEmpty()) {
            return AUCUNE;
        }
        return new TreeSet<>(table.get(module)).stream()
                .map(autorise -> "{@code " + autorise + "}")
                .collect(Collectors.joining(", "));
    }
}
