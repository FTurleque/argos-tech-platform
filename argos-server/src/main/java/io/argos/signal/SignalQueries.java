package io.argos.signal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;


import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.catalog.PackageKey;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Consultation des signaux de sécurité. Les signaux sont globaux (ADR-0016) : aucune donnée
 * d'espace n'est exposée ici.
 */
@ApplicationScoped
public class SignalQueries {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Colonnes d'une vue de signal ({@link #view(ResultSet)}), sans clause {@code WHERE} ; la colonne du résumé est à poser. */
    private static final String MODELE_VUE = """
            SELECT id, source, external_id, title, %s, severity, published_at, modified_at, collected_at,
                   current_version_id, affected::text,
                   ARRAY(SELECT alias FROM signal_alias a WHERE a.signal_id = s.id ORDER BY alias)
            FROM signal s""";
    private static final String VUE = MODELE_VUE.formatted("summary");
    /** Même vue sans le résumé, que la base ne transmet pas ({@link Resume#OMIS}). */
    private static final String VUE_SANS_RESUME = MODELE_VUE.formatted("NULL::text");

    /**
     * Résumé d'une vue de signal : complet, ou omis pour un lecteur qui n'en garde que l'extrait du texte réduit
     * ({@link #debutsDesTextesReduits}) et ne doit pas faire transmettre des textes de plusieurs dizaines de milliers de
     * caractères (PRF-07-S4).
     */
    public enum Resume {
        COMPLET,
        OMIS
    }
    private static final TypeReference<List<AffectedPackage>> AFFECTED = new TypeReference<>() {
    };

    /**
     * Correspondances indicatives technologie → écosystèmes, utilisées par les filtres de veille
     * tant que le référentiel technologique ({@code catalog}) n'existe pas.
     */
    private static final Map<String, Set<String>> TECHNOLOGY_ECOSYSTEMS = Map.ofEntries(
            Map.entry("rust", Set.of("crates.io")), Map.entry("java", Set.of("maven")),
            Map.entry("javascript", Set.of("npm")), Map.entry("node", Set.of("npm")),
            Map.entry("typescript", Set.of("npm")), Map.entry("python", Set.of("pypi")),
            Map.entry("go", Set.of("go")), Map.entry(".net", Set.of("nuget")), Map.entry("php", Set.of("packagist")),
            Map.entry("ruby", Set.of("rubygems")));

    /**
     * Écosystèmes de paquets associés à une technologie (minuscules), selon la même correspondance
     * que les filtres de veille ; la technologie elle-même à défaut.
     */
    public static Set<String> ecosystemsOf(String technology) {
        String tech = technology.toLowerCase(Locale.ROOT).trim();
        return TECHNOLOGY_ECOSYSTEMS.getOrDefault(tech, Set.of(tech));
    }

    /**
     * Termes comparés au type de PURL et au nom des paquets affectés pour une technologie
     * (minuscules) : la technologie et, si c'est un écosystème connu, son type de PURL.
     */
    public static Set<String> technologyTerms(String technology) {
        String tech = technology.toLowerCase(Locale.ROOT).trim();
        Set<String> terms = new java.util.LinkedHashSet<>();
        terms.add(tech);
        PackageKey.typeOfEcosystem(tech).ifPresent(terms::add);
        return terms;
    }

    /** Signal et sa provenance (COL-02-S1). */
    public record SignalView(UUID id, String source, String externalId, String title, String summary, String severity,
            Instant publishedAt, Instant modifiedAt, Instant collectedAt, UUID currentVersionId, List<String> aliases,
            List<AffectedPackage> affected) {
    }

    /** Version historisée d'un avis (COL-03-S2). */
    public record SignalVersionView(UUID id, int versionNo, String contentHash, Instant sourceModifiedAt,
            Instant collectedAt) {
    }

    /** Critères de veille appliqués aux signaux (ABO-04). */
    public record Criteria(Set<String> technologies, Set<String> packages, Set<String> sources) {
    }

    @Inject
    Jdbc jdbc;

    @Transactional
    public Optional<SignalView> find(UUID id) {
        return jdbc.unique(VUE + " WHERE id = ?", Jdbc.parametres(id), SignalQueries::view);
    }

    /**
     * Signaux désignés, lus en une seule requête (lecture groupée : la restitution de la veille ne lit pas les
     * signaux un par un, changement {@code optimiser-ma-veille}). Chaque vue est identique à celle de
     * {@link #find(UUID)} ; un identifiant inconnu est absent du résultat. Ordre du résultat : celui des
     * identifiants donnés.
     */
    @Transactional
    public Map<UUID, SignalView> findAll(Collection<UUID> ids) {
        return findAll(ids, Resume.COMPLET);
    }

