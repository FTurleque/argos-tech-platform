package io.argos.emploi;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.catalog.TexteCherche;
import io.argos.catalog.TexteComparable;
import io.argos.commun.Jdbc;
import io.argos.commun.Page;
import io.argos.commun.Pagination;

/**
 * Référentiel des métiers (EMP-02) : copie versionnée du Répertoire opérationnel des métiers et des emplois (ROME) de France
 * Travail, importée d'un fichier de l'exploitant, et recherche d'un métier par intitulé ou appellation, sans tenir compte de la
 * casse ni des accents.
 *
 * <p>Format du fichier : UTF-8, séparateur {@code ;}, en-tête {@value #ENTETE}, une ligne par appellation (appellation vide pour
 * un métier qui n'en a pas). Une ligne illisible est écartée et comptée ; un fichier sans l'en-tête, sans aucun métier lisible ou
 * au-delà des bornes est refusé en entier et la copie en place n'est pas touchée. Un import remplace toutes les lignes en une
 * transaction.
 */
@ApplicationScoped
public class ReferentielMetiers {

    /** Longueur minimale du texte cherché, en caractères. */
    public static final int TEXTE_MIN = 2;

    /** Longueur maximale du texte cherché, en caractères. */
    public static final int TEXTE_MAX = 100;

    /** En-tête du fichier d'import. */
    static final String ENTETE = "code_rome;intitule;appellation";

    /** Nombre maximal de lignes lues d'un fichier d'import, en-tête non compris. */
    static final int LIGNES_MAX = 100_000;

    private static final int LONGUEUR_LIGNE_MAX = 1000;
    private static final int COLONNES = 3;
    private static final char BOM = '﻿';
    private static final Pattern CODE_ROME = Pattern.compile("[A-Z][0-9]{4}");
    private static final String TEXTE_TYPE = "text";

    /** Métier trouvé : son code, son intitulé et, s'il a été trouvé par elle, l'appellation qui correspond. */
    public record Metier(String codeRome, String intitule, String appellation) {
    }

    /** Bilan d'un import : version, métiers et appellations importés, lignes écartées. */
    public record BilanImport(String version, int metiers, int appellations, int rejetees) {
    }

    /** Fichier contenu : métiers par code et appellations de chacun. */
    private record ContenuFichier(Map<String, String> intitules, Map<String, Set<String>> appellations, int rejetees) {
    }

    private static final String TROUVES = """
            WITH trouves AS (
              SELECT m.code_rome, m.intitule,
                     (SELECT a.appellation FROM rome_appellation a
                       WHERE a.code_rome = m.code_rome AND a.appellation_recherche LIKE ALL (?::text[])
                       ORDER BY a.appellation LIMIT 1) AS appellation
              FROM rome_metier m
              WHERE m.intitule_recherche LIKE ALL (?::text[])
                 OR EXISTS (SELECT 1 FROM rome_appellation a
                             WHERE a.code_rome = m.code_rome AND a.appellation_recherche LIKE ALL (?::text[]))
            )
            """;

    @Inject
    Jdbc jdbc;

    @Inject
    DataSource dataSource;

    /** Un blanc (espace, tabulation, saut de ligne) sépare les mots ; tout autre caractère de contrôle, NUL compris, est refusé. */
    private static boolean estControleHorsBlanc(int caractere) {
        return Character.isISOControl(caractere) && !Character.isWhitespace(caractere);
    }

