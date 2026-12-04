package io.argos.api.veille;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import io.argos.api.veille.VeilleProfilsResource.FaitsVue;
import io.argos.api.veille.VeilleProfilsResource.PaquetVue;
import io.argos.api.veille.VeilleProfilsResource.PlageVue;
import io.argos.signal.AffectedPackage;

/**
 * Faits de la source d'un élément de veille (PRF-11) : uniquement ce que la source donne. L'action de mise à jour
 * n'existe que pour une version corrigée donnée par la source (INV-4).
 */
final class FaitsSource {

    /** Plage exprimée en identifiants de révision : ce ne sont pas des versions. */
    private static final String PLAGE_DE_REVISIONS = "GIT";
    /** Borne basse OSV qui désigne toute version. */
    private static final String DEPUIS_L_ORIGINE = "0";

    private FaitsSource() {
    }

    /**
     * Faits d'un avis. Les paquets détaillés sont ceux de {@code paquetsUtilises} (projets visibles de l'appelant) que
     * l'avis touche, à défaut tous ceux de l'avis, dans l'ordre de la source et dans la limite des bornes.
     */
    static FaitsVue avis(String texte, List<AffectedPackage> affected, Set<String> paquetsUtilises, BornesFaits bornes) {
        Map<String, List<AffectedPackage>> parCle = affected.stream()
                .collect(Collectors.groupingBy(AffectedPackage::packageKey, LinkedHashMap::new, Collectors.toList()));
        List<String> utilises = parCle.keySet().stream().filter(paquetsUtilises::contains).toList();
        List<PaquetVue> detailles = (utilises.isEmpty() ? List.copyOf(parCle.keySet()) : utilises).stream()
                .limit(bornes.paquets())
                .map(cle -> paquet(cle, parCle.get(cle), bornes))
                .toList();
        return new FaitsVue(ExtraitSource.de(texte, bornes.extrait()), detailles, parCle.size() - detailles.size(),
                action(detailles));
    }

    /** Faits d'un élément qui ne porte que le texte de sa source. */
    static FaitsVue texte(String texte, BornesFaits bornes) {
        return new FaitsVue(ExtraitSource.de(texte, bornes.extrait()), List.of(), 0, null);
    }

    private static PaquetVue paquet(String cle, List<AffectedPackage> entrees, BornesFaits bornes) {
        List<PlageVue> plages = entrees.stream()
                .flatMap(entree -> entree.ranges().stream())
                .filter(plage -> !PLAGE_DE_REVISIONS.equals(plage.type()))
                .map(plage -> new PlageVue(DEPUIS_L_ORIGINE.equals(plage.introduced()) ? null : plage.introduced(),
                        plage.fixed(), plage.lastAffected()))
                .distinct()
                .toList();
        List<String> versions = plages.isEmpty()
                ? entrees.stream().flatMap(entree -> entree.versions().stream()).distinct().toList()
                : List.of();
        int tues = Math.max(0, versions.size() - bornes.versions());
        AffectedPackage premiere = entrees.get(0);
        String nom = premiere.name() == null || premiere.name().isBlank() ? cle : premiere.name();
        return new PaquetVue(nom, premiere.ecosystem(), plages, versions.subList(tues, versions.size()), tues,
                plages.stream().map(PlageVue::avant).filter(Objects::nonNull).distinct().toList());
    }

    private static String action(List<PaquetVue> paquets) {
        String phrases = paquets.stream()
                .filter(paquet -> !paquet.corrigees().isEmpty())
                .map(FaitsSource::miseAJour)
                .collect(Collectors.joining(" "));
        return phrases.isEmpty() ? null : phrases;
    }

    private static String miseAJour(PaquetVue paquet) {
        List<String> corrigees = paquet.corrigees();
        return corrigees.size() == 1
                ? "Mettre " + paquet.paquet() + " à la version " + corrigees.get(0) + "."
                : "Mettre " + paquet.paquet() + " à une version corrigée (" + String.join(" ou ", corrigees)
                        + ", selon la branche).";
    }
}
