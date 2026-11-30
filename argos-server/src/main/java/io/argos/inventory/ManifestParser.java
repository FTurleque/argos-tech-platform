package io.argos.inventory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;

import io.argos.catalog.PackageKey;

/**
 * Lecture des manifestes de dépendances pour l'inventaire de repli (INV-04). Manifestes lus :
 * {@code package.json} (section {@code dependencies}) et {@code requirements.txt}.
 *
 * <p>Seules les versions exactes sont retenues ; une contrainte de plage ({@code ^1.2}, {@code >=2})
 * donne une version inconnue. Les dépendances transitives ne sont pas connues d'un manifeste. La lecture est bornée par
 * les {@link PlafondsLecture} (INV-17) : imbrication d'un {@code package.json} et nombre de dépendances lues.
 */
public final class ManifestParser {

    private static final Pattern EXACT = Pattern.compile("v?(\\d+(?:\\.[0-9A-Za-z-]+)*)");
    /**
     * Ligne de dépendance PEP 508 : nom, extras facultatifs, puis fin de ligne, version épinglée ({@code ==}),
     * autre spécificateur, référence directe ({@code @}), marqueur ({@code ;}) ou commentaire. Une URL ou une
     * référence VCS ({@code git+https://…}) n'a pas de séparateur admis après son premier mot et ne correspond pas.
     */
    private static final Pattern REQUIREMENT = Pattern.compile(
            "^([A-Za-z0-9][A-Za-z0-9._-]*)\\s*(?:\\[[^]]*])?\\s*"
                    + "(?:==\\s*([^;\\s#]+).*|[<>!~=@;#].*)?$");

    private ManifestParser() {
    }

    /** Vrai si le chemin désigne un manifeste lisible. */
    public static boolean supports(String path) {
        String name = fileName(path);
        return "package.json".equals(name) || "requirements.txt".equals(name);
    }

    /**
     * Dépendances du manifeste lues sous les plafonds donnés.
     *
     * @throws PlafondDepasse au-delà du plafond de composants ou d'imbrication
     * @throws InvalidDocumentException si le manifeste n'est pas pris en charge ou illisible
     */
    public static List<ParsedInventory.Item> parse(String path, byte[] content, PlafondsLecture plafonds) {
        return switch (fileName(path)) {
            case "package.json" -> packageJson(content, plafonds);
            case "requirements.txt" -> requirements(content, plafonds);
            default -> throw new InvalidDocumentException("manifeste non pris en charge : " + path);
        };
    }

    /**
     * Inventaire de repli des manifestes d'un import (chemin → contenu) : dépendances dédoublonnées par paquet et
     * version, comptées avant dédoublonnage sur l'ensemble des manifestes ; vide si aucun manifeste n'est lisible.
     *
     * @param surRefus reçoit le chemin et le motif de chaque manifeste illisible, ignoré
     * @throws PlafondDepasse au-delà du plafond de composants ou d'imbrication : l'import entier est refusé
     */
    static Optional<ParsedInventory> lireTous(Map<String, byte[]> manifestes, PlafondsLecture plafonds,
            BiConsumer<String, String> surRefus) {
        Map<String, ParsedInventory.Item> items = new LinkedHashMap<>();
        int lisibles = 0;
        int dependancesLues = 0;
        for (Map.Entry<String, byte[]> manifeste : manifestes.entrySet()) {
            try {
                List<ParsedInventory.Item> lues = parse(manifeste.getKey(), manifeste.getValue(), plafonds);
                dependancesLues += lues.size();
                plafonds.verifierComposants(dependancesLues);
                for (ParsedInventory.Item item : lues) {
                    items.putIfAbsent(item.packageKey() + "@" + (item.version() == null ? "" : item.version()), item);
                }
                lisibles++;
            } catch (PlafondDepasse plafond) {
                throw plafond;
            } catch (InvalidDocumentException erreur) {
                surRefus.accept(manifeste.getKey(), erreur.getMessage());
            }
        }
        return lisibles == 0 ? Optional.empty() : Optional.of(new ParsedInventory(null, null, List.copyOf(items.values())));
    }

    private static List<ParsedInventory.Item> packageJson(byte[] content, PlafondsLecture plafonds) {
        JsonNode root = plafonds.lireJson(content, "package.json", PreLectureComposants.Comptage.PACKAGE_JSON);
        List<ParsedInventory.Item> items = new ArrayList<>();
        Iterator<Map.Entry<String, JsonNode>> deps = root.path("dependencies").fields();
        while (deps.hasNext()) {
            Map.Entry<String, JsonNode> dependency = deps.next();
            plafonds.verifierComposants(items.size() + 1);
            String name = dependency.getKey();
            String version = exact(dependency.getValue().asText());
            int slash = name.lastIndexOf('/');
            String namespace = slash < 0 ? null : name.substring(0, slash);
            String key = PackageKey.key("npm", namespace, name.substring(slash + 1));
            items.add(new ParsedInventory.Item(key, purl(key, version), version, null));
        }
        return items;
    }

    private static List<ParsedInventory.Item> requirements(byte[] content, PlafondsLecture plafonds) {
        List<ParsedInventory.Item> items = new ArrayList<>();
        for (String raw : new String(content, StandardCharsets.UTF_8).split("\\R")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("-")) {
                continue;
            }
            Matcher matcher = REQUIREMENT.matcher(line);
            if (!matcher.matches()) {
                continue;
            }
            plafonds.verifierComposants(items.size() + 1);
            String version = matcher.group(2) == null ? null : exact(matcher.group(2));
            String key = PackageKey.key("pypi", null, matcher.group(1));
            items.add(new ParsedInventory.Item(key, purl(key, version), version, null));
        }
        return items;
    }

    private static String exact(String constraint) {
        Matcher matcher = EXACT.matcher(constraint.strip());
        return matcher.matches() ? matcher.group(1) : null;
    }

    private static String purl(String key, String version) {
        return version == null ? key : key + "@" + version;
    }

    private static String fileName(String path) {
        int slash = path.lastIndexOf('/');
        return slash < 0 ? path : path.substring(slash + 1);
    }
}