    /**
     * Page des métiers dont l'intitulé ou une appellation contient tous les mots du texte, triés par code.
     *
     * @throws IllegalArgumentException si le texte compte moins de {@value #TEXTE_MIN} caractères une fois sans accents, plus de
     *                                  {@value #TEXTE_MAX} caractères, ou contient un caractère de contrôle autre qu'un blanc
     */
    public Page<Metier> chercher(String texte, Pagination pagination) {
        String cherche = texte == null ? "" : texte.strip();
        if (cherche.length() > TEXTE_MAX || cherche.chars().anyMatch(ReferentielMetiers::estControleHorsBlanc)) {
            throw new IllegalArgumentException("texte cherché : de " + TEXTE_MIN + " à " + TEXTE_MAX
                    + " caractères, sans caractère de contrôle autre qu'un blanc");
        }
        String comparable = TexteComparable.normaliser(cherche);
        if (comparable.length() < TEXTE_MIN) {
            throw new IllegalArgumentException(TexteCherche.message(TEXTE_MIN));
        }
        List<String> motifs = Arrays.stream(comparable.split("\\s+"))
                .map(mot -> "%" + mot.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%").toList();
        Jdbc.Tableau tableau = new Jdbc.Tableau(TEXTE_TYPE, motifs);
        long total = jdbc.unique(TROUVES + "SELECT count(*) FROM trouves", Jdbc.parametres(tableau, tableau, tableau),
                ligne -> ligne.getLong(1)).orElse(0L);
        List<Metier> metiers = jdbc.lister(TROUVES + """
                SELECT code_rome, intitule, appellation FROM trouves ORDER BY code_rome LIMIT ? OFFSET ?
                """, Jdbc.parametres(tableau, tableau, tableau, pagination.taille(), pagination.decalage()),
                ligne -> new Metier(ligne.getString(1), ligne.getString(2), ligne.getString(COLONNES)));
        return Page.depuis(metiers, pagination, total);
    }

    /** Vrai si le code désigne un métier de la copie. */
    public boolean connu(String codeRome) {
        return intitule(codeRome).isPresent();
    }

    /** Intitulé du métier de ce code, vide s'il n'est pas dans la copie. */
    public Optional<String> intitule(String codeRome) {
        if (codeRome == null) {
            return Optional.empty();
        }
        return jdbc.unique("SELECT intitule FROM rome_metier WHERE code_rome = ?", Jdbc.parametres(codeRome),
                ligne -> ligne.getString(1));
    }

    /** Intitulés des métiers de ces codes ; un code absent de la copie n'a pas d'entrée. */
    public Map<String, String> intitules(List<String> codes) {
        Map<String, String> intitules = new LinkedHashMap<>();
        jdbc.lister("SELECT code_rome, intitule FROM rome_metier WHERE code_rome = ANY (?)",
                Jdbc.parametres(new Jdbc.Tableau(TEXTE_TYPE, codes)),
                ligne -> intitules.put(ligne.getString(1), ligne.getString(2)));
        return intitules;
    }

    /** Version de la copie en place, vide tant qu'aucun import n'a eu lieu. */
    public Optional<String> versionImportee() {
        return jdbc.unique("SELECT version FROM rome_metier LIMIT 1", Jdbc.sansParametre(), ligne -> ligne.getString(1));
    }

    /**
     * Remplace la copie par le contenu du fichier.
     *
     * @throws IllegalArgumentException si la version est vide, si l'en-tête manque, si le fichier dépasse les bornes ou s'il
     *                                  ne contient aucun métier lisible ; la copie en place n'est alors pas touchée
     */
    @Transactional
    public BilanImport importer(InputStream csv, String version) {
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("version du référentiel obligatoire");
        }
        ContenuFichier contenu = lire(csv);
        if (contenu.intitules().isEmpty()) {
            throw new IllegalArgumentException("aucun métier lisible dans le fichier");
        }
        String versionGardee = version.strip();
        Jdbc.surConnexion(dataSource, "import du référentiel des métiers impossible", connexion -> {
            Jdbc.modifier(connexion, "DELETE FROM rome_appellation", Jdbc.sansParametre());
            Jdbc.modifier(connexion, "DELETE FROM rome_metier", Jdbc.sansParametre());
            Jdbc.modifierParLot(connexion, "INSERT INTO rome_metier (code_rome, intitule, intitule_recherche, version)"
                    + " VALUES (?, ?, ?, ?)", contenu.intitules().entrySet(), metier -> Jdbc.parametres(metier.getKey(),
                    metier.getValue(), TexteComparable.normaliser(metier.getValue()), versionGardee));
            List<String[]> lignes = new ArrayList<>();
            contenu.appellations().forEach((code, appellations) -> appellations.forEach(appellation -> lignes.add(
                    new String[] {code, appellation})));
            Jdbc.modifierParLot(connexion, "INSERT INTO rome_appellation (code_rome, appellation, appellation_recherche,"
                    + " version) VALUES (?, ?, ?, ?)", lignes, ligne -> Jdbc.parametres(ligne[0], ligne[1],
                    TexteComparable.normaliser(ligne[1]), versionGardee));
            return null;
        });
        int appellations = contenu.appellations().values().stream().mapToInt(Set::size).sum();
        return new BilanImport(versionGardee, contenu.intitules().size(), appellations, contenu.rejetees());
    }

    private static ContenuFichier lire(InputStream csv) {
        Map<String, String> intitules = new LinkedHashMap<>();
        Map<String, Set<String>> appellations = new LinkedHashMap<>();
        int rejetees = 0;
        try (BufferedReader lecteur = new BufferedReader(new InputStreamReader(csv, StandardCharsets.UTF_8))) {
            String entete = lecteur.readLine();
            if (entete == null || !ENTETE.equals(sansBom(entete).strip())) {
                throw new IllegalArgumentException("en-tête attendu : " + ENTETE);
            }
            int lues = 0;
            for (String ligne = lecteur.readLine(); ligne != null; ligne = lecteur.readLine()) {
                if (++lues > LIGNES_MAX) {
                    throw new IllegalArgumentException("fichier trop volumineux : plus de " + LIGNES_MAX + " lignes");
                }
                if (!retenir(ligne, intitules, appellations)) {
                    rejetees++;
                }
            }
        } catch (IOException illisible) {
            throw new UncheckedIOException("fichier du référentiel illisible", illisible);
        }
        return new ContenuFichier(intitules, appellations, rejetees);
    }

    /** Range la ligne dans les métiers et appellations lus ; faux si elle est illisible. Ligne vide : ignorée. */
    private static boolean retenir(String ligne, Map<String, String> intitules, Map<String, Set<String>> appellations) {
        if (ligne.isBlank()) {
            return true;
        }
        String[] colonnes = ligne.split(";", -1);
        if (ligne.length() > LONGUEUR_LIGNE_MAX || colonnes.length != COLONNES) {
            return false;
        }
        String code = colonnes[0].strip();
        String intitule = colonnes[1].strip();
        if (!CODE_ROME.matcher(code).matches() || intitule.isEmpty()) {
            return false;
        }
        intitules.putIfAbsent(code, intitule);
        String appellation = colonnes[2].strip();
        if (!appellation.isEmpty()) {
            appellations.computeIfAbsent(code, nouveau -> new LinkedHashSet<>()).add(appellation);
        }
        return true;
    }

    private static String sansBom(String ligne) {
        return !ligne.isEmpty() && ligne.charAt(0) == BOM ? ligne.substring(1) : ligne;
    }
}
