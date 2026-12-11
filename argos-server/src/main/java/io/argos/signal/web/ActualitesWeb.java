package io.argos.signal.web;

import java.sql.Connection;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.ContexteBase;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.commun.Page;
import io.argos.commun.Pagination;

/**
 * Restitution des actualités web (WEB-01-S1, WEB-04, WEB-05) sous le rôle {@code argos_app} avec le
 * compte de l'appelant : une actualité n'est visible que dans son périmètre (son propriétaire, les
 * membres de son espace, ou, pour le catalogue, les comptes qui suivent un sujet de sa source) et par
 * une source visible ; seules les sources visibles sont citées.
 *
 * <p>Un article reçu dans plusieurs périmètres visibles de l'appelant (son périmètre personnel et
 * ses espaces) y a une ligne par périmètre, de même empreinte ; il est restitué une fois, avec les
 * citations de toutes ces lignes. La ligne restituée est celle d'un espace de préférence, puis la
 * plus ancienne reçue.
 *
 * <p>Le contenu collecté est une donnée externe non fiable (R-11) : il est rendu comme citation,
 * jamais comme consigne ; le résumé est un extrait déterministe, sans interprétation.
 */
@ApplicationScoped
public class ActualitesWeb {

    /** Source qui a cité l'actualité. */
    public record Citation(UUID sourceId, String libelle, String portee, String lien) {
    }

    /** Contenu externe cité tel quel, marqué non fiable (WEB-04). */
    public record ContenuExterne(String texte, String nature, boolean fiable) {

        static ContenuExterne depuis(String texte) {
            return new ContenuExterne(texte, NATURE, false);
        }
    }

    /** Résumé déterministe : extrait du contenu externe, jamais une instruction exécutée. */
    public record Resume(String methode, ContenuExterne extrait) {
    }

    /** Actualité restituée une seule fois, avec toutes ses sources visibles. */
    public record Actualite(UUID id, String type, String titre, String lien, Instant publieLe, Instant recuLe,
            ContenuExterne contenu, List<Citation> sources) {
    }

    /** Détail d'une actualité et son résumé. */
    public record Detail(Actualite actualite, Resume resume) {
    }

    /** Nature du contenu collecté : citation externe, non fiable. */
    public static final String NATURE = "CITATION_EXTERNE";
    public static final String METHODE_RESUME = "EXTRAIT_V1";
    static final int RESUME_MAX = 280;

    @Inject
    ContexteBase base;

    /** Thème d'« Actualités » (PRF-20) et nombre de ses actualités visibles. */
    public record ThemeActualites(String theme, long total) {
    }

    /**
     * Actualités visibles : une ligne par empreinte, celle d'un espace de préférence puis la plus ancienne reçue. Le
     * paramètre est le filtre du périmètre, posé sur la table {@code actualite} aliasée {@code a}.
     */
    private static final String VISIBLES_DEDOUBLONNEES = """
            SELECT r.id, r.type, r.titre, r.lien, r.publie_le, r.recu_le, r.texte, r.empreinte FROM (
                SELECT DISTINCT ON (a.empreinte) a.id, a.type, a.titre, a.lien, a.publie_le, a.recu_le, a.texte,
                       a.empreinte
                FROM actualite a WHERE %s
                ORDER BY a.empreinte, (a.espace_id IS NULL), a.recu_le, a.id) r
            ORDER BY coalesce(r.publie_le, r.recu_le) DESC, r.id""";

    /** Actualités visibles du compte, les plus récentes d'abord ; filtrées sur un espace s'il est donné. */
    public List<Actualite> lister(UUID compteId, UUID espaceId, int limite) {
        int limiteBornee = Math.min(Math.max(limite, 1), 200);
        String sql = VISIBLES_DEDOUBLONNEES.formatted("(?::uuid IS NULL OR a.espace_id = ?::uuid)") + " LIMIT ?";
        return base.executer(new Contexte(compteId, null, null), connexion -> completer(connexion, lire(connexion, sql, requete -> {
            requete.setObject(1, espaceId, Types.OTHER);
            requete.setObject(2, espaceId, Types.OTHER);
            requete.setInt(3, limiteBornee);
        })));
    }

