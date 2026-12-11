package io.argos.catalog.sujet;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import io.argos.catalog.ControleExemples;
import io.argos.catalog.PackageKey;

/**
 * Contrôles du catalogue de sujets (SUJ-01, SUJ-09, D1, D5). Les sources éditoriales et leur désignation sont contrôlées
 * par {@link ValidateurSourcesEditoriales}.
 *
 * <p>Chaque erreur nomme le fichier de la fiche ({@code catalog/sujets/<identifiant>.json}) et le champ fautif.
 * Le contrôle porte sur l'ensemble du catalogue : unicité des identifiants (INV-1), règle de sélection d'une source
 * partagée entre plusieurs fiches (INV-4) et rejeu des exemples de chaque règle.
 */
public final class ValidateurSujets {

    /** Identifiant de sujet ou de catégorie : minuscules, chiffres et tirets. */
    static final Pattern IDENTIFIANT = Pattern.compile("[a-z][a-z0-9]*(-[a-z0-9]+)*");

    /** Identifiant de produit endoflife.date. */
    private static final Pattern PRODUIT = Pattern.compile("[a-z0-9][a-z0-9._-]*");

    /** Identifiant de source de signaux. */
    private static final Pattern SOURCE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_.-]*");

    private static final String CHAMP_REGLE = "regleSelection";

    private ValidateurSujets() {
    }

    /**
     * Erreurs du catalogue ; liste vide s'il est valide.
     *
     * @param fiches         fiches déclarées, dans l'ordre de la configuration
     * @param profilsConnus  identifiants des profils publiés au catalogue des profils
     * @param iconesConnues  noms du jeu d'icônes
     */
    public static List<String> erreurs(List<FicheSujet> fiches, Set<String> profilsConnus, Set<String> iconesConnues) {
        List<String> erreurs = new ArrayList<>();
        Set<String> identifiants = new HashSet<>();
        for (FicheSujet fiche : fiches) {
            if (fiche.identifiant() != null && !identifiants.add(fiche.identifiant())) {
                ajouter(erreurs, fiche, "identifiant", "sujet déclaré deux fois");
            }
            erreursEntete(erreurs, fiche, profilsConnus, iconesConnues);
            erreursCriteres(erreurs, fiche);
            if (fiche.regleSelection() != null) {
                erreursRegle(erreurs, fiche, fiche.regleSelection());
            }
        }
        erreursSourcesPartagees(erreurs, fiches);
        return erreurs;
    }

    /** Format, identifiant, textes, catégorie, profil et icône. */
    private static void erreursEntete(List<String> erreurs, FicheSujet fiche, Set<String> profilsConnus,
            Set<String> iconesConnues) {
        if (fiche.formatFiche() != FicheSujet.FORMAT_COURANT) {
            ajouter(erreurs, fiche, "formatFiche", "format " + fiche.formatFiche() + " non pris en charge (attendu : "
                    + FicheSujet.FORMAT_COURANT + ")");
        }
        if (!identifiantValide(fiche.identifiant())) {
            ajouter(erreurs, fiche, "identifiant", "absent ou mal formé : " + fiche.identifiant());
        }
        exigerTexte(erreurs, fiche, "libelle", fiche.libelle());
        exigerTexte(erreurs, fiche, "description", fiche.description());
        if (!identifiantValide(fiche.categorie())) {
            ajouter(erreurs, fiche, "categorie", "absente ou mal formée : " + fiche.categorie());
        }
        exigerConnu(erreurs, fiche,
                new Reference("profil", fiche.profil(), profilsConnus, "absent du catalogue des profils"));
        exigerConnu(erreurs, fiche, new Reference("icone", fiche.icone(), iconesConnues, "absente du jeu d'icônes"));
    }

    /** Au moins un critère, chaque valeur lisible. */
    private static void erreursCriteres(List<String> erreurs, FicheSujet fiche) {
        CriteresSujet criteres = fiche.criteres();
        if (criteres.technologies().isEmpty() && criteres.paquets().isEmpty() && criteres.sources().isEmpty()
                && criteres.produitsCalendrier().isEmpty() && criteres.sourcesEditoriales().isEmpty()) {
            ajouter(erreurs, fiche, "criteres", "aucune technologie, aucun paquet, aucune source, aucun produit du calendrier"
                    + " et aucune source éditoriale");
        }
        for (String technologie : criteres.technologies()) {
            exigerTexte(erreurs, fiche, "criteres.technologies", technologie);
        }
        for (String paquet : criteres.paquets()) {
            if (paquet == null || PackageKey.parse(paquet).isEmpty()) {
                ajouter(erreurs, fiche, "criteres.paquets", "PURL illisible : " + paquet);
            }
        }
        exigerFormat(erreurs, fiche, "criteres.sources", criteres.sources(), SOURCE);
        exigerFormat(erreurs, fiche, "criteres.produitsCalendrier", criteres.produitsCalendrier(), PRODUIT);
    }

    /** Rubriques, termes inclus, nombre d'exemples, puis rejeu des exemples. */
    private static void erreursRegle(List<String> erreurs, FicheSujet fiche, RegleSelection regle) {
        boolean lisible = !regle.rubriquesSource().isEmpty() && !regle.termesInclus().isEmpty();
        if (regle.rubriquesSource().isEmpty()) {
            ajouter(erreurs, fiche, CHAMP_REGLE + ".rubriquesSource", "aucune rubrique de la source");
        }
        if (regle.termesInclus().isEmpty()) {
            ajouter(erreurs, fiche, CHAMP_REGLE + ".termesInclus", "aucun terme à inclure");
        }
        exigerTextes(erreurs, fiche, CHAMP_REGLE + ".rubriquesSource", regle.rubriquesSource());
        exigerTextes(erreurs, fiche, CHAMP_REGLE + ".termesInclus", regle.termesInclus());
        exigerTextes(erreurs, fiche, CHAMP_REGLE + ".termesExclus", regle.termesExclus());
        ControleExemples.controler((champ, message) -> ajouter(erreurs, fiche, champ, message), lisible, new ExemplesSujet(regle));
    }

    /** Exemples d'une règle de sujet : une rubrique et un titre, chaque exemple illisible signalé. */
    private record ExemplesSujet(RegleSelection regle) implements ControleExemples.Exemples<ExempleSelection> {

        @Override
        public List<ExempleSelection> pertinents() {
            return regle.exemplesPertinents();
        }

        @Override
        public List<ExempleSelection> horsSujet() {
            return regle.exemplesHorsSujet();
        }

        @Override
        public boolean lisibles(ControleExemples.Signalement signalement, String champ, List<ExempleSelection> exemples) {
            boolean lisibles = true;
            for (ExempleSelection exemple : exemples) {
                if (exemple == null || estVide(exemple.rubrique()) || estVide(exemple.titre())) {
                    signalement.signaler(champ, "exemple sans rubrique ou sans titre");
                    lisibles = false;
                }
            }
            return lisibles;
        }

        @Override
        public boolean retient(ExempleSelection exemple) {
            return regle.retient(exemple.rubrique(), exemple.titre());
        }

        @Override
        public String citer(ExempleSelection exemple) {
            return "« " + exemple.titre() + " » (rubrique « " + exemple.rubrique() + " »)";
        }
    }

    /** Une source déclarée par plusieurs fiches impose une règle de sélection à chacune (SUJ-01-S5, INV-4). */
    private static void erreursSourcesPartagees(List<String> erreurs, List<FicheSujet> fiches) {
        Map<String, List<FicheSujet>> parSource = new LinkedHashMap<>();
        for (FicheSujet fiche : fiches) {
            for (String source : sourcesNormalisees(fiche)) {
                parSource.computeIfAbsent(source, cle -> new ArrayList<>()).add(fiche);
            }
        }
        for (Map.Entry<String, List<FicheSujet>> partage : parSource.entrySet()) {
            if (partage.getValue().size() < 2) {
                continue;
            }
            for (FicheSujet fiche : partage.getValue()) {
                if (fiche.regleSelection() == null) {
                    ajouter(erreurs, fiche, CHAMP_REGLE, "source « " + partage.getKey().toLowerCase(Locale.ROOT) + " » partagée avec "
                            + identifiantsAutres(partage.getValue(), fiche) + " : règle de sélection absente");
                }
            }
        }
    }

    /** Sources de la fiche en majuscules : la recherche des signaux les compare sans tenir compte de la casse. */
    private static Set<String> sourcesNormalisees(FicheSujet fiche) {
        return fiche.criteres().sources().stream().filter(valeur -> !estVide(valeur))
                .map(valeur -> valeur.strip().toUpperCase(Locale.ROOT)).collect(Collectors.toCollection(TreeSet::new));
    }

    private static String identifiantsAutres(List<FicheSujet> partageantes, FicheSujet fiche) {
        return partageantes.stream().filter(autre -> autre != fiche).map(autre -> String.valueOf(autre.identifiant()))
                .collect(Collectors.joining(", "));
    }

    private static boolean identifiantValide(String identifiant) {
        return identifiant != null && IDENTIFIANT.matcher(identifiant).matches();
    }

    /** Identifiant cité dans un message d'erreur du catalogue, ou « (sans identifiant) » s'il est vide. */
    static String identifiantAffiche(String identifiant) {
        return estVide(identifiant) ? "(sans identifiant)" : identifiant;
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static void exigerTexte(List<String> erreurs, FicheSujet fiche, String champ, String valeur) {
        if (estVide(valeur)) {
            ajouter(erreurs, fiche, champ, "absent");
        }
    }

    private static void exigerTextes(List<String> erreurs, FicheSujet fiche, String champ, List<String> valeurs) {
        if (valeurs.stream().anyMatch(ValidateurSujets::estVide)) {
            ajouter(erreurs, fiche, champ, "valeur vide");
        }
    }

    /**
     * Champ de la fiche qui désigne un élément d'un autre catalogue.
     *
     * @param champ   nom du champ dans la fiche
     * @param valeur  identifiant désigné
     * @param connues identifiants que l'autre catalogue publie
     * @param motif   fin du message quand l'identifiant n'y figure pas
     */
    private record Reference(String champ, String valeur, Set<String> connues, String motif) {
    }

    private static void exigerConnu(List<String> erreurs, FicheSujet fiche, Reference reference) {
        if (estVide(reference.valeur())) {
            ajouter(erreurs, fiche, reference.champ(), "absent");
        } else if (!reference.connues().contains(reference.valeur())) {
            ajouter(erreurs, fiche, reference.champ(), reference.valeur() + " " + reference.motif());
        }
    }

    private static void exigerFormat(List<String> erreurs, FicheSujet fiche, String champ, List<String> valeurs,
            Pattern format) {
        for (String valeur : valeurs) {
            if (valeur == null || !format.matcher(valeur).matches()) {
                ajouter(erreurs, fiche, champ, "valeur mal formée : " + valeur);
            }
        }
    }

    private static void ajouter(List<String> erreurs, FicheSujet fiche, String champ, String message) {
        erreurs.add("catalog/sujets/" + identifiantAffiche(fiche.identifiant()) + ".json : champ « " + champ + " » : " + message);
    }
}
