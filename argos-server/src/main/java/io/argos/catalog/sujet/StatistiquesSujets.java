package io.argos.catalog.sujet;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.ContexteBase;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Indicateurs d'une vignette de sujet : éléments rapprochés sur 30 jours et nombre de comptes qui suivent le sujet
 * (SUJ-06, décision D4, table {@code sujet_statistique}).
 *
 * <p>Le recalcul passe par la seule fonction {@code argos_recalculer_statistiques_sujets} : elle reçoit les nombres
 * d'éléments calculés en Java, compte elle-même les abonnements personnels actifs à filtre unique {@code SUJET} et
 * applique le seuil de 5 comptes (INV-3). Un nombre de comptes sous le seuil vaut 0 en base : il n'est jamais
 * restitué, et aucun compte n'est nommé. Un recalcul qui échoue laisse les valeurs précédentes.
 */
@ApplicationScoped
public class StatistiquesSujets {

    /**
     * Indicateurs d'un sujet.
     *
     * @param elements30j nombre d'éléments rapprochés sur les 30 derniers jours
     * @param comptes     nombre de comptes qui suivent le sujet, seulement s'il atteint le seuil ; sinon {@code null}
     * @param calculeLe   instant du dernier recalcul
     */
    public record Statistique(int elements30j, Integer comptes, Instant calculeLe) {
    }

    @Inject
    ContexteBase base;

    @Inject
    Jdbc jdbc;

    /**
     * Indicateurs de tous les sujets recalculés, lus sous le rôle applicatif du compte en une requête ; un sujet jamais
     * recalculé est absent.
     */
    public Map<String, Statistique> lire(UUID compteId) {
        List<Map.Entry<String, Statistique>> lignes = base.executer(ContexteBase.Contexte.duCompte(compteId),
                connexion -> Jdbc.lister(connexion, """
                        SELECT sujet, elements_30j, comptes, calcule_le FROM sujet_statistique
                        """, Jdbc.sansParametre(), resultat -> Map.entry(resultat.getString(1),
                                new Statistique(resultat.getInt(2), nombreRestitue(resultat.getInt(3)),
                                        Conversions.instant(resultat, 4)))));
        Map<String, Statistique> parSujet = new HashMap<>();
        lignes.forEach(ligne -> parSujet.put(ligne.getKey(), ligne.getValue()));
        return parSujet;
    }

    /**
     * Nombre d'éléments des 30 derniers jours enregistré pour chaque sujet recalculé, lu hors contexte utilisateur ; sert à
     * reporter la valeur précédente d'un sujet dont le recalcul échoue.
     */
    public Map<String, Integer> elementsEnregistres() {
        Map<String, Integer> parSujet = new HashMap<>();
        jdbc.lister("SELECT sujet, elements_30j FROM sujet_statistique", Jdbc.sansParametre(),
                resultat -> parSujet.put(resultat.getString(1), resultat.getInt(2)));
        return parSujet;
    }

    /** La base écrit 0 sous le seuil : aucun nombre n'est alors restitué. */
    private static Integer nombreRestitue(int comptes) {
        return comptes > 0 ? comptes : null;
    }

    /**
     * Remplace les statistiques par celles des sujets donnés : leurs nombres d'éléments, et le nombre de comptes que la
     * base calcule et plafonne. Un sujet absent de la liste est retiré.
     *
     * @param elementsParSujet nombre d'éléments des 30 derniers jours de chaque sujet publié
     * @param calculeLe        instant du calcul
     * @return nombre de sujets écrits
     */
    public int recalculer(Map<String, Integer> elementsParSujet, Instant calculeLe) {
        List<String> sujets = new ArrayList<>(elementsParSujet.keySet());
        List<Integer> elements = sujets.stream().map(elementsParSujet::get).toList();
        return jdbc.lister("SELECT argos_recalculer_statistiques_sujets(?, ?, ?)",
                Jdbc.parametres(new Jdbc.Tableau("text", sujets), new Jdbc.Tableau("int4", elements),
                        Conversions.utc(calculeLe)),
                resultat -> resultat.getInt(1)).get(0);
    }
}
