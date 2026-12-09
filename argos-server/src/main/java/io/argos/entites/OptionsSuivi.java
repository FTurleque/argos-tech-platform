package io.argos.entites;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Options d'un suivi d'entité (ABO-11) : types d'événements, territoire et, pour une personne, fonctions.
 *
 * @param familles   types d'événements retenus
 * @param territoire code pays ISO 3166-1 alpha-2
 * @param fonctions  fonctions retenues ; vide pour une entité qui n'est pas une personne
 */
public record OptionsSuivi(Set<FamilleEvenement> familles, String territoire, Set<FonctionPersonne> fonctions) {

    /** Territoire quand l'utilisateur n'en choisit pas (ENT-03-S4). */
    public static final String TERRITOIRE_PAR_DEFAUT = "FR";

    private static final Set<String> PAYS = Set.of(Locale.getISOCountries());

    /**
     * Options lues d'un suivi ; une option absente prend sa valeur par défaut : territoire {@value #TERRITOIRE_PAR_DEFAUT},
     * tous les types d'événements et, pour une personne, toutes les fonctions (ENT-03-S4, ENT-07).
     *
     * @throws OptionInvalideException si une option est inconnue, vide, ou ne concerne pas ce type d'entité
     */
    public static OptionsSuivi lire(TypeEntite type, List<String> evenements, String territoire, List<String> fonctions) {
        return new OptionsSuivi(familles(evenements), territoire(territoire), fonctions(type, fonctions));
    }

    private static Set<FamilleEvenement> familles(List<String> evenements) {
        if (evenements == null) {
            return EnumSet.allOf(FamilleEvenement.class);
        }
        return valeurs("evenements", "type d'événement inconnu : ", FamilleEvenement.class, evenements);
    }

    private static String territoire(String territoire) {
        if (territoire == null) {
            return TERRITOIRE_PAR_DEFAUT;
        }
        String code = territoire.strip().toUpperCase(Locale.ROOT);
        if (!PAYS.contains(code)) {
            throw new OptionInvalideException("territoire", "territoire inconnu : " + territoire);
        }
        return code;
    }

    private static Set<FonctionPersonne> fonctions(TypeEntite type, List<String> fonctions) {
        boolean personne = type == TypeEntite.PERSONNE;
        if (fonctions == null) {
            return personne ? EnumSet.allOf(FonctionPersonne.class) : EnumSet.noneOf(FonctionPersonne.class);
        }
        if (!personne) {
            throw new OptionInvalideException("fonctions", "les fonctions ne concernent que les personnes");
        }
        return valeurs("fonctions", "fonction inconnue : ", FonctionPersonne.class, fonctions);
    }

    /** Valeurs d'une énumération désignées par leur nom, sans casse ; une liste vide ou un nom inconnu est refusé. */
    private static <T extends Enum<T>> Set<T> valeurs(String option, String refus, Class<T> type, List<String> noms) {
        if (noms.isEmpty()) {
            throw new OptionInvalideException(option, "aucune valeur choisie pour l'option " + option);
        }
        Set<T> choisies = EnumSet.noneOf(type);
        for (String nom : noms) {
            choisies.add(Arrays.stream(type.getEnumConstants()).filter(valeur -> correspond(valeur, nom)).findFirst()
                    .orElseThrow(() -> new OptionInvalideException(option, refus + nom)));
        }
        return choisies;
    }

    private static boolean correspond(Enum<?> valeur, String nom) {
        return nom != null && valeur.name().equals(nom.strip().toUpperCase(Locale.ROOT));
    }
}
