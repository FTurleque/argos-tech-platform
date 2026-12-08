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
 * compte de l'appelant : une actualité n'est visible que dans son périmètre (son propriétaire, ou
 * les membres de son espace) et par une source visible ; seules les sources visibles sont citées.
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
     * Page des actualités visibles du compte, les plus récentes d'abord (page « Actualités », PRF-20) : toutes ses
     * sources, personnelles et d'espaces. {@code theme} nul : toutes les actualités. Aucune source n'a de thème tant que
     * WEB-08 n'est pas livré : un thème demandé n'a alors aucune actualité.
     */
    public Page<Actualite> page(UUID compteId, String theme, Pagination pagination) {
        if (theme != null) {
            return Page.depuis(List.of(), pagination, 0);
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

    /**
     * Thèmes non vides des actualités visibles du compte, avec leur nombre (sous-menu « Actualités », PRF-20). Aucune
     * source n'a de thème tant que WEB-08 n'est pas livré : la liste est vide.
     */
    public List<ThemeActualites> themes(UUID compteId) {
        return List.of();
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
