package io.argos.impact;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import io.argos.signal.AffectedPackage;

/**
 * Action de mise à jour d'un avis pour un paquet que des projets visibles utilisent (PRF-11-S8, S10, S11) : la règle de
 * rapprochement (COR-01) dit si une version utilisée est touchée, et la consigne en est tirée. Fonction pure sur des
 * données reçues : aucun accès à la base, aucun contrôle de rôle.
 *
 * <p>L'atteinte suit l'impact enregistré : un impact {@code EXACT} ou {@code PROBABLE} dit la version touchée, la
 * consigne demande alors la mise à jour même si l'avis a été modifié depuis et attend sa recorrélation (COR-14). Quand
 * tous les impacts sont {@code A_VERIFIER}, la règle de rapprochement est appliquée aux versions utilisées : touchée
 * (PURL non déclaré dont la version est dans la plage), indéterminée (version inconnue ou plage non concluante) ou hors
 * d'atteinte (aucune consigne).
 */
public final class ActionMiseAJour {

    /** Ce que la règle de corrélation dit des versions utilisées d'un paquet. */
    public enum Atteinte { TOUCHEE, INDETERMINEE, HORS_D_ATTEINTE }

    /** Un composant qui utilise le paquet : niveau de son impact enregistré et version ({@code ""} si inconnue). */
    public record Utilisation(MatchRules.Level niveau, String version) {
    }

    /** Plage exprimée en identifiants de révision : ce ne sont pas des versions. */
    private static final String PLAGE_DE_REVISIONS = "GIT";
    /** Caractères d'un numéro de version : une valeur qui en sort n'est pas recopiée dans une consigne. */
    private static final Pattern VERSION = Pattern.compile("[0-9A-Za-z._+~:!-]++");

    private ActionMiseAJour() {
    }

    /** Atteinte des versions utilisées d'un paquet par les entrées de l'avis qui le décrivent. */
    public static Atteinte atteinte(List<AffectedPackage> entrees, List<Utilisation> utilisations) {
        if (utilisations.stream().anyMatch(utilisation -> utilisation.niveau() != MatchRules.Level.A_VERIFIER)) {
            return Atteinte.TOUCHEE;
        }
        List<Optional<Boolean>> verdicts = utilisations.stream()
                .flatMap(utilisation -> entrees.stream()
                        .map(entree -> MatchRules.versionAffected(entree, utilisation.version())))
                .toList();
        if (verdicts.contains(Optional.of(true))) {
            return Atteinte.TOUCHEE;
        }
        return verdicts.contains(Optional.<Boolean>empty()) ? Atteinte.INDETERMINEE : Atteinte.HORS_D_ATTEINTE;
    }

    /** Versions corrigées que la source donne pour les intervalles d'un paquet, sans doublon, dans l'ordre de la source. */
    public static List<String> corrigees(List<AffectedPackage> entrees) {
        return entrees.stream().flatMap(entree -> intervalles(entree).stream())
                .map(AffectedPackage.VersionRange::fixed)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    /**
     * Consigne pour le paquet {@code nom}, ou vide : la source donne une version corrigée pour tout ce qu'elle déclare
     * touché (INV-4), n'énumère aucune version hors intervalle, et une version utilisée est touchée ou indéterminée.
     * Les versions corrigées sont bornées aux {@code borne} dernières, les autres comptées.
     */
    public static Optional<String> consigne(String nom, List<AffectedPackage> entrees, List<Utilisation> utilisations,
            int borne) {
        Atteinte atteinte = atteinte(entrees, utilisations);
        if (atteinte == Atteinte.HORS_D_ATTEINTE || !entierementCorrige(entrees)) {
            return Optional.empty();
        }
        List<String> corrigees = corrigees(entrees);
        int autres = Math.max(0, corrigees.size() - borne);
        List<String> montrees = corrigees.subList(autres, corrigees.size());
        boolean uneSeule = montrees.size() == 1 && autres == 0;
        String choix = String.join(" ou ", montrees) + autresCorrigees(autres);
        if (atteinte == Atteinte.INDETERMINEE) {
            return Optional.of("Vérifier la version de " + nom + " : corrigée en " + choix
                    + (uneSeule ? "." : ", selon la branche."));
        }
        return Optional.of("Mettre " + nom
                + (uneSeule ? " à la version " + choix + "." : " à une version corrigée (" + choix + ", selon la branche)."));
    }

    /** Vrai si la source donne une version corrigée pour tous les intervalles et n'énumère rien en dehors. */
    private static boolean entierementCorrige(List<AffectedPackage> entrees) {
        List<String> corrigees = corrigees(entrees);
        boolean sansCorrectif = entrees.stream().flatMap(entree -> intervalles(entree).stream())
                .anyMatch(intervalle -> intervalle.fixed() == null);
        boolean versionsEnumerees = entrees.stream().filter(entree -> intervalles(entree).isEmpty())
                .anyMatch(entree -> !entree.versions().isEmpty());
        return !corrigees.isEmpty() && !sansCorrectif && !versionsEnumerees
                && corrigees.stream().allMatch(version -> VERSION.matcher(version).matches());
    }

    /** Intervalles de versions d'une entrée : les plages de révisions ({@code GIT}) ne sont pas des versions. */
    public static List<AffectedPackage.VersionRange> intervalles(AffectedPackage entree) {
        return entree.ranges().stream().filter(plage -> !PLAGE_DE_REVISIONS.equalsIgnoreCase(plage.type())).toList();
    }

    private static String autresCorrigees(int autres) {
        if (autres == 0) {
            return "";
        }
        return autres == 1 ? ", ou une autre" : ", ou l'une de " + autres + " autres";
    }
}
