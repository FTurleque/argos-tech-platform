package io.argos.regintel;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.argos.catalog.dictionnaire.LectureDomaines;
import io.argos.aigateway.ReponseIa;
import io.argos.commun.ContexteBase;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.commun.Page;
import io.argos.commun.Pagination;

/**
 * Lecture des fiches d'analyse sous la RLS (REG-05, REG-07) et implémentation du point d'extension
 * {@link FichesReglementaires} du serveur MCP.
 *
 * <p>Chaque lecture s'exécute sous le rôle {@code argos_app} avec le compte de l'appelant
 * ({@link ContexteBase}) : la base ne restitue que les fiches des espaces dont il est membre, et une
 * fiche non validée seulement aux experts de ses domaines (politique {@code fiche_reglementaire_lecture},
 * migration V16). Aucun filtre applicatif ne remplace cette garantie.
 *
 * <p>Les textes officiels sont des données publiques : {@link #extraitsDesTextes} les lit avec le compte de connexion,
 * sans contexte d'appelant.
 */
@ApplicationScoped
public class FichesEnBase implements FichesReglementaires {

    /** Nombre maximal de fiches restituées par une liste. */
    public static final int LIMITE_MAX = 200;

    static final String COLONNES_FICHE = """
            f.id, f.espace_id, f.etat_validation, f.etat_suivi, f.resume, f.resume_origine, f.date_effet,
            f.date_effet_origine, f.date_effet_ia, f.articles_modifies, f.demande_url, f.demande_forge, f.demande_etat,
            f.decide_le, argos_expert_fiche(f.id),
            t.id, t.identifiant, t.nature, t.numero, t.nor, t.ministere, t.titre, t.date_publication, t.date_signature,
            t.date_effet, t.motif_date_effet, t.codes_ids, t.codes_libelles, t.articles_modifies, t.extrait,
            t.archive, t.collecte_le""";

    /** Jointure et filtre d'une liste de fiches selon des {@link Criteres} ; chaque critère absent est ignoré. */
    private static final String FILTRE = """
             FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id
            WHERE (CAST(? AS uuid) IS NULL OR f.espace_id = ?)
              AND (CAST(? AS varchar) IS NULL OR f.etat_validation = ?)
              AND (CAST(? AS varchar) IS NULL OR EXISTS (SELECT 1 FROM fiche_domaine fd
                                                   WHERE fd.fiche_id = f.id AND fd.domaine = ?))
              AND (CAST(? AS date) IS NULL OR f.date_effet >= ?)
              AND (CAST(? AS date) IS NULL OR f.date_effet <= ?)
            """;

    /** Fiches datées seulement : le calendrier ne montre pas une date d'effet à confirmer. */
    private static final String DATES = " AND f.date_effet IS NOT NULL";

    /** Fiches validées des espaces donnés, sous la RLS : préfixe et décompte de « Ma veille ». */
    private static final String VALIDEES_DES_ESPACES = """
             FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id
            WHERE f.espace_id = ANY (?) AND f.etat_validation = 'VALIDEE'
            """;

    private static final String FICHE_PAR_ID = "SELECT " + COLONNES_FICHE
            + " FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id WHERE f.id = ?";

    /** Critères d'une liste de fiches ; chaque critère est facultatif. */
    public record Criteres(UUID espace, String domaine, String etatValidation, LocalDate effetDepuis,
            LocalDate effetJusqua, int limite) {
    }

    @Inject
    LectureDomaines domainesMetier;

    @Inject
    ContexteBase base;

    @Inject
    Jdbc jdbc;

    @ConfigProperty(name = "argos.reglementaire.legifrance.url")
    String legifrance;

    // ------------------------------------------------------------------ lectures d'un membre

    /** Fiches visibles du compte selon les critères, des plus récentes aux plus anciennes publications. */
    public List<FicheAnalyse> lister(UUID compte, Criteres criteres) {
        return base.executer(new Contexte(compte, null, null), connexion -> lister(connexion, criteres));
    }

    /**
     * Page du calendrier des entrées en vigueur (REG-07, REG-11) : fiches validées, visibles du compte, dont la date
     * d'effet est comprise entre les bornes, dans l'ordre chronologique puis de la référence du texte, avec leur nombre
     * exact compté par la base.
     */
    public Page<FicheAnalyse> calendrier(UUID compte, UUID espace, LocalDate depuis, LocalDate jusqua, Pagination pagination) {
        Criteres criteres = new Criteres(espace, null, "VALIDEE", depuis, jusqua, pagination.taille());
        return base.executer(new Contexte(compte, null, null), connexion -> {
            List<Object> valeurs = valeursDuFiltre(criteres);
            long total = Jdbc.unique(connexion, "SELECT count(*)" + FILTRE + DATES, Jdbc.parametres(valeurs.toArray()),
                    resultat -> resultat.getLong(1)).orElse(0L);
            valeurs.add(pagination.taille());
            valeurs.add(pagination.decalage());
            List<FicheAnalyse> lues = Jdbc.lister(connexion, "SELECT " + COLONNES_FICHE + FILTRE + DATES
                    + " ORDER BY f.date_effet, t.identifiant, f.id LIMIT ? OFFSET ?", Jdbc.parametres(valeurs.toArray()),
                    resultat -> fiche(resultat, List.of(), List.of()));
            return Page.depuis(completer(connexion, lues, false), pagination, total);
        });
    }

