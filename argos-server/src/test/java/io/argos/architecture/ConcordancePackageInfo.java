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
 * <p>La phrase s'écrit entre « Dépendances autorisées : » et « Vérifiées par {@code ModuleBoundariesTest} ». Pour un
 * module métier qui a des dépendances, chaque module de la table nommé par {@code {@code x}}, {@code {@code x.paquet}}
 * ou {@code {@link io.argos.x.Classe}} compte comme une dépendance annoncée, précisions entre parenthèses comprises ;
 * le module lui-même et les modules techniques transverses, accessibles à tous, se citent librement ; un nom écrit en
 * texte libre ou absent de la table n'est pas contrôlé. Les autres modules écrivent une mention exacte : « modules
 * techniques transverses seulement » pour un module technique transverse, « aucun module » pour le noyau
 * {@code commun}, « aucune » pour un module métier sans dépendance.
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
    private static final Pattern CITATION =
            Pattern.compile("\\{@(?:code|link|linkplain)\\s+(?:io\\.argos\\.)?([a-z]+)(?=[\\s.#}])");
    private static final Pattern MARGE_JAVADOC = Pattern.compile("(?m)^[ \\t]*\\*(?!/)");
    private static final Pattern BLANCS = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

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
        Optional<String> mention = mentionAttendue(module);
        return mention.isPresent() ? constatDeMention(phrase, mention.get()) : constatDeListe(module, phrase);
    }

    /** Mention d'un module dont la phrase ne liste aucun module ; vide pour un module qui en liste. */
    private Optional<String> mentionAttendue(String module) {
        if (NOYAU.equals(module)) {
            return Optional.of(AUCUN_MODULE);
        }
        if (transverses.contains(module)) {
            return Optional.of(TRANSVERSES_SEULEMENT);
        }
        return table.get(module).isEmpty() ? Optional.of(AUCUNE) : Optional.empty();
    }

    private static Optional<String> constatDeMention(String phrase, String mention) {
        if (phrase.equals(mention + ".")) {
            return Optional.empty();
        }
        return Optional.of("mention « " + mention + ". » attendue (phrase lue : « " + phrase + " »)");
    }

    private Optional<String> constatDeListe(String module, String phrase) {
        Set<String> cites = horsTransverses(CITATION.matcher(phrase).results()
                .map(citation -> citation.group(1))
                .filter(cite -> table.containsKey(cite) && !cite.equals(module))
                .collect(Collectors.toSet()));
        Set<String> autorises = horsTransverses(table.get(module));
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
        return "module " + module + " (argos-server/src/main/java/io/argos/" + module + "/package-info.java) : " + constat
                + ". Phrase attendue : « " + DEBUT + " " + dependancesAttendues(module) + ". " + FIN + ". » La table ALLOWED"
                + " de ModuleBoundariesTest fait foi : une dépendance voulue s'y ajoute d'abord, puis à arc42 §5.6.";
    }

    private String dependancesAttendues(String module) {
        return mentionAttendue(module).orElseGet(() -> new TreeSet<>(table.get(module)).stream()
                .map(autorise -> "{@code " + autorise + "}")
                .collect(Collectors.joining(", ")));
    }
}
