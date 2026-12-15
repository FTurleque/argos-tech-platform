package io.argos.entites;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.catalog.TexteComparable;
import io.argos.commun.Jdbc;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.quarkus.scheduler.Scheduled;

/**
 * Reprise des noms normalisés des copies d'entités enregistrées sans eux (migration V60, ENT-21-S4) : toutes les
 * {@code argos.entites.reprise-noms.cadence} (une heure par défaut, {@code off} la désactive), les copies sans nom normalisé
 * reçoivent leur nom et leurs alias passés par {@link TexteComparable#normaliser}, par lots de {@value #LOT}, jusqu'à
 * épuisement. Une fois toutes les copies reprises, un passage ne lit que l'index partiel {@code entite_nom_a_normaliser},
 * vide.
 *
 * <p>Chaque lot est lu puis écrit par des instructions autonomes, sans transaction JTA : aucun verrou n'est tenu pendant la
 * normalisation. L'écriture d'une copie est gardée par le nom et les alias lus : une copie qu'une collecte renomme entre la
 * lecture et l'écriture n'est pas écrasée ; son écriture a posé ses formes, ou le passage suivant la reprend.
 *
 * <p>Frontière d'erreur (arc42 §8.5) : une copie dont la normalisation échoue de façon imprévue est journalisée avec sa
 * cause et laissée sans forme normalisée ; les lots suivent l'ordre des identifiants à partir du dernier lu, si bien que les
 * autres copies sont reprises, puis le point d'entrée planifié relance l'erreur retenue par le bilan du passage.
 */
@ApplicationScoped
public class RepriseNomsEntites {

    private static final Logger LOG = Logger.getLogger(RepriseNomsEntites.class);

    /** Nombre de copies reprises par lot. */
    static final int LOT = 500;

    /** Copie à reprendre : son identifiant, son nom et ses alias tels que lus. */
    private record CopieLue(String identifiant, String nom, List<String> alias) {
    }

    /** Copie normalisée, prête à écrire. */
    private record CopieNormalisee(CopieLue lue, String nomNormalise, List<String> aliasNormalises) {
    }

    @Inject
    Jdbc jdbc;

    /** Normalisation des noms ; un test la remplace pour éprouver la frontière d'erreur et la garde. */
    UnaryOperator<String> normalisation = TexteComparable::normaliser;

    @TacheObservee
    @Scheduled(identity = "entites-reprise-noms", every = "{argos.entites.reprise-noms.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifier() {
        BilanPassage<String> bilan = reprendre();
        if (!bilan.resultats().isEmpty()) {
            LOG.infof("reprise des noms normalisés : %d copie(s) d'entité reprise(s)", bilan.resultats().size());
        }
        bilan.relancerErreurImprevue();
    }

    /**
     * Calcule et enregistre le nom et les alias normalisés de chaque copie qui ne les a pas. Le bilan porte les identifiants
     * des copies reprises et les erreurs imprévues de normalisation retenues.
     */
    public BilanPassage<String> reprendre() {
        ErreursImprevues imprevues = new ErreursImprevues();
        List<String> reprises = new ArrayList<>();
        String dernier = "";
        List<CopieLue> lot;
        do {
            lot = jdbc.lister("""
                    SELECT identifiant, nom, alias FROM entite
                    WHERE nom_normalise IS NULL AND identifiant > ?
                    ORDER BY identifiant LIMIT ?
                    """, Jdbc.parametres(dernier, LOT), ligne -> new CopieLue(ligne.getString(1), ligne.getString(2),
                            Arrays.asList((String[]) ligne.getArray(3).getArray())));
            if (!lot.isEmpty()) {
                dernier = lot.get(lot.size() - 1).identifiant();
                reprises.addAll(enregistrer(lot, imprevues));
            }
        } while (lot.size() == LOT);
        return new BilanPassage<>(reprises, imprevues.retenues());
    }

    /** Enregistre les formes des copies du lot dont la normalisation aboutit ; renvoie les copies reprises. */
    private List<String> enregistrer(List<CopieLue> lot, ErreursImprevues imprevues) {
        List<String> reprises = new ArrayList<>(lot.size());
        for (CopieLue copie : lot) {
            CopieNormalisee normalisee = imprevues.isolerHorsTransaction(LOG, "noms normalisés de l'entité "
                    + copie.identifiant(), () -> normaliser(copie), null);
            if (normalisee != null && ecrire(normalisee)) {
                reprises.add(copie.identifiant());
            }
        }
        return reprises;
    }

    private CopieNormalisee normaliser(CopieLue copie) {
        return new CopieNormalisee(copie, normalisation.apply(copie.nom()),
                copie.alias().stream().map(normalisation).toList());
    }

    /** Écrit les formes si la copie a toujours le nom et les alias lus et reste à reprendre ; vrai si elle est écrite. */
    private boolean ecrire(CopieNormalisee normalisee) {
        CopieLue lue = normalisee.lue();
        return jdbc.modifier("""
                UPDATE entite SET nom_normalise = ?, alias_normalises = ?
                WHERE identifiant = ? AND nom = ? AND alias = ? AND nom_normalise IS NULL
                """, Jdbc.parametres(normalisee.nomNormalise(), new Jdbc.Tableau("text", normalisee.aliasNormalises()),
                lue.identifiant(), lue.nom(), new Jdbc.Tableau("text", lue.alias()))) == 1;
    }
}