    /** Fiche visible du compte, avec son historique. */
    public Optional<FicheAnalyse> detail(UUID compte, UUID fiche) {
        return base.executer(new Contexte(compte, null, null), connexion -> lire(connexion, fiche, true));
    }

    /** Espace d'une fiche existante, lu hors RLS : distingue une fiche inconnue d'une fiche hors périmètre. */
    public Optional<UUID> espaceDe(UUID fiche) {
        return jdbc.unique("SELECT espace_id FROM fiche_reglementaire WHERE id = ?", Jdbc.parametres(fiche),
                resultat -> resultat.getObject(1, UUID.class));
    }

    // ------------------------------------------------------------------ point d'extension MCP

    @Override
    public List<Fiche> fiches(UUID compte, Set<UUID> espaces, Optional<String> domaine) {
        if (espaces.isEmpty()) {
            return List.of();
        }
        // Fiches validées seulement, filtrées par la requête avant la limite : des fiches en attente ne
        // peuvent pas évincer de la liste les fiches diffusables (garde-fou VALIDATION_HUMAINE, MCP-07).
        List<FicheAnalyse> visibles = base.executer(new Contexte(compte, null, null), connexion -> {
            List<FicheAnalyse> toutes = new ArrayList<>();
            for (UUID espace : espaces) {
                toutes.addAll(lister(connexion, new Criteres(espace, domaine.orElse(null), "VALIDEE", null, null, LIMITE_MAX)));
            }
            return toutes;
        });
        return visibles.stream().filter(analyse -> espaces.contains(analyse.espaceId()))
                .sorted(java.util.Comparator.comparing((FicheAnalyse analyse) -> analyse.texte().datePublication()).reversed()
                        .thenComparing(analyse -> analyse.texte().identifiant()))
                .limit(LIMITE_MAX)
                .map(FichesEnBase::versFiche)
                .toList();
    }

    @Override
    public List<FicheDatee> premieres(UUID compte, Set<UUID> espaces, long nombre) {
        if (espaces.isEmpty() || nombre < 1) {
            return List.of();
        }
        return base.executer(new Contexte(compte, null, null), connexion -> Jdbc.lister(connexion,
                "SELECT f.id, f.espace_id, t.date_publication" + VALIDEES_DES_ESPACES
                        + " ORDER BY t.date_publication DESC, f.id LIMIT ?",
                Jdbc.parametres(new Jdbc.Tableau("uuid", espaces), nombre),
                resultat -> new FicheDatee(resultat.getObject(1, UUID.class), resultat.getObject(2, UUID.class),
                        resultat.getObject(3, LocalDate.class))));
    }

    @Override
    public long compter(UUID compte, Set<UUID> espaces) {
        if (espaces.isEmpty()) {
            return 0;
        }
        return base.executer(new Contexte(compte, null, null), connexion -> Jdbc.unique(connexion,
                "SELECT count(*)" + VALIDEES_DES_ESPACES, Jdbc.parametres(new Jdbc.Tableau("uuid", espaces)),
                resultat -> resultat.getLong(1)).orElse(0L));
    }

    @Override
    public Map<UUID, Fiche> designees(UUID compte, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<FicheAnalyse> lues = base.executer(new Contexte(compte, null, null), connexion -> completer(connexion,
                Jdbc.lister(connexion, "SELECT " + COLONNES_FICHE + """
                         FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id
                        WHERE f.id = ANY (?) AND f.etat_validation = 'VALIDEE'
                        """, Jdbc.parametres(new Jdbc.Tableau("uuid", new LinkedHashSet<>(ids))),
                        resultat -> fiche(resultat, List.of(), List.of())), false));
        Map<UUID, Fiche> fiches = new LinkedHashMap<>();
        lues.forEach(analyse -> fiches.put(analyse.id(), versFiche(analyse)));
        return fiches;
    }

