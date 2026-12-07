package io.argos.api.veille;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import io.argos.api.veille.VeilleProfilsResource.FaitsVue;
import io.argos.api.veille.VeilleProfilsResource.PaquetVue;
import io.argos.api.veille.VeilleProfilsResource.PlageVue;
import io.argos.api.veille.VeilleProfilsResource.PlagesVue;
import io.argos.api.veille.VeilleProfilsResource.VersionsVue;
import io.argos.catalog.PackageKey;
import io.argos.impact.ActionMiseAJour;
import io.argos.signal.AffectedPackage;

/**
 * Faits de la source d'un élément de veille (PRF-11), tels qu'ils s'affichent : ce que la source donne, dans les bornes
 * d'affichage. L'action sur un paquet utilisé par un projet visible est rédigée par {@link ActionMiseAJour}, qui porte
 * la règle d'atteinte et de consigne (PRF-11-S8, S10, S11).
 */
final class FaitsSource {

    /** Borne basse OSV qui désigne toute version. */
    private static final String DEPUIS_L_ORIGINE = "0";

    private FaitsSource() {
    }

    /** Ce que la source dit d'un paquet, avant les bornes d'affichage, et de quoi rédiger l'action. */
    private record Releve(String nom, String ecosysteme, List<PlageVue> plages, List<String> versions,
            List<AffectedPackage> entrees, List<ActionMiseAJour.Utilisation> utilisations) {

        List<String> corrigees() {
            return ActionMiseAJour.corrigees(entrees);
        }

        List<PlageVue> sansCorrectif() {
            return plages.stream().filter(plage -> plage.avant() == null).toList();
        }

        PaquetVue vue(int borne) {
            return new PaquetVue(nom, ecosysteme, plagesBornees(plages, borne), versionsBornees(versions, borne),
                    versionsBornees(corrigees(), borne), plagesBornees(sansCorrectif(), borne));
        }

        Optional<String> consigne(int borne) {
            return ActionMiseAJour.consigne(nom, entrees, utilisations, borne);
        }
    }

    /**
     * Faits d'un avis, dont {@code texteReduit} est le texte de la source déjà réduit
     * ({@link io.argos.signal.TexteSource#reduire}). {@code utilisations} donne, pour chaque paquet qu'utilisent les
     * projets visibles de l'appelant, le niveau de leur impact et leur version ; une version inconnue y figure vide. Les
     * paquets détaillés sont ceux d'entre eux que l'avis touche, à défaut tous ceux de l'avis, dans l'ordre de la source
     * et dans la limite des bornes.
     */
    static FaitsVue avis(String texteReduit, List<AffectedPackage> affected,
            Map<String, List<ActionMiseAJour.Utilisation>> utilisations, BornesFaits bornes) {
        Map<String, List<AffectedPackage>> parCle = affected.stream()
                .collect(Collectors.groupingBy(AffectedPackage::packageKey, LinkedHashMap::new, Collectors.toList()));
        List<String> utilises = parCle.keySet().stream().filter(utilisations::containsKey).toList();
        List<Releve> detailles = (utilises.isEmpty() ? List.copyOf(parCle.keySet()) : utilises).stream()
                .limit(bornes.paquets())
                .map(cle -> relever(cle, parCle.get(cle), utilisations.getOrDefault(cle, List.of())))
                .toList();
        return new FaitsVue(ExtraitSource.extraireDuTexteReduit(texteReduit, bornes.extrait()).orElse(null),
                detailles.stream().map(releve -> releve.vue(bornes.versions())).toList(),
                parCle.size() - detailles.size(),
                utilises.isEmpty() ? null : action(detailles, bornes.versions()));
    }

    /** Faits d'un élément qui ne porte que le texte, déjà brut, de sa source. */
    static FaitsVue texte(String texte, BornesFaits bornes) {
        return new FaitsVue(ExtraitSource.extraireDuTexteBrut(texte, bornes.extrait()).orElse(null), List.of(), 0, null);
    }

    private static Releve relever(String cle, List<AffectedPackage> entrees,
            List<ActionMiseAJour.Utilisation> utilisations) {
        List<PlageVue> plages = entrees.stream()
                .flatMap(entree -> intervalles(entree).stream())
                .distinct()
                .toList();
        List<String> versions = entrees.stream()
                .filter(entree -> intervalles(entree).isEmpty())
                .flatMap(entree -> entree.versions().stream())
                .distinct()
                .toList();
        AffectedPackage premiere = entrees.get(0);
        return new Releve(nom(cle, premiere), premiere.ecosystem(), plages, versions, entrees, utilisations);
    }

    private static List<PlageVue> intervalles(AffectedPackage entree) {
        return ActionMiseAJour.intervalles(entree).stream()
                .map(plage -> new PlageVue(DEPUIS_L_ORIGINE.equals(plage.introduced()) ? null : plage.introduced(),
                        plage.fixed(), plage.lastAffected()))
                .toList();
    }

    /**
     * Nom donné par la source, sauf s'il est absent, contient des blancs (une phrase, pas un nom de paquet) ou désigne un
     * autre paquet que la clé rapprochée.
     */
    private static String nom(String cle, AffectedPackage entree) {
        String nom = entree.name();
        if (nom == null || nom.isBlank() || nom.chars().anyMatch(Character::isWhitespace)) {
            return cle;
        }
        boolean autrePaquet = PackageKey.fromEcosystem(entree.ecosystem(), nom).filter(deduite -> !deduite.equals(cle))
                .isPresent();
        return autrePaquet ? cle : nom;
    }

    private static PlagesVue plagesBornees(List<PlageVue> plages, int borne) {
        int autres = Math.max(0, plages.size() - borne);
        return new PlagesVue(plages.subList(autres, plages.size()), autres);
    }

    private static VersionsVue versionsBornees(List<String> versions, int borne) {
        int autres = Math.max(0, versions.size() - borne);
        return new VersionsVue(versions.subList(autres, versions.size()), autres);
    }

    private static String action(List<Releve> paquets, int borne) {
        String phrases = paquets.stream().flatMap(releve -> releve.consigne(borne).stream())
                .collect(Collectors.joining(" "));
        return phrases.isEmpty() ? null : phrases;
    }
}
