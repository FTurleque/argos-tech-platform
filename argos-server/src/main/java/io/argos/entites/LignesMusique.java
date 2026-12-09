package io.argos.entites;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.argos.entites.ElementEntite.Parution.Nature;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Edition;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Groupe;

/**
 * Parutions d'un artiste ou d'un label déduites de ce que MusicBrainz en dit (ENT-13 à ENT-16), sans accès à la source ni à
 * la base : un groupe de parutions dont l'artiste est le premier du crédit est sa parution ; un groupe qu'il partage ou
 * qu'un crédit de production, de composition ou d'arrangement lui attribue est une participation ; chaque édition est une
 * ligne. Une parution de label est un groupe dont une édition porte le label, daté de sa plus ancienne édition (F-Q52).
 * Chaque parution n'apparaît qu'une fois, selon sa clé d'unicité (INV-5, INV-6).
 */
final class LignesMusique {

    /** Pays d'un groupe de parutions, qui n'en a pas, et d'une édition dont MusicBrainz ne donne pas : le monde. */
    static final String PAYS_MONDE = "XW";

    /** Rôle d'un artiste invité sur un groupe de parutions signé par un autre. */
    static final String ROLE_INVITE = "INVITE";

    /** Genre d'une ligne d'édition. */
    static final String GENRE_EDITION = "EDITION";

    /**
     * Crédit d'un artiste sur un groupe de parutions, déduit de l'édition créditée.
     *
     * @param role   {@code PRODUCTION}, {@code COMPOSITION} ou {@code ARRANGEMENT}
     * @param groupe groupe de parutions de l'édition créditée
     */
    record Credite(String role, Groupe groupe) {
    }

    private LignesMusique() {
    }

    /** Parutions, participations et éditions de l'artiste. */
    static List<StockMusique.Ligne> artiste(String artiste, List<Groupe> groupes, List<Edition> editions,
            List<Credite> credits) {
        Map<String, StockMusique.Ligne> lignes = new LinkedHashMap<>();
        Set<String> propres = new HashSet<>();
        for (Groupe groupe : groupes) {
            if (groupe.type() == null || !groupe.artistes().contains(artiste)) {
                continue;
            }
            boolean principal = groupe.artistes().get(0).equals(artiste);
            ajouter(lignes, groupe(principal ? Nature.PARUTION : Nature.PARTICIPATION, groupe, principal ? "" : ROLE_INVITE,
                    DatesMusique.lire(groupe.date())));
            if (principal) {
                propres.add(groupe.mbid());
            }
        }
        for (Credite credit : credits) {
            if (credit.groupe().type() != null && !propres.contains(credit.groupe().mbid())) {
                ajouter(lignes, groupe(Nature.PARTICIPATION, credit.groupe(), credit.role(),
                        DatesMusique.lire(credit.groupe().date())));
            }
        }
        editions.forEach(edition -> ajouter(lignes, edition(edition)));
        return List.copyOf(lignes.values());
    }

    /** Parutions du label, une par groupe de ses éditions, datées de la plus ancienne, et ses éditions. */
    static List<StockMusique.Ligne> label(List<Edition> editions) {
        Map<String, StockMusique.Ligne> lignes = new LinkedHashMap<>();
        Map<String, Groupe> groupes = new LinkedHashMap<>();
        Map<String, DatesMusique.Date> premieres = new LinkedHashMap<>();
        for (Edition edition : editions) {
            Groupe groupe = edition.groupe();
            if (groupe == null || groupe.type() == null) {
                continue;
            }
            groupes.putIfAbsent(groupe.mbid(), groupe);
            DatesMusique.lire(edition.date()).ifPresent(date -> premieres.merge(groupe.mbid(), date,
                    (connue, nouvelle) -> nouvelle.jour().isBefore(connue.jour()) ? nouvelle : connue));
        }
        groupes.forEach((mbid, groupe) -> ajouter(lignes,
                groupe(Nature.PARUTION, groupe, "", Optional.ofNullable(premieres.get(mbid)))));
        editions.forEach(edition -> ajouter(lignes, edition(edition)));
        return List.copyOf(lignes.values());
    }

    private static StockMusique.Ligne groupe(Nature nature, Groupe groupe, String role, Optional<DatesMusique.Date> date) {
        return new StockMusique.Ligne(nature, groupe.mbid(), groupe.mbid(), role, PAYS_MONDE, groupe.type(), groupe.titre(),
                null, null, date.map(DatesMusique.Date::jour).orElse(null), date.map(DatesMusique.Date::precision).orElse(""));
    }

    private static StockMusique.Ligne edition(Edition edition) {
        Optional<DatesMusique.Date> date = DatesMusique.lire(edition.date());
        String pays = edition.pays() == null || edition.pays().isEmpty() ? PAYS_MONDE : edition.pays();
        return new StockMusique.Ligne(Nature.EDITION, edition.mbid(), edition.groupe() == null ? "" : edition.groupe().mbid(),
                "", pays, GENRE_EDITION, edition.titre(), edition.format(),
                edition.labels().isEmpty() ? null : edition.labels().get(0),
                date.map(DatesMusique.Date::jour).orElse(null), date.map(DatesMusique.Date::precision).orElse(""));
    }

    private static void ajouter(Map<String, StockMusique.Ligne> lignes, StockMusique.Ligne ligne) {
        lignes.putIfAbsent(String.join("|", ligne.nature().name(), ligne.reference(), ligne.role(), ligne.pays(),
                ligne.genre()), ligne);
    }

    /** Éditions retenues, une fois chacune : une édition rencontrée par plusieurs chemins n'est écrite qu'une fois. */
    static List<Edition> sansDoublon(List<Edition> editions) {
        Set<String> vues = new HashSet<>();
        List<Edition> uniques = new ArrayList<>();
        for (Edition edition : editions) {
            if (vues.add(edition.mbid())) {
                uniques.add(edition);
            }
        }
        return uniques;
    }
}
