package io.argos.entites;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Options d'un suivi d'entité (ABO-11) : types d'événements, territoire, fonctions d'une personne et formats d'édition d'un
 * artiste ou d'un label.
 *
 * @param familles   types d'événements retenus
 * @param territoire code pays ISO 3166-1 alpha-2
 * @param fonctions  fonctions retenues ; vide pour une entité qui n'est pas une personne
 * @param formats    formats d'édition suivis ; vide pour une entité qui n'est ni un artiste ni un label, ou si aucun n'est choisi
 */
public record OptionsSuivi(Set<FamilleEvenement> familles, String territoire, Set<FonctionPersonne> fonctions,
        Set<FormatEdition> formats) {

    /** Territoire quand l'utilisateur n'en choisit pas (ENT-03-S4). */
    public static final String TERRITOIRE_PAR_DEFAUT = "FR";

    private static final Set<String> PAYS = Set.of(Locale.getISOCountries());

    /**
     * Options lues d'un suivi ; une option absente prend sa valeur par défaut : territoire {@value #TERRITOIRE_PAR_DEFAUT},
     * les types d'événements cochés par défaut du type d'entité, pour une personne toutes les fonctions, aucun format
     * (ENT-03-S4, ENT-07, ENT-14).
     *
     * @throws OptionInvalideException si une option est inconnue, vide, ou ne concerne pas ce type d'entité
     */
    public static OptionsSuivi lire(TypeEntite type, List<String> evenements, String territoire, List<String> fonctions,
            List<String> formats) {
        return new OptionsSuivi(familles(type, evenements), territoire(territoire), fonctions(type, fonctions),
                formats(type, formats));
    }

    private static Set<FamilleEvenement> familles(TypeEntite type, List<String> evenements) {
        if (evenements == null) {
            return FamilleEvenement.parDefaut(type);
        }
        Set<FamilleEvenement> choisies = valeurs("evenements", "type d'événement inconnu : ", FamilleEvenement.class, evenements);
        if (!FamilleEvenement.proposees(type).containsAll(choisies)) {
            throw new OptionInvalideException("evenements", "type d'événement non proposé pour ce type d'entité : "
                    + choisies.stream().filter(famille -> !FamilleEvenement.proposees(type).contains(famille))
                            .map(Enum::name).sorted().toList());
        }
        return choisies;
    }

    /** Formats choisis ; une liste vide est admise : aucun format n'est suivi (ENT-14). */
    private static Set<FormatEdition> formats(TypeEntite type, List<String> formats) {
        if (formats == null) {
            return EnumSet.noneOf(FormatEdition.class);
        }
        if (!type.musical()) {
            throw new OptionInvalideException("formats", "les formats ne concernent que les artistes et les labels");
        }
        return formats.isEmpty() ? EnumSet.noneOf(FormatEdition.class)
                : valeurs("formats", "format inconnu : ", FormatEdition.class, formats);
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
