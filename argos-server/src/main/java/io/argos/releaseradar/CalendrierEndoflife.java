package io.argos.releaseradar;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.catalog.standard.ReferentielStandardsEnBase;
import io.argos.commun.Jdbc;

/**
 * Calendrier des sorties issu de la copie locale d'endoflife.date ({@link CyclesDeVie}). Une
 * technologie (clé PURL) est reliée à un produit endoflife.date par le référentiel des espaces
 * demandés, et seulement par eux ; un produit désigné directement (fiche de sujet) se lit sans référentiel
 * ({@link #echeancesProduits}).
 *
 * <p>Échéances produites pour chaque cycle : {@code SORTIE} (date de sortie de la branche),
 * {@code CORRECTIF} (date de la dernière version publiée) et {@code FIN_DE_SUPPORT}. Une version
 * appartient au cycle le plus long dont elle est égale ou qu'elle prolonge par « . » ou « - »
 * (version {@code 14.2} → cycle {@code 14}).
 */
@ApplicationScoped
public class CalendrierEndoflife implements CalendrierSorties {

    /** Identifiant court de la source, cité avec chaque échéance. */
    public static final String SOURCE = "endoflife.date";

    private record LigneCycle(String produit, String cycle, LocalDate sortie, LocalDate finSupport,
            String derniereVersion, LocalDate derniereVersionLe) {
    }

    @Inject
    DataSource dataSource;

    @Inject
    ReferentielStandardsEnBase referentiel;

    @Override
    public List<Echeance> echeances(Collection<String> cles, Set<UUID> espaces, LocalDate depuis, LocalDate jusqua) {
        Map<String, Set<String>> produitsParCle = produits(cles, espaces);
        Set<Echeance> echeances = new LinkedHashSet<>();
        Map<String, List<LigneCycle>> cycles = cycles(produitsParCle.values().stream().flatMap(Set::stream).toList());
        produitsParCle.forEach((cle, produits) -> {
            for (String produit : produits) {
                for (LigneCycle ligne : cycles.getOrDefault(produit, List.of())) {
                    echeancesDuCycle(ligne, depuis, jusqua).forEach(echeance -> echeances.add(
                            new Echeance(cle, echeance.version(), echeance.nature(), echeance.date(), SOURCE, echeance.note())));
                }
            }
        });
        return echeances.stream().sorted(Comparator.comparing(Echeance::date).thenComparing(Echeance::cle)
                .thenComparing(Echeance::version)).toList();
    }

    @Override
    public List<EcheanceProduit> echeancesProduits(Collection<String> produits, LocalDate depuis, LocalDate jusqua) {
        Set<String> demandes = new LinkedHashSet<>(produits);
        Set<EcheanceProduit> echeances = new LinkedHashSet<>();
        Map<String, List<LigneCycle>> cycles = cycles(demandes);
        for (String produit : demandes) {
            for (LigneCycle ligne : cycles.getOrDefault(produit, List.of())) {
                echeancesDuCycle(ligne, depuis, jusqua).forEach(echeance -> echeances.add(new EcheanceProduit(produit,
                        echeance.version(), echeance.nature(), echeance.date(), SOURCE, echeance.note())));
            }
        }
        return echeances.stream().sorted(Comparator.comparing(EcheanceProduit::date).thenComparing(EcheanceProduit::produit)
                .thenComparing(EcheanceProduit::version).thenComparing(EcheanceProduit::nature)).toList();
    }

    @Override
    public Optional<Echeance> finDeSupport(String cle, String version, Set<UUID> espaces) {
        if (cle == null || version == null || version.isBlank()) {
            return Optional.empty();
        }
        return finsDeSupport(List.of(cle), espaces).pour(cle, version);
    }

    @Override
    public FinsDeSupport finsDeSupport(Collection<String> cles, Set<UUID> espaces) {
        Map<String, Set<String>> produitsParCle = produits(cles, espaces);
        Map<String, List<LigneCycle>> cycles = cycles(produitsParCle.values().stream().flatMap(Set::stream).toList());
        return (cle, version) -> finDeSupport(cle, version, produitsParCle.getOrDefault(cle, Set.of()), cycles);
    }

    /** Fin de support du cycle le plus long auquel appartient la version, parmi les cycles des produits donnés. */
    private static Optional<Echeance> finDeSupport(String cle, String version, Set<String> produits,
            Map<String, List<LigneCycle>> cycles) {
        if (cle == null || version == null || version.isBlank()) {
            return Optional.empty();
        }
        return cycleLePlusLong(version, produits, cycles).filter(ligne -> ligne.finSupport() != null)
                .map(ligne -> new Echeance(cle, ligne.cycle(), Nature.FIN_DE_SUPPORT, ligne.finSupport(), SOURCE, null));
    }

