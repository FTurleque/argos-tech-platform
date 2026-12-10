package io.argos.emploi;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Jdbc;
import io.argos.ingestion.francetravail.IndicateurMarche;

/**
 * Indicateurs publiés d'un baromètre (EMP-05, EMP-06, INV-9) : pour chacun des sept indicateurs, la dernière publication et la
 * valeur de la période précédente de même durée, du même indicateur et du même territoire. Deux publications ne sont
 * comparées que si leurs périodes durent autant de mois et de jours (un trimestre ne se compare qu'à un trimestre). Aucun
 * chiffre n'est calculé ici : ce sont les valeurs de France Travail, avec leur période, leur date de publication et l'unité
 * d'un salaire telle que publiée. Un couple sans publication n'a aucun indicateur : l'appelant dit « aucune donnée publiée »,
 * jamais un zéro.
 */
@ApplicationScoped
public class IndicateursMarche {

    /**
     * Valeur d'un indicateur pour une période.
     *
     * @param nombre   valeur numérique ; {@code null} pour un indicateur textuel
     * @param texte    valeur textuelle ; {@code null} pour un indicateur numérique
     * @param unite    unité d'un salaire ({@code BRUT_ANNUEL}, {@code BRUT_MENSUEL}, {@code BRUT_HORAIRE}) ; {@code null} sinon
     * @param debut    premier jour de la période
     * @param fin      dernier jour de la période
     * @param publieLe date de publication par France Travail ; {@code null} si elle n'est pas donnée
     */
    public record Valeur(BigDecimal nombre, String texte, String unite, LocalDate debut, LocalDate fin, LocalDate publieLe) {
    }

    /**
     * Un indicateur : sa dernière valeur et celle de la période précédente comparable.
     *
     * @param indicateur nom de l'indicateur ({@code DEMANDEURS_INSCRITS}, {@code SALAIRE_PROPOSE}, …)
     * @param derniere   dernière publication
     * @param precedente période précédente de même durée ; {@code null} si aucune n'est connue
     */
    public record Indicateur(String indicateur, Valeur derniere, Valeur precedente) {
    }

    /** Indicateurs d'un baromètre, dans l'ordre des sept ressources ; vide si rien n'est publié. */
    public record Barometre(String codeRome, String territoire, List<Indicateur> indicateurs) {

        public Barometre {
            indicateurs = List.copyOf(indicateurs);
        }
    }

    /** Publication lue, avec son indicateur. */
    private record Ligne(String indicateur, Valeur valeur) {
    }

    private static final String LIRE = """
            SELECT p.code_rome, p.territoire, p.indicateur, p.valeur_nombre, p.valeur_texte, p.unite, p.periode_debut,
                   p.periode_fin, p.publie_le
              FROM emploi_publication p
              JOIN unnest(?::text[], ?::text[]) AS couple (code_rome, territoire)
                ON p.code_rome = couple.code_rome AND p.territoire = couple.territoire
             ORDER BY p.periode_fin DESC, p.periode_debut
            """;

    @Inject
    Jdbc jdbc;

    /** Indicateurs de chacun des baromètres, dans l'ordre donné, en une requête. */
    public List<Barometre> lire(List<IdentifiantBarometre> barometres) {
        if (barometres.isEmpty()) {
            return List.of();
        }
        Map<IdentifiantBarometre, List<Ligne>> parCouple = new LinkedHashMap<>();
        barometres.forEach(barometre -> parCouple.put(barometre, new ArrayList<>()));
        jdbc.lister(LIRE, Jdbc.parametres(new Jdbc.Tableau("text", barometres.stream().map(IdentifiantBarometre::codeRome)
                .toList()), new Jdbc.Tableau("text", barometres.stream().map(IdentifiantBarometre::territoire).toList())),
                ligne -> parCouple.get(new IdentifiantBarometre(ligne.getString(1), ligne.getString(2))).add(
                        new Ligne(ligne.getString(3), new Valeur(ligne.getBigDecimal(4), ligne.getString(5), ligne.getString(6),
                                ligne.getObject(7, LocalDate.class), ligne.getObject(8, LocalDate.class),
                                ligne.getObject(9, LocalDate.class)))));
        return parCouple.entrySet().stream().map(couple -> new Barometre(couple.getKey().codeRome(),
                couple.getKey().territoire(), indicateurs(couple.getValue()))).toList();
    }

    /** Un indicateur par nom publié, dans l'ordre des sept ressources ; les lignes arrivent de la plus récente à la plus ancienne. */
    private static List<Indicateur> indicateurs(List<Ligne> lignes) {
        Map<String, List<Valeur>> parNom = new LinkedHashMap<>();
        lignes.forEach(ligne -> parNom.computeIfAbsent(ligne.indicateur(), nouveau -> new ArrayList<>()).add(ligne.valeur()));
        return parNom.entrySet().stream().sorted(Comparator.comparingInt(entree -> rang(entree.getKey())))
                .map(entree -> new Indicateur(entree.getKey(), entree.getValue().get(0), precedente(entree.getValue()))).toList();
    }

    private static int rang(String indicateur) {
        return IndicateurMarche.valueOf(indicateur).ordinal();
    }

    /** Publication la plus récente, antérieure à la dernière, dont la période dure autant que la sienne (INV-9). */
    private static Valeur precedente(List<Valeur> valeurs) {
        Valeur derniere = valeurs.get(0);
        return valeurs.stream().skip(1).filter(valeur -> valeur.fin().isBefore(derniere.debut()))
                .filter(valeur -> duree(valeur).equals(duree(derniere))).findFirst().orElse(null);
    }

    private static Period duree(Valeur valeur) {
        return Period.between(valeur.debut(), valeur.fin().plusDays(1)).normalized();
    }
}