    /**
     * Thème de chaque actualité visible, par empreinte : celui de la source visible qui l'a citée la première, une
     * actualité reçue par deux sources de thèmes différents relevant du seul thème de la première (PRF-13-S3). L'ordre
     * des citations est celui de {@link #completer}. Le thème est nul quand cette source n'en a pas, ou que son thème se
     * confond avec le nom réservé {@link NomsDeTheme#SANS_THEME} (premier paramètre de la requête : tableau des thèmes
     * rangés concernés, {@link #themesValantSansTheme}), ce qui vaut l'absence de thème.
     */
    private static final String THEMES_DES_ACTUALITES = """
            WITH thematisees AS (
                SELECT DISTINCT ON (a.empreinte) a.empreinte,
                       CASE WHEN w.theme = ANY (?) THEN NULL ELSE w.theme END AS theme
                FROM actualite a
                JOIN actualite_source x ON x.actualite_id = a.id
                JOIN source_web w ON w.id = x.source_id
                ORDER BY a.empreinte, x.recu_le, w.id)
            """;

    /** Total d'un filtre de thème : la définition des thèmes, puis la condition posée sur {@code thematisees t}. */
    private static final String TOTAL_DU_FILTRE = "%sSELECT count(*) FROM thematisees t WHERE %s";

    /** Page d'un filtre de thème : la définition des thèmes, puis les actualités visibles du filtre. */
    private static final String PAGE_DU_FILTRE = "%s%s LIMIT ? OFFSET ?";

    private static final String ACTUALITES_DU_FILTRE = "a.empreinte IN (SELECT t.empreinte FROM thematisees t WHERE %s)";

    /** Totaux par thème, l'absence de thème (groupe nul) comprise, en dernier. */
    private static final String TOTAUX_PAR_THEME = """
            %sSELECT min(t.theme COLLATE "C"), count(*) FROM thematisees t
            GROUP BY lower(t.theme) ORDER BY lower(t.theme)""";

    /** Requêtes du total et de la page d'un filtre de thème. */
    private record RequetesDuFiltre(String total, String page) {

        static RequetesDuFiltre pour(String filtre) {
            return new RequetesDuFiltre(TOTAL_DU_FILTRE.formatted(THEMES_DES_ACTUALITES, filtre), PAGE_DU_FILTRE
                    .formatted(THEMES_DES_ACTUALITES, VISIBLES_DEDOUBLONNEES.formatted(ACTUALITES_DU_FILTRE.formatted(filtre))));
        }
    }

    /** Actualités d'un thème nommé, sans distinction de casse (second paramètre). */
    private static final RequetesDuFiltre REQUETES_DU_THEME_NOMME = RequetesDuFiltre.pour("lower(t.theme) = lower(?)");

    /** Actualités des sources sans thème (PRF-13-S5). */
    private static final RequetesDuFiltre REQUETES_SANS_THEME = RequetesDuFiltre.pour("t.theme IS NULL");

    /**
     * Thèmes des sources pour le sous-menu « Actualités » : les thèmes nommés non vides, et l'entrée
     * {@link NomsDeTheme#SANS_THEME} quand des actualités sont sans thème alors qu'au moins un thème est nommé.
     */
    public record ThemesDesSources(List<ThemeActualites> nommes, Optional<ThemeActualites> sansTheme) {
    }

    /**
     * Page des actualités visibles du compte, les plus récentes d'abord (page « Actualités », PRF-20) : toutes ses
     * sources, personnelles et d'espaces. {@code theme} nul : toutes les actualités ; sinon celles dont le thème est
     * {@code theme}, sans distinction de casse (PRF-13) ; {@link NomsDeTheme#SANS_THEME}, ou un nom qui se confond avec
     * lui : celles des sources sans thème (PRF-13-S5).
     */
    public Page<Actualite> page(UUID compteId, String theme, Pagination pagination) {
        if (theme != null) {
            return pageDuTheme(compteId, theme, pagination);
        }
        String sql = VISIBLES_DEDOUBLONNEES.formatted("TRUE") + " LIMIT ? OFFSET ?";
        return base.executer(new Contexte(compteId, null, null), connexion -> {
            long total = Jdbc.unique(connexion, "SELECT count(DISTINCT a.empreinte) FROM actualite a", Jdbc.sansParametre(),
                    resultat -> resultat.getLong(1)).orElse(0L);
            List<Actualite> actualites = completer(connexion, lire(connexion, sql, requete -> {
                requete.setInt(1, pagination.taille());
                requete.setLong(2, pagination.decalage());
            }));
            return Page.depuis(actualites, pagination, total);
        });
    }

