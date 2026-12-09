package io.argos.emploi;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Jdbc;

/**
 * Nombre de personnes qui suivent un baromètre (EMP-07, INV-3) : lu par la seule fonction {@code argos_suiveurs_barometres},
 * qui compte les abonnements personnels actifs à un filtre {@code BAROMETRE}, un compte comptant pour un, et applique le
 * seuil de 5 en base. La fonction ne rend aucune ligne sous le seuil et aucun compte : ni ce service ni ses appelants ne voient
 * jamais un nombre plus petit.
 */
@ApplicationScoped
public class SuiveursBarometres {

    /** Seuil sous lequel aucun nombre n'est restitué ; la fonction de la base l'applique, la constante le documente. */
    public static final int SEUIL = 5;

    @Inject
    Jdbc jdbc;

    /**
     * Nombre de comptes de chacun des baromètres, désignés par leur valeur {@code <code ROME>:<territoire>} ; un baromètre sous
     * le seuil de {@value #SEUIL} comptes est absent du résultat.
     */
    public Map<String, Integer> comptes(List<String> barometres) {
        Map<String, Integer> comptes = new HashMap<>();
        if (barometres.isEmpty()) {
            return comptes;
        }
        jdbc.lister("SELECT barometre, comptes FROM argos_suiveurs_barometres(?)",
                Jdbc.parametres(new Jdbc.Tableau("text", barometres)),
                ligne -> comptes.put(ligne.getString(1), ligne.getInt(2)));
        return comptes;
    }
}
