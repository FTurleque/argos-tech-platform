package io.argos.signal.web;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.catalog.sujet.FicheSujet;
import io.argos.commun.Jdbc;
import io.quarkus.narayana.jta.QuarkusTransaction;

/**
 * Rangement automatique des sources web dans un thème (WEB-11) : applique la règle {@link Rangement#attribuer} une seule
 * fois à chaque source, à son ajout ou à la reprise des sources existantes.
 *
 * <p>La reprise n'émet aucune requête : au démarrage, {@link #reprendre} range les sources des sujets ; un autre flux attend
 * sa collecte suivante, qui lit sa catégorie ({@link #completer}). Une source est à ranger tant que sa provenance est
 * {@code A_RANGER} et qu'elle n'a pas de thème (migration V58) : chaque écriture le revérifie en base, un thème choisi ou
 * retiré à la main n'est donc jamais remplacé, même pendant une reprise. Ces écritures se font hors contexte utilisateur.
 */
@ApplicationScoped
public class RangementAutomatique {

    private static final Logger LOG = Logger.getLogger(RangementAutomatique.class);

    /**
     * Bilan de la reprise au démarrage.
     *
     * @param parSujet  sources rangées sous le libellé d'un sujet
     * @param sansTheme pages surveillées, qui ne déclarent aucune catégorie, laissées sans thème
     * @param enAttente flux dont la catégorie sera lue à leur collecte suivante
     */
    record Bilan(int parSujet, int sansTheme, long enAttente) {
    }

    @Inject
    CatalogueSujets catalogue;

    @Inject
    Jdbc jdbc;

    /** Libellés des sujets publiés, par adresse canonique de leurs sources éditoriales. */
    private final Map<String, List<String>> sujetsParAdresse = new HashMap<>();

    /** Sources reprises par leur collecte depuis la dernière ligne de journal : rangées, puis laissées sans thème. */
    private final AtomicInteger rangeesParCollecte = new AtomicInteger();
    private final AtomicInteger sansThemeParCollecte = new AtomicInteger();

    @PostConstruct
    void indexerLesSujets() {
        for (CatalogueSujets.SourceDesignee designee : catalogue.sourcesDesignees()) {
            sujetsParAdresse.computeIfAbsent(Deduplication.adresse(designee.source().adresse()), adresse -> new ArrayList<>())
                    .addAll(libelles(designee.sujets()));
        }
    }

    private List<String> libelles(Collection<String> sujets) {
        return sujets.stream().flatMap(sujet -> catalogue.trouver(sujet).stream()).map(FicheSujet::libelle).toList();
    }

    /** Thème d'une source éditoriale du catalogue : le libellé du premier de ses sujets, nul si aucun n'est publié. */
    String themeDesSujets(Collection<String> sujets) {
        return Rangement.attribuer(libelles(sujets), null).orElse(null);
    }

    /** Thème que la règle donne à une source d'adresse canonique et de catégorie données, sans écriture. */
    Optional<String> pour(String adresse, String categorie) {
        return Rangement.attribuer(sujetsParAdresse.getOrDefault(adresse, List.of()), categorie);
    }

    /**
     * Applique la règle à une source collectée dont le contenu vient d'être lu, si elle est encore à ranger ; sans effet
     * sinon.
     */
    @Transactional
    void completer(UUID sourceId, String adresse, String categorie) {
        String theme = pour(adresse, categorie).orElse(null);
        int traitees = jdbc.modifier("""
                UPDATE source_web SET theme = ?, theme_provenance = 'AUTOMATIQUE'
                WHERE id = ? AND theme_provenance = 'A_RANGER' AND theme IS NULL
                """, Jdbc.parametres(theme, sourceId));
        (theme == null ? sansThemeParCollecte : rangeesParCollecte).addAndGet(traitees);
    }

    /** Journalise le nombre de sources reprises par leur collecte depuis l'appel précédent ; rien s'il n'y en a aucune. */
    void journaliserLesCollectes() {
        int rangees = rangeesParCollecte.getAndSet(0);
        int sansTheme = sansThemeParCollecte.getAndSet(0);
        if (rangees + sansTheme > 0) {
            LOG.infof("rangement automatique à la collecte : %d source(s) rangée(s), %d laissée(s) sans thème", rangees, sansTheme);
        }
    }

    /**
     * Reprise des sources personnelles et d'espace à ranger : celles d'un sujet reçoivent son libellé, les autres pages
     * restent sans thème, les autres flux attendent leur collecte suivante. Rejouée, elle ne touche aucune source déjà traitée.
     */
    Bilan reprendre() {
        return QuarkusTransaction.requiringNew().call(this::rangerLesSourcesExistantes);
    }

    private Bilan rangerLesSourcesExistantes() {
        List<String> adresses = new ArrayList<>();
        List<String> themes = new ArrayList<>();
        for (String adresse : sujetsParAdresse.keySet()) {
            pour(adresse, null).ifPresent(theme -> {
                adresses.add(adresse);
                themes.add(theme);
            });
        }
        int parSujet = jdbc.modifier("""
                UPDATE source_web s SET theme = sujet.theme, theme_provenance = 'AUTOMATIQUE'
                FROM unnest(?::text[], ?::text[]) AS sujet (adresse, theme)
                WHERE s.adresse = sujet.adresse AND s.portee <> 'CATALOGUE'
                  AND s.theme_provenance = 'A_RANGER' AND s.theme IS NULL
                """, Jdbc.parametres(new Jdbc.Tableau("text", adresses), new Jdbc.Tableau("text", themes)));
        int sansTheme = jdbc.modifier("""
                UPDATE source_web SET theme_provenance = 'AUTOMATIQUE'
                WHERE type = 'PAGE' AND portee <> 'CATALOGUE' AND theme_provenance = 'A_RANGER' AND theme IS NULL
                """, Jdbc.sansParametre());
        long enAttente = jdbc.unique("""
                SELECT count(*) FROM source_web
                WHERE portee <> 'CATALOGUE' AND theme_provenance = 'A_RANGER' AND theme IS NULL
                """, Jdbc.sansParametre(), resultat -> resultat.getLong(1)).orElse(0L);
        return new Bilan(parSujet, sansTheme, enAttente);
    }
}