    private Page<Actualite> pageDuTheme(UUID compteId, String theme, Pagination pagination) {
        boolean demandeSansTheme = NomsDeTheme.estSansTheme(theme);
        RequetesDuFiltre requetes = demandeSansTheme ? REQUETES_SANS_THEME : REQUETES_DU_THEME_NOMME;
        return base.executer(new Contexte(compteId, null, null), connexion -> {
            List<Object> valeursDuFiltre = new ArrayList<>(List.of(themesValantSansTheme(connexion)));
            if (!demandeSansTheme) {
                valeursDuFiltre.add(theme);
            }
            List<Object> valeursDeLaPage = new ArrayList<>(valeursDuFiltre);
            valeursDeLaPage.add(pagination.taille());
            valeursDeLaPage.add(pagination.decalage());
            long total = Jdbc.unique(connexion, requetes.total(), Jdbc.parametres(valeursDuFiltre.toArray()),
                    resultat -> resultat.getLong(1)).orElse(0L);
            List<Actualite> actualites = completer(connexion, lire(connexion, requetes.page(),
                    Jdbc.parametres(valeursDeLaPage.toArray())));
            return Page.depuis(actualites, pagination, total);
        });
    }

    /**
     * Thèmes non vides des actualités visibles du compte, avec leur nombre (sous-menu « Actualités », PRF-20, PRF-13) :
     * deux écritures d'un thème qui ne diffèrent que par la casse sont un seul thème, affiché sous l'écriture la plus
     * petite dans l'ordre des codes de caractères (majuscules avant minuscules), indépendante de la locale de la base.
     * Les actualités sans thème forment l'entrée {@link NomsDeTheme#SANS_THEME} (PRF-13-S5), absente sans thème nommé :
     * elle vaudrait alors « Toutes les actualités ».
     */
    public ThemesDesSources themes(UUID compteId) {
        List<ThemeActualites> lus = base.executer(new Contexte(compteId, null, null), connexion -> Jdbc.lister(connexion,
                TOTAUX_PAR_THEME.formatted(THEMES_DES_ACTUALITES), Jdbc.parametres(themesValantSansTheme(connexion)),
                resultat -> new ThemeActualites(resultat.getString(1), resultat.getLong(2))));
        List<ThemeActualites> nommes = lus.stream().filter(entree -> entree.theme() != null).toList();
        long sansTheme = lus.stream().filter(entree -> entree.theme() == null).mapToLong(ThemeActualites::total).sum();
        Optional<ThemeActualites> entreeSansTheme = nommes.isEmpty() || sansTheme == 0 ? Optional.empty()
                : Optional.of(new ThemeActualites(NomsDeTheme.SANS_THEME, sansTheme));
        return new ThemesDesSources(nommes, entreeSansTheme);
    }

    /**
     * Thèmes rangés des sources visibles du compte qui se confondent avec le nom réservé {@link NomsDeTheme#SANS_THEME}
     * ({@link NomsDeTheme#estSansTheme}) : ceux d'une source rangée avant que l'écriture ne les refuse. La forme canonique
     * se calcule ici, en Java, pour être celle de la lecture du filtre et du refus à l'écriture.
     */
    private static Jdbc.Tableau themesValantSansTheme(Connection connexion) {
        List<String> confondus = Jdbc.lister(connexion, "SELECT DISTINCT theme FROM source_web WHERE theme IS NOT NULL",
                Jdbc.sansParametre(), resultat -> resultat.getString(1)).stream().filter(NomsDeTheme::estSansTheme).toList();
        return new Jdbc.Tableau("text", confondus);
    }

