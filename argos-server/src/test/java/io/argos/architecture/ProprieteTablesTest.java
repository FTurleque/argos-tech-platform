package io.argos.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Propriété des tables (invariant NC-5, ARCH-0053, arc42 §5.3) : chaque table et chaque vue des migrations a un module
 * propriétaire, seul à l'écrire ; le SQL d'un module ne lit que ses tables ou une vue publiée par leur propriétaire.
 * Toute autre lecture étrangère passe par un service de lecture du propriétaire. Les préférences d'un utilisateur ne se
 * lisent que par le service de {@code workspace}.
 *
 * <p>ArchUnit ne lit pas le SQL : le test parcourt les sources de production et repère les noms de table après
 * {@code FROM} et {@code JOIN} (lectures), et après {@code INSERT INTO}, {@code UPDATE}, {@code DELETE FROM},
 * {@code MERGE INTO} et {@code TRUNCATE} (écritures). Un SQL construit dynamiquement lui échappe.
 */
class ProprieteTablesTest {

    private static final Path SOURCES = Path.of("src/main/java/io/argos");
    private static final Path MIGRATIONS = Path.of("src/main/resources/db/migration");

    /** Module propriétaire → tables et vues qu'il crée. */
    static final Map<String, Set<String>> PROPRIETAIRES = Map.ofEntries(
            Map.entry("workspace", Set.of("appartenance", "compte", "espace", "invitation", "subscription",
                    "subscription_opt_out", "suivi_profil", "suivi_rappels", "workspace_preference_utilisateur",
                    "workspace_vue", "compte_nom_public", "appartenance_public", "compte_courriel_public",
                    "espace_nom_public")),
            Map.entry("catalog", Set.of("domaine_metier", "expert_domaine", "regle_dictionnaire", "standard_historique",
                    "standard_suggestion", "standard_technologie", "sujet_statistique")),
            Map.entry("inventory", Set.of("component", "component_occurrence", "inventory", "inventory_import_failure",
                    "project", "project_repository", "repository_inventory", "projet_public", "composant_public")),
            Map.entry("signal", Set.of("actualite", "actualite_source", "opportunite", "signal", "signal_alias",
                    "signal_package", "signal_version", "source_profil", "source_web", "signal_public",
                    "signal_paquet_public", "signal_version_public", "actualite_public")),
            Map.entry("entites", Set.of("entite", "entite_article", "entite_evenement", "entite_evenement_historique",
                    "entite_signalement", "media_article", "entite_lien", "entite_disponibilite", "entite_video")),
            Map.entry("emploi", Set.of("rome_metier", "rome_appellation", "emploi_publication")),
            Map.entry("vulnintel", Set.of("enrichment", "enrichissement_attente")),
            Map.entry("releaseradar", Set.of("cycle_vie", "cycle_vie_produit")),
            Map.entry("regintel", Set.of("fiche_domaine", "fiche_historique", "fiche_reglementaire", "reg_collecte_jour",
                    "reg_parametres", "reg_source", "texte_officiel")),
            Map.entry("impact", Set.of("actualite_impact", "correlation_attente", "dette_version", "project_impact",
                    "project_impact_transition", "impact_version_citee_public", "impact_etat_public")),
            Map.entry("alerting", Set.of("alerte", "radar_parametres", "resume_element")),
            Map.entry("projectintel", Set.of("activite_collecte", "activite_compteur", "activite_jalon")),
            Map.entry("aigateway", Set.of("ia_prompt", "ia_quota_jour", "ia_resume")),
            Map.entry("audit", Set.of("ia_appel", "mcp_appel", "refus_acces")),
            Map.entry("ingestion", Set.of("cache_musicbrainz", "ingestion_failure", "ops_event", "source", "sync_attempt",
                    "sync_cursor", "sync_run")));

    /** Vues publiées par leur propriétaire, que tout module peut lire. */
    static final Set<String> VUES_PUBLIEES = Set.of("compte_nom_public", "impact_version_citee_public",
            "signal_public", "signal_paquet_public", "signal_version_public", "actualite_public", "projet_public",
            "composant_public", "appartenance_public", "compte_courriel_public", "espace_nom_public",
            "impact_etat_public");

    /** Tables que seul leur propriétaire cite : les autres modules passent par son service de lecture. */
    static final Set<String> LECTURE_PAR_SERVICE = Set.of("workspace_preference_utilisateur");

    /** Citation d'une table : verbe d'écriture (groupe 1) ou de lecture (groupe 2), puis nom (groupe 3). */
    private static final Pattern CITATION = Pattern.compile("\\b(?:(INSERT\\s+INTO|DELETE\\s+FROM|UPDATE|MERGE\\s+INTO"
            + "|TRUNCATE(?:\\s+TABLE)?)|(FROM|JOIN))\\s+(?:ONLY\\s+)?([a-z_]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CREATION = Pattern.compile("^CREATE\\s+(?:TABLE|VIEW)\\s+(?:IF NOT EXISTS\\s+)?([a-z_0-9]+)",
            Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);

    private static Map<String, String> proprietaireDe() {
        Map<String, String> proprietaire = new HashMap<>();
        PROPRIETAIRES.forEach((module, tables) -> tables.forEach(table -> proprietaire.put(table, module)));
        return proprietaire;
    }

