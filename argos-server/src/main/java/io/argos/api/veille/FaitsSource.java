package io.argos.api.veille;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import io.argos.api.veille.VeilleProfilsResource.FaitsVue;
import io.argos.api.veille.VeilleProfilsResource.PaquetVue;
import io.argos.api.veille.VeilleProfilsResource.PlageVue;
import io.argos.api.veille.VeilleProfilsResource.PlagesVue;
import io.argos.api.veille.VeilleProfilsResource.VersionsVue;
import io.argos.catalog.PackageKey;
import io.argos.impact.MatchRules;
import io.argos.signal.AffectedPackage;

/**
 * Faits de la source d'un élément de veille (PRF-11) : uniquement ce que la source donne. L'action sur un paquet
 * n'existe que s'il est utilisé par un projet visible (PRF-11-S10) et que la source donne une version corrigée pour tout
 * ce qu'elle déclare touché (INV-4, PRF-11-S8). Elle demande la mise à jour quand une version utilisée est touchée ; à
 * défaut, la vérification de la version quand l'une est inconnue ou illisible (PRF-11-S11) ; rien quand toutes sont hors
 * d'atteinte.
 */
final class FaitsSource {

    /** Plage exprimée en identifiants de révision : ce ne sont pas des versions. */
    private static final String PLAGE_DE_REVISIONS = "GIT";
    /** Borne basse OSV qui désigne toute version. */
    private static final String DEPUIS_L_ORIGINE = "0";
    /** Caractères d'un numéro de version : une valeur qui en sort n'est pas recopiée dans une consigne. */
    private static final Pattern VERSION = Pattern.compile("[0-9A-Za-z._+~:!-]++");

    private FaitsSource() {
    }

    /** Ce que la règle de corrélation (COR-01) dit des versions utilisées d'un paquet. */
    private enum Atteinte { TOUCHEE, INDETERMINEE, HORS_D_ATTEINTE }

    /** Ce que la source dit d'un paquet, avant les bornes d'affichage, et l'atteinte des versions utilisées. */
    private record Releve(String nom, String ecosysteme, List<PlageVue> plages, List<String> versions,
            Atteinte atteinte) {

        List<String> corrigees() {
            return plages.stream().map(PlageVue::avant).filter(Objects::nonNull).distinct().toList();
        }

        List<PlageVue> sansCorrectif() {
            return plages.stream().filter(plage -> plage.avant() == null).toList();
        }

        /** Vrai si la source donne une version corrigée pour tous les intervalles et n'énumère rien en dehors. */
        boolean entierementCorrige() {
            List<String> corrigees = corrigees();
            return !corrigees.isEmpty() && sansCorrectif().isEmpty() && versions.isEmpty()
                    && corrigees.stream().allMatch(version -> VERSION.matcher(version).matches());
        }

        PaquetVue vue(int borne) {
            return new PaquetVue(nom, ecosysteme, plagesBornees(plages, borne), versionsBornees(versions, borne),
                    versionsBornees(corrigees(), borne), plagesBornees(sansCorrectif(), borne));
        }
    }

    /**
     * Faits d'un avis, dont {@code texteReduit} est le texte de la source déjà réduit
     * ({@link io.argos.signal.TexteSource#reduire}). {@code versionsUtilisees} donne, pour chaque paquet qu'utilisent les
     * projets visibles de l'appelant, leurs versions ; une version inconnue y figure vide. Les paquets détaillés sont ceux d'entre eux que
     * l'avis touche, à défaut tous ceux de l'avis, dans l'ordre de la source et dans la limite des bornes.
     */
    static FaitsVue avis(String texteReduit, List<AffectedPackage> affected, Map<String, Set<String>> versionsUtilisees,
            BornesFaits bornes) {
        Map<String, List<AffectedPackage>> parCle = affected.stream()
                .collect(Collectors.groupingBy(AffectedPackage::packageKey, LinkedHashMap::new, Collectors.toList()));
        List<String> utilises = parCle.keySet().stream().filter(versionsUtilisees::containsKey).toList();
        List<Releve> detailles = (utilises.isEmpty() ? List.copyOf(parCle.keySet()) : utilises).stream()
                .limit(bornes.paquets())
                .map(cle -> relever(cle, parCle.get(cle), versionsUtilisees.getOrDefault(cle, Set.of())))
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

    private static Releve relever(String cle, List<AffectedPackage> entrees, Set<String> versionsUtilisees) {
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
        return new Releve(nom(cle, premiere), premiere.ecosystem(), plages, versions,
                atteinte(entrees, versionsUtilisees));
    }

    private static Atteinte atteinte(List<AffectedPackage> entrees, Set<String> versionsUtilisees) {
        List<Optional<Boolean>> verdicts = versionsUtilisees.stream()
                .flatMap(version -> entrees.stream().map(entree -> MatchRules.versionAffected(entree, version)))
                .toList();
        if (verdicts.contains(Optional.of(true))) {
            return Atteinte.TOUCHEE;
        }
        return verdicts.contains(Optional.<Boolean>empty()) ? Atteinte.INDETERMINEE : Atteinte.HORS_D_ATTEINTE;
    }

    private static List<PlageVue> intervalles(AffectedPackage entree) {
        return entree.ranges().stream()
                .filter(plage -> !PLAGE_DE_REVISIONS.equals(plage.type()))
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
        String phrases = paquets.stream()
                .filter(releve -> releve.entierementCorrige() && releve.atteinte() != Atteinte.HORS_D_ATTEINTE)
                .map(releve -> consigne(releve, versionsBornees(releve.corrigees(), borne)))
                .collect(Collectors.joining(" "));
        return phrases.isEmpty() ? null : phrases;
    }

    private static String consigne(Releve releve, VersionsVue corrigees) {
        boolean uneSeule = corrigees.montrees().size() == 1 && corrigees.autres() == 0;
        String choix = String.join(" ou ", corrigees.montrees()) + autresCorrigees(corrigees.autres());
        if (releve.atteinte() == Atteinte.INDETERMINEE) {
            return "Vérifier la version de " + releve.nom() + " : corrigée en " + choix
                    + (uneSeule ? "." : ", selon la branche.");
        }
        return "Mettre " + releve.nom()
                + (uneSeule ? " à la version " + choix + "." : " à une version corrigée (" + choix + ", selon la branche).");
    }

    private static String autresCorrigees(int autres) {
        if (autres == 0) {
            return "";
        }
        return autres == 1 ? ", ou une autre" : ", ou l'une de " + autres + " autres";
    }
}