    /**
     * Espace de l'actualité visible du compte, auquel un appel à l'IA est imputé ; vide pour une actualité personnelle
     * (au seul plafond de l'instance) ou invisible du compte.
     */
    public Optional<UUID> espaceImpute(UUID id, UUID compteId) {
        return base.executer(new Contexte(compteId, null, null), connexion -> Jdbc.unique(connexion,
                "SELECT espace_id FROM actualite WHERE id = ?", Jdbc.parametres(id),
                resultat -> Optional.ofNullable(resultat.getObject(1, UUID.class))).flatMap(espace -> espace));
    }

    public Optional<Detail> detail(UUID id, UUID compteId) {
        return base.executer(new Contexte(compteId, null, null), connexion -> completer(connexion, lire(connexion,
                "SELECT a.id, a.type, a.titre, a.lien, a.publie_le, a.recu_le, a.texte, a.empreinte FROM actualite a WHERE a.id = ?",
                Jdbc.parametres(id))).stream().findFirst()
                .map(actualite -> new Detail(actualite,
                        new Resume(METHODE_RESUME, ContenuExterne.depuis(extrait(actualite.contenu().texte()))))));
    }

    /** Premières phrases du texte, au plus {@value #RESUME_MAX} caractères. */
    static String extrait(String texte) {
        if (texte == null || texte.isBlank()) {
            return "";
        }
        String texteNettoye = texte.strip();
        if (texteNettoye.length() <= RESUME_MAX) {
            return texteNettoye;
        }
        int coupe = texteNettoye.lastIndexOf(". ", RESUME_MAX);
        return coupe > RESUME_MAX / 2 ? texteNettoye.substring(0, coupe + 1) : texteNettoye.substring(0, RESUME_MAX) + "…";
    }

    /** Actualité lue et son empreinte, qui regroupe les citations de tous les périmètres visibles. */
    private record Lue(Actualite actualite, String empreinte) {
    }

    /** Citation et empreinte de l'actualité qu'elle cite. */
    private record CitationLue(String empreinte, Citation citation) {
    }

    private static List<Lue> lire(Connection connexion, String sql, Jdbc.Liaison liaison) {
        return Jdbc.lister(connexion, sql, liaison, resultat -> new Lue(new Actualite(resultat.getObject(1, UUID.class),
                resultat.getString(2), resultat.getString(3), resultat.getString(4), Conversions.instant(resultat, 5),
                Conversions.instant(resultat, 6), ContenuExterne.depuis(resultat.getString(7)), new ArrayList<>()),
                resultat.getString(8)));
    }

    /** Ajoute les citations visibles de toutes les actualités visibles de même empreinte. */
    private static List<Actualite> completer(Connection connexion, List<Lue> lues) {
        if (lues.isEmpty()) {
            return List.of();
        }
        Map<String, List<Citation>> parEmpreinte = new LinkedHashMap<>();
        lues.forEach(lue -> parEmpreinte.put(lue.empreinte(), new ArrayList<>()));
        Jdbc.lister(connexion, """
                SELECT a.empreinte, w.id, w.libelle, w.portee, x.lien FROM actualite_source x
                JOIN actualite a ON a.id = x.actualite_id
                JOIN source_web w ON w.id = x.source_id
                WHERE a.empreinte = ANY (?) ORDER BY x.recu_le, w.id
                """, Jdbc.parametres(new Jdbc.Tableau("bpchar", parEmpreinte.keySet())), resultat -> new CitationLue(resultat.getString(1),
                new Citation(resultat.getObject(2, UUID.class), resultat.getString(3), resultat.getString(4),
                        resultat.getString(5))))
                .forEach(citee -> parEmpreinte.get(citee.empreinte()).add(citee.citation()));
        return lues.stream().map(lue -> {
            Actualite actualite = lue.actualite();
            return new Actualite(actualite.id(), actualite.type(), actualite.titre(), actualite.lien(), actualite.publieLe(),
                    actualite.recuLe(), actualite.contenu(), List.copyOf(parEmpreinte.get(lue.empreinte())));
        }).toList();
    }
}