    private static Fiche versFiche(FicheAnalyse analyse) {
        return new Fiche(analyse.id(), analyse.espaceId(),
                analyse.domaines().stream().map(FicheAnalyse.DomaineRattache::code).toList(),
                Etat.valueOf(analyse.etatValidation()), analyse.texte().titre(), analyse.texte().identifiant(),
                analyse.texte().nor(), analyse.resume(), analyse.texte().datePublication(), analyse.dateEffet(), "JORF",
                analyse.texte().lienPublie(), analyse.mentionIa(), analyse.mentionSource());
    }

    @Override
    public Map<String, String> extraitsDesTextes(Collection<String> references) {
        if (references.isEmpty()) {
            return Map.of();
        }
        return jdbc.lister("SELECT identifiant, extrait FROM texte_officiel WHERE identifiant = ANY (?)",
                        Jdbc.parametres(new Jdbc.Tableau("varchar", references)),
                        resultat -> Map.entry(resultat.getString(1), resultat.getString(2)))
                .stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    // ------------------------------------------------------------------ lecture commune

    List<FicheAnalyse> lister(Connection connexion, Criteres criteres) {
        List<Object> valeurs = valeursDuFiltre(criteres);
        valeurs.add(Math.max(1, Math.min(LIMITE_MAX, criteres.limite())));
        String sql = "SELECT " + COLONNES_FICHE + FILTRE + " ORDER BY t.date_publication DESC, t.identifiant LIMIT ?";
        return completer(connexion, Jdbc.lister(connexion, sql, Jdbc.parametres(valeurs.toArray()),
                resultat -> fiche(resultat, List.of(), List.of())), false);
    }

    /** Valeurs liées aux paramètres de {@link #FILTRE}, dans leur ordre. */
    private static List<Object> valeursDuFiltre(Criteres criteres) {
        return new ArrayList<>(Arrays.asList(criteres.espace(), criteres.espace(), criteres.etatValidation(),
                criteres.etatValidation(), criteres.domaine(), criteres.domaine(), criteres.effetDepuis(),
                criteres.effetDepuis(), criteres.effetJusqua(), criteres.effetJusqua()));
    }

    Optional<FicheAnalyse> lire(Connection connexion, UUID id, boolean avecHistorique) {
        return Jdbc.unique(connexion, FICHE_PAR_ID, Jdbc.parametres(id), resultat -> fiche(resultat, List.of(), List.of()))
                .map(lue -> completer(connexion, List.of(lue), avecHistorique).get(0));
    }

    private List<FicheAnalyse> completer(Connection connexion, List<FicheAnalyse> fiches, boolean avecHistorique) {
        if (fiches.isEmpty()) {
            return fiches;
        }
        Jdbc.Liaison parFiches = Jdbc.parametres(new Jdbc.Tableau("uuid", fiches.stream().map(FicheAnalyse::id).toList()));
        Map<UUID, List<FicheAnalyse.DomaineRattache>> domaines = domaines(connexion, fiches, parFiches);
        Map<UUID, List<FicheAnalyse.EvenementHistorique>> historiques =
                avecHistorique ? historiques(connexion, parFiches) : Map.of();
        List<FicheAnalyse> resultat = new ArrayList<>();
        for (FicheAnalyse analyse : fiches) {
            resultat.add(new FicheAnalyse(analyse.id(), analyse.espaceId(), analyse.texte(), analyse.etatValidation(),
                    analyse.etatSuivi(), analyse.libelleSuivi(), analyse.resume(), analyse.resumeOrigine(), analyse.mentionIa(),
                    analyse.dateEffet(), analyse.dateEffetOrigine(), analyse.dateEffetLibelle(), analyse.motifDateEffet(),
                    analyse.dateEffetIa(), analyse.articlesModifies(), domaines.getOrDefault(analyse.id(), List.of()),
                    analyse.demande(), analyse.decideLe(), analyse.peutExpertiser(), analyse.mentionValidation(),
                    analyse.mentionAvisJuridique(), analyse.mentionSource(),
                    historiques.getOrDefault(analyse.id(), List.of())));
        }
        return resultat;
    }

    /** Domaines rattachés à chaque fiche, avec les libellés publiés par {@code catalog} (ADR-0037). */
    private Map<UUID, List<FicheAnalyse.DomaineRattache>> domaines(Connection connexion, List<FicheAnalyse> fiches,
            Jdbc.Liaison parFiches) {
        Map<LectureDomaines.CodeDomaine, String> libelles = domainesMetier.libelles(connexion,
                fiches.stream().map(FicheAnalyse::espaceId).distinct().toList());
        Map<UUID, List<FicheAnalyse.DomaineRattache>> domaines = new LinkedHashMap<>();
        Jdbc.lister(connexion, """
                SELECT fd.fiche_id, fd.domaine, fd.espace_id, fd.origine, fd.confiance, fd.motif FROM fiche_domaine fd
                WHERE fd.fiche_id = ANY (?) ORDER BY fd.fiche_id, fd.domaine
                """, parFiches, lignes -> {
                    Integer confiance = lignes.getObject(5) == null ? null : lignes.getInt(5);
                    String libelle = libelles.get(
                            new LectureDomaines.CodeDomaine(lignes.getObject(3, UUID.class), lignes.getString(2)));
                    return Map.entry(lignes.getObject(1, UUID.class), new FicheAnalyse.DomaineRattache(lignes.getString(2),
                            libelle, lignes.getString(4), confiance, lignes.getString(6)));
                }).forEach(ligne -> domaines.computeIfAbsent(ligne.getKey(), ficheId -> new ArrayList<>()).add(ligne.getValue()));
        return domaines;
    }

    private static Map<UUID, List<FicheAnalyse.EvenementHistorique>> historiques(Connection connexion, Jdbc.Liaison parFiches) {
        Map<UUID, List<FicheAnalyse.EvenementHistorique>> historiques = new LinkedHashMap<>();
        Jdbc.lister(connexion, """
                SELECT fiche_id, action, detail::text, auteur, le FROM fiche_historique
                WHERE fiche_id = ANY (?) ORDER BY le, id
                """, parFiches, lignes -> Map.entry(lignes.getObject(1, UUID.class), new FicheAnalyse.EvenementHistorique(
                        lignes.getString(2), lignes.getString(3), lignes.getObject(4, UUID.class),
                        Conversions.instant(lignes, 5))))
                .forEach(ligne -> historiques.computeIfAbsent(ligne.getKey(), ficheId -> new ArrayList<>()).add(ligne.getValue()));
        return historiques;
    }

    private FicheAnalyse fiche(ResultSet resultat, List<FicheAnalyse.DomaineRattache> domaines,
            List<FicheAnalyse.EvenementHistorique> historique) throws SQLException {
        UUID id = resultat.getObject(1, UUID.class);
        UUID espace = resultat.getObject(2, UUID.class);
        String validation = resultat.getString(3);
        CycleVie.Etat suivi = CycleVie.Etat.valueOf(resultat.getString(4));
        String resume = resultat.getString(5);
        String resumeOrigine = resultat.getString(6);
        LocalDate effet = resultat.getObject(7, LocalDate.class);
        String effetOrigine = resultat.getString(8);
        LocalDate effetIa = resultat.getObject(9, LocalDate.class);
        List<String> articles = TextesOfficiels.tableau(resultat.getArray(10));
        String demandeUrl = resultat.getString(11);
        String demandeForge = resultat.getString(12);
        String demandeEtat = resultat.getString(13);
        Instant decide = Conversions.instant(resultat, 14);
        boolean expert = resultat.getBoolean(15);
        TexteOfficiel texteOfficiel = TextesOfficiels.texte(resultat, 16);
        LocalDate miseAJour = FicheAnalyse.dateMiseAJour(resultat.getString(31), Conversions.instant(resultat, 32));
        String base = legifrance.replaceAll("/+$", "");
        FicheAnalyse.Texte texte = new FicheAnalyse.Texte(texteOfficiel.identifiant(), texteOfficiel.nature(),
                texteOfficiel.numero(), texteOfficiel.nor(), texteOfficiel.ministere(), texteOfficiel.titre(),
                texteOfficiel.datePublication(), texteOfficiel.codes(), base + "/jorf/id/" + texteOfficiel.identifiant(),
                base + "/loda/id/" + texteOfficiel.identifiant());
        String mentionValidation = switch (validation) {
            case "VALIDEE" -> FicheAnalyse.MENTION_VALIDEE;
            case "REJETEE" -> "rejetée par l'expert métier : non diffusée";
            default -> "en attente de validation par l'expert métier : non diffusée";
        };
        String motif = "TEXTE".equals(effetOrigine) ? texteOfficiel.motifDateEffet()
                : "EXPERT".equals(effetOrigine) ? "date corrigée par l'expert métier" : null;
        return new FicheAnalyse(id, espace, texte, validation, suivi, CycleVie.libelle(suivi), resume, resumeOrigine,
                "IA".equals(resumeOrigine) ? ReponseIa.MENTION : null, effet, effetOrigine,
                effet == null ? DatesTexte.DATE_A_CONFIRMER : effet.toString(), motif, effetIa, articles, domaines,
                demandeUrl == null ? null : new FicheAnalyse.Demande(demandeUrl, demandeForge, demandeEtat),
                decide, expert, mentionValidation, FicheAnalyse.AVIS_JURIDIQUE,
                FicheAnalyse.mentionSource(miseAJour), historique);
    }
}