    /** Signaux désignés, comme {@link #findAll(Collection)}, avec ou sans leur résumé. */
    @Transactional
    public Map<UUID, SignalView> findAll(Collection<UUID> ids, Resume resume) {
        Map<UUID, SignalView> lus = new HashMap<>();
        if (ids.isEmpty()) {
            return new LinkedHashMap<>();
        }
        String vue = switch (resume) {
            case COMPLET -> VUE;
            case OMIS -> VUE_SANS_RESUME;
        };
        jdbc.lister(vue + " WHERE id = ANY (?)",
                Jdbc.parametres(new Jdbc.Tableau("uuid", new LinkedHashSet<>(ids))), SignalQueries::view)
                .forEach(signal -> lus.put(signal.id(), signal));
        Map<UUID, SignalView> ordonnes = new LinkedHashMap<>();
        for (UUID id : ids) {
            SignalView signal = lus.get(id);
            if (signal != null) {
                ordonnes.putIfAbsent(id, signal);
            }
        }
        return ordonnes;
    }

    /**
     * Débuts des textes réduits des signaux désignés ({@link TexteSource#reduire}), lus en une seule requête, assez longs
     * pour couper un extrait de {@code longueurExtrait} caractères : la base ne transmet que les {@code longueurExtrait + 1}
     * premiers caractères du texte réduit enregistré (PRF-07-S4). Un signal dont le texte réduit n'est pas encore
     * enregistré ({@link RepriseTextesAvis}) reçoit le texte réduit calculé sur les premiers caractères de son résumé, ceux
     * que l'analyse lit ; un signal inconnu est absent du résultat.
     */
    @Transactional
    public Map<UUID, String> debutsDesTextesReduits(Collection<UUID> ids, int longueurExtrait) {
        Map<UUID, String> textes = new HashMap<>();
        if (ids.isEmpty()) {
            return textes;
        }
        jdbc.lister("""
                SELECT id, left(summary_reduit, ?), CASE WHEN summary_reduit IS NULL THEN left(summary, ?) END
                FROM signal WHERE id = ANY (?)
                """, Jdbc.parametres(longueurExtrait + 1, TexteSource.ENTREE_MAX + 1,
                        new Jdbc.Tableau("uuid", new LinkedHashSet<>(ids))),
                SignalQueries::debutDuTexteReduit)
                .forEach(ligne -> textes.put(ligne.getKey(), ligne.getValue()));
        return textes;
    }

    @Transactional
    public List<SignalVersionView> versions(UUID signalId) {
        return jdbc.lister("""
                SELECT id, version_no, content_hash, source_modified_at, collected_at FROM signal_version
                WHERE signal_id = ? ORDER BY version_no
                """, Jdbc.parametres(signalId), resultat -> new SignalVersionView(resultat.getObject(1, UUID.class),
                resultat.getInt(2), resultat.getString(3).trim(), Conversions.instant(resultat, 4),
                Conversions.instant(resultat, 5)));
    }

    /** Contenu brut reçu pour une version du signal (COL-02). */
    @Transactional
    public Optional<String> rawContent(UUID signalId, UUID versionId) {
        return jdbc.unique("SELECT raw_content FROM signal_version WHERE signal_id = ? AND id = ?",
                Jdbc.parametres(signalId, versionId), resultat -> resultat.getString(1));
    }

    /** Signaux dont un paquet affecté a l'une des clés données. */
    @Transactional
    public List<UUID> signalsAffecting(Collection<String> packageKeys) {
        if (packageKeys.isEmpty()) {
            return List.of();
        }
        return jdbc.lister("SELECT DISTINCT signal_id FROM signal_package WHERE package_key = ANY (?)",
                Jdbc.parametres(new Jdbc.Tableau("varchar", packageKeys)), resultat -> resultat.getObject(1, UUID.class));
    }

    /** Identifiants CVE référencés par les alias d'un signal (enrichissement, COL-04). */
    @Transactional
    public List<String> cveAliases(UUID signalId) {
        return jdbc.lister("""
                SELECT alias FROM signal_alias WHERE signal_id = ? AND alias LIKE 'CVE-%'
                UNION SELECT external_id FROM signal WHERE id = ? AND external_id LIKE 'CVE-%' ORDER BY 1
                """, Jdbc.parametres(signalId, signalId), resultat -> resultat.getString(1));
    }

    /** Vrai si un alias du signal est un identifiant CVE (mise en file de l'enrichissement). */
    @Transactional
    public boolean porteAliasCve(UUID signalId) {
        return jdbc.unique("SELECT 1 FROM signal_alias WHERE signal_id = ? AND alias LIKE 'CVE-%' LIMIT 1",
                Jdbc.parametres(signalId), resultat -> resultat.getInt(1)).isPresent();
    }