    /**
     * Citations interdites : « module lit table (propriétaire) » ou « module écrit table (propriétaire) » pour chaque
     * fichier Java de {@code racine}.
     */
    static List<String> citationsInterdites(Path racine) throws IOException {
        Map<String, String> proprietaire = proprietaireDe();
        List<String> interdites = new ArrayList<>();
        try (Stream<Path> fichiers = Files.walk(racine)) {
            for (Path fichier : fichiers.filter(chemin -> chemin.toString().endsWith(".java")).toList()) {
                String module = racine.relativize(fichier).getName(0).toString();
                Matcher citation = CITATION.matcher(lire(fichier));
                while (citation.find()) {
                    String table = citation.group(3).toLowerCase(java.util.Locale.ROOT);
                    String possesseur = proprietaire.get(table);
                    boolean ecriture = citation.group(1) != null;
                    if (possesseur != null && !module.equals(possesseur) && !(!ecriture && lecturePubliee(table))) {
                        interdites.add(module + (ecriture ? " écrit " : " lit ") + table + " (" + possesseur + ") dans "
                                + fichier.getFileName());
                    }
                }
            }
        }
        return interdites.stream().distinct().sorted().toList();
    }

    /** Une lecture étrangère n'est admise que par une vue publiée, jamais pour une donnée réservée au service. */
    private static boolean lecturePubliee(String table) {
        return VUES_PUBLIEES.contains(table) && !LECTURE_PAR_SERVICE.contains(table);
    }

    private static String lire(Path fichier) {
        try {
            return Files.readString(fichier, StandardCharsets.UTF_8);
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        }
    }

    @Test
    void chaqueModuleNeLitQueSesTablesOuUneVuePubliee() throws IOException {
        assertEquals(List.of(), citationsInterdites(SOURCES),
                "NC-5 : lecture étrangère directe ou écriture hors du module propriétaire");
    }

    @Test
    void chaqueTableOuVueDesMigrationsAUnProprietaire() throws IOException {
        Set<String> inconnues = new TreeSet<>();
        Map<String, String> proprietaire = proprietaireDe();
        try (Stream<Path> migrations = Files.list(MIGRATIONS)) {
            for (Path migration : migrations.filter(chemin -> chemin.toString().endsWith(".sql")).toList()) {
                Matcher creation = CREATION.matcher(lire(migration));
                while (creation.find()) {
                    if (!proprietaire.containsKey(creation.group(1).toLowerCase(java.util.Locale.ROOT))) {
                        inconnues.add(creation.group(1));
                    }
                }
            }
        }
        assertEquals(Set.of(), inconnues, "NC-5 : table ou vue sans module propriétaire dans PROPRIETAIRES");
    }

    @Test
    void chaqueProprietaireEstUnModuleDeclare() {
        assertTrue(ModuleBoundariesTest.ALLOWED.keySet().containsAll(PROPRIETAIRES.keySet()));
    }

    private static Path source(Path racine, String module, String nom, String sql) throws IOException {
        Path dossier = Files.createDirectories(racine.resolve(module));
        return Files.writeString(dossier.resolve(nom), "String sql = \"" + sql + "\";");
    }

    /** Une lecture directe est refusée, même par un module qui dépend du propriétaire ; une vue publiée est admise. */
    @Test
    void laRegleRefuseUneLectureEtrangereDirecte(@TempDir Path racine) throws IOException {
        source(racine, "impact", "Lecteur.java", "SELECT 1 FROM signal s JOIN workspace_preference_utilisateur p ON true");
        source(racine, "impact", "Permise.java", "SELECT 1 FROM signal_public JOIN compte_nom_public c ON true");

        assertEquals(List.of("impact lit signal (signal) dans Lecteur.java",
                "impact lit workspace_preference_utilisateur (workspace) dans Lecteur.java"), citationsInterdites(racine));
    }

    /** Toute écriture hors du propriétaire est refusée, y compris sur une vue publiée. */
    @Test
    void laRegleRefuseUneEcritureEtrangere(@TempDir Path racine) throws IOException {
        source(racine, "impact", "Insere.java", "INSERT INTO signal (id) VALUES (?)");
        source(racine, "impact", "Modifie.java", "UPDATE signal_public SET title = ?");
        source(racine, "impact", "Verrou.java", "SELECT 1 FROM signal_public FOR UPDATE OF s ON CONFLICT DO UPDATE SET x = 1");

        assertEquals(List.of("impact écrit signal (signal) dans Insere.java",
                "impact écrit signal_public (signal) dans Modifie.java"), citationsInterdites(racine));
    }

    /** {@code DELETE FROM} est une écriture, jamais une lecture admise par une vue publiée. */
    @Test
    void laRegleClasseDeleteFromCommeUneEcriture(@TempDir Path racine) throws IOException {
        source(racine, "alerting", "Supprime.java", "DELETE FROM impact_etat_public WHERE state = ?");
        source(racine, "impact", "Propriete.java", "DELETE FROM project_impact WHERE id = ?");

        assertEquals(List.of("alerting écrit impact_etat_public (impact) dans Supprime.java"), citationsInterdites(racine));
    }
}
