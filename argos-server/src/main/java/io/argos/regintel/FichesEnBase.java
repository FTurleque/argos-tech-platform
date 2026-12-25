package io.argos.regintel;

import java.sql.Connection;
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

import io.argos.commun.ContexteBase;
import io.argos.commun.ContexteBase.Contexte;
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

    private static final String COLONNES_FICHE = ConstructionFiches.COLONNES_FICHE;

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

    /**
     * Fiches d'une liste bornée par {@link Criteres#limite()} (REG-21).
     *
     * @param fiches    fiches restituées, au plus la limite demandée
     * @param restantes vrai quand d'autres fiches visibles du compte répondent aux critères
     */
    public record FichesBornees(List<FicheAnalyse> fiches, boolean restantes) {
    }

    @Inject
    ConstructionFiches construction;

    @Inject
    ContexteBase base;

    @Inject
    Jdbc jdbc;

    // ------------------------------------------------------------------ lectures d'un membre

    /**
     * Fiches visibles du compte selon les critères, des plus récentes aux plus anciennes publications (REG-21). La
     * lecture porte sur une ligne de plus que la limite, sous le contexte du compte : cette ligne, jamais restituée, dit
     * s'il reste des fiches visibles, sans les compter.
     */
    public FichesBornees lister(UUID compte, Criteres criteres) {
        int limite = limiteBornee(criteres);
        return base.executer(new Contexte(compte, null, null), connexion -> {
            List<FicheAnalyse> lues = lire(connexion, criteres, limite + 1);
            boolean restantes = lues.size() > limite;
            return new FichesBornees(construction.completer(connexion, restantes ? lues.subList(0, limite) : lues, false),
                    restantes);
        });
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
                    construction::fiche);
            return Page.depuis(construction.completer(connexion, lues, false), pagination, total);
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
        List<FicheAnalyse> lues = base.executer(new Contexte(compte, null, null), connexion -> construction.completer(connexion,
                Jdbc.lister(connexion, "SELECT " + COLONNES_FICHE + """
                         FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id
                        WHERE f.id = ANY (?) AND f.etat_validation = 'VALIDEE'
                        """, Jdbc.parametres(new Jdbc.Tableau("uuid", new LinkedHashSet<>(ids))),
                        construction::fiche), false));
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
        return construction.completer(connexion, lire(connexion, criteres, limiteBornee(criteres)), false);
    }

    /** Limite des critères, ramenée entre 1 et {@link #LIMITE_MAX}. */
    private static int limiteBornee(Criteres criteres) {
        return Math.max(1, Math.min(LIMITE_MAX, criteres.limite()));
    }

    /** Premières lignes de la liste, sans domaines ni historique, dans l'ordre des publications les plus récentes. */
    private List<FicheAnalyse> lire(Connection connexion, Criteres criteres, int lignes) {
        List<Object> valeurs = valeursDuFiltre(criteres);
        valeurs.add(lignes);
        String sql = "SELECT " + COLONNES_FICHE + FILTRE + " ORDER BY t.date_publication DESC, t.identifiant LIMIT ?";
        return Jdbc.lister(connexion, sql, Jdbc.parametres(valeurs.toArray()), construction::fiche);
    }

    /** Valeurs liées aux paramètres de {@link #FILTRE}, dans leur ordre. */
    private static List<Object> valeursDuFiltre(Criteres criteres) {
        return new ArrayList<>(Arrays.asList(criteres.espace(), criteres.espace(), criteres.etatValidation(),
                criteres.etatValidation(), criteres.domaine(), criteres.domaine(), criteres.effetDepuis(),
                criteres.effetDepuis(), criteres.effetJusqua(), criteres.effetJusqua()));
    }

    Optional<FicheAnalyse> lire(Connection connexion, UUID id, boolean avecHistorique) {
        return Jdbc.unique(connexion, FICHE_PAR_ID, Jdbc.parametres(id), construction::fiche)
                .map(lue -> construction.completer(connexion, List.of(lue), avecHistorique).get(0));
    }
}