    /**
     * Signaux qui portent un alias CVE, par identifiant croissant après {@code apres}, au plus {@code nombre}
     * (parcours par pages du rattrapage d'enrichissement).
     */
    @Transactional
    public List<UUID> signauxAvecAliasCve(UUID apres, int nombre) {
        return jdbc.lister("""
                SELECT DISTINCT signal_id FROM signal_alias WHERE alias LIKE 'CVE-%' AND signal_id > ?
                ORDER BY signal_id LIMIT ?
                """, Jdbc.parametres(apres, nombre), resultat -> resultat.getObject(1, UUID.class));
    }

    /** Signaux correspondant à au moins un critère de veille, du plus récent au plus ancien, avec ou sans résumé. */
    @Transactional
    public List<SignalView> search(Criteria criteria, int limit, Resume resume) {
        Set<String> ecosystems = new java.util.HashSet<>();
        Set<String> types = new java.util.HashSet<>();
        Set<String> names = new java.util.HashSet<>();
        for (String technologie : criteria.technologies()) {
            String tech = technologie.toLowerCase(Locale.ROOT).trim();
            ecosystems.addAll(TECHNOLOGY_ECOSYSTEMS.getOrDefault(tech, Set.of(tech)));
            PackageKey.typeOfEcosystem(tech).ifPresent(types::add);
            types.add(tech);
            names.add(tech);
        }
        Set<String> keys = new java.util.HashSet<>();
        for (String paquet : criteria.packages()) {
            keys.add(PackageKey.parse(paquet).map(PackageKey.Purl::key).orElse(paquet));
        }
        Set<String> sources = new java.util.HashSet<>();
        criteria.sources().forEach(source -> sources.add(source.toUpperCase(Locale.ROOT)));
        // Une sous-requête par critère, chacune sur son index (expressions de la migration V27, signal_package_key) ;
        // leur union désigne les signaux retenus, triés par date de modification puis identifiant.
        String sql = """
                SELECT s.id FROM signal s
                JOIN (SELECT p.signal_id FROM signal_package p WHERE lower(p.ecosystem) = ANY (?)
                      UNION SELECT p.signal_id FROM signal_package p WHERE split_part(substr(p.package_key, 5), '/', 1) = ANY (?)
                      UNION SELECT p.signal_id FROM signal_package p WHERE lower(regexp_replace(p.package_key, '^.*/', '')) = ANY (?)
                      UNION SELECT p.signal_id FROM signal_package p WHERE p.package_key = ANY (?)
                      UNION SELECT t.id FROM signal t WHERE t.source = ANY (?)) retenus ON retenus.signal_id = s.id
                ORDER BY s.modified_at DESC, s.id LIMIT ?
                """;
        List<UUID> ids = jdbc.lister(sql, Jdbc.parametres(new Jdbc.Tableau("varchar", ecosystems),
                new Jdbc.Tableau("varchar", types), new Jdbc.Tableau("varchar", names), new Jdbc.Tableau("varchar", keys),
                new Jdbc.Tableau("varchar", sources), limit), resultat -> resultat.getObject(1, UUID.class));
        return List.copyOf(findAll(ids, resume).values());
    }

    private List<UUID> findIds(String sql, Object... params) {
        return jdbc.lister(sql, Jdbc.parametres(params), resultat -> resultat.getObject(1, UUID.class));
    }

    /** Début du texte réduit enregistré, ou texte réduit calculé sur le début du résumé d'un signal pas encore repris. */
    private static Map.Entry<UUID, String> debutDuTexteReduit(ResultSet resultat) throws SQLException {
        String enregistre = resultat.getString(2);
        return Map.entry(resultat.getObject(1, UUID.class),
                enregistre != null ? enregistre : TexteSource.reduire(resultat.getString(3)));
    }

    private static SignalView view(ResultSet resultat) throws SQLException {
        List<AffectedPackage> affected;
        try {
            affected = MAPPER.readValue(resultat.getString(11), AFFECTED);
        } catch (JsonProcessingException erreur) {
            throw new IllegalStateException("paquets affectés illisibles", erreur);
        }
        String[] aliases = (String[]) resultat.getArray(12).getArray();
        return new SignalView(resultat.getObject(1, UUID.class), resultat.getString(2), resultat.getString(3), resultat.getString(4),
                resultat.getString(5), resultat.getString(6), Conversions.instant(resultat, 7), Conversions.instant(resultat, 8),
                Conversions.instant(resultat, 9), resultat.getObject(10, UUID.class), List.of(aliases), affected);
    }
}