    /** Cycle le plus long auquel appartient la version, parmi les cycles des produits donnés. */
    private static Optional<LigneCycle> cycleLePlusLong(String version, Set<String> produits,
            Map<String, List<LigneCycle>> cycles) {
        LigneCycle meilleur = null;
        for (String produit : produits) {
            for (LigneCycle ligne : cycles.getOrDefault(produit, List.of())) {
                if (appartient(version, ligne.cycle()) && (meilleur == null || ligne.cycle().length() > meilleur.cycle().length())) {
                    meilleur = ligne;
                }
            }
        }
        return Optional.ofNullable(meilleur);
    }

    /** Vrai si la version appartient au cycle : égale, ou prolongée par « . » ou « - ». */
    public static boolean appartient(String version, String cycle) {
        String versionNettoyee = version.strip();
        if (versionNettoyee.startsWith("v") || versionNettoyee.startsWith("V")) {
            versionNettoyee = versionNettoyee.substring(1);
        }
        return versionNettoyee.equals(cycle) || versionNettoyee.startsWith(cycle + ".") || versionNettoyee.startsWith(cycle + "-");
    }

    /** Échéance d'un cycle, avant rattachement à une clé ou à un produit. */
    private record EcheanceCycle(String version, Nature nature, LocalDate date, String note) {
    }

    /** Sortie, dernier correctif et fin de support d'un cycle, bornés à la fenêtre {@code depuis} à {@code jusqua}. */
    private static List<EcheanceCycle> echeancesDuCycle(LigneCycle ligne, LocalDate depuis, LocalDate jusqua) {
        List<EcheanceCycle> echeances = new ArrayList<>();
        ajouter(echeances, new EcheanceCycle(ligne.cycle(), Nature.SORTIE, ligne.sortie(), null), depuis, jusqua);
        if (ligne.derniereVersion() != null) {
            ajouter(echeances, new EcheanceCycle(ligne.derniereVersion(), Nature.CORRECTIF, ligne.derniereVersionLe(),
                    "Dernière version de la branche " + ligne.cycle()), depuis, jusqua);
        }
        ajouter(echeances, new EcheanceCycle(ligne.cycle(), Nature.FIN_DE_SUPPORT, ligne.finSupport(), null), depuis, jusqua);
        return echeances;
    }

    private static void ajouter(List<EcheanceCycle> echeances, EcheanceCycle echeance, LocalDate depuis, LocalDate jusqua) {
        if (echeance.date() != null && !echeance.date().isBefore(depuis) && !echeance.date().isAfter(jusqua)) {
            echeances.add(echeance);
        }
    }

    /** Produits endoflife.date reliés à chaque clé par le référentiel des espaces donnés. */
    private Map<String, Set<String>> produits(Collection<String> cles, Set<UUID> espaces) {
        Map<String, Set<String>> resultat = new HashMap<>();
        if (cles.isEmpty() || espaces.isEmpty()) {
            return resultat;
        }
        Set<String> demandees = new HashSet<>(cles);
        for (ReferentielStandardsEnBase.TechnologieSuivie technologie : referentiel.technologies(espaces, true)) {
            if (demandees.contains(technologie.cle())) {
                resultat.computeIfAbsent(technologie.cle(), cleCalendrier -> new LinkedHashSet<>()).add(technologie.produitCycleVie());
            }
        }
        return resultat;
    }

    private Map<String, List<LigneCycle>> cycles(Collection<String> produits) {
        Map<String, List<LigneCycle>> resultat = new HashMap<>();
        if (produits.isEmpty()) {
            return resultat;
        }
        Jdbc.surConnexion(dataSource, "lecture du calendrier impossible", connexion -> Jdbc.lister(connexion, """
                SELECT produit, cycle, sortie_le, fin_support_le, derniere_version, derniere_version_le FROM cycle_vie
                WHERE produit = ANY (?) ORDER BY produit, cycle
                """, Jdbc.parametres(new Jdbc.Tableau("varchar", new LinkedHashSet<>(produits))),
                lignes -> new LigneCycle(lignes.getString(1), lignes.getString(2), lignes.getObject(3, LocalDate.class),
                        lignes.getObject(4, LocalDate.class), lignes.getString(5), lignes.getObject(6, LocalDate.class))))
                .forEach(ligne -> resultat.computeIfAbsent(ligne.produit(), produit -> new ArrayList<>()).add(ligne));
        return resultat;
    }
}
