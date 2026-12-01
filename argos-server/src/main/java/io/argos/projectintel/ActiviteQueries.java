package io.argos.projectintel;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.argos.horloge.LectureHeure;
import io.argos.commun.ContexteBase;
import io.argos.commun.Conversions;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Jdbc;

/**
 * Consultation de l'activité d'un projet (PIN-01, PIN-02, PIN-05). La lecture s'exécute sous le rôle
 * {@code argos_app} avec le compte de l'appelant : la RLS des tables d'activité ne laisse voir que les
 * projets des espaces dont il est membre (ADR-0016). Aucune requête ne filtre ni ne regroupe par
 * personne : les tables n'en contiennent aucune (PIN-03).
 */
@ApplicationScoped
public class ActiviteQueries {

    /** Période consultable : de 1 jour à la durée de conservation de l'historique (13 mois, Q-2). */
    public static final int JOURS_MAX = 397;

    @Inject
    Clock horloge;

    @Inject
    DataSource dataSource;

    @ConfigProperty(name = "argos.alerting.fuseau")
    String fuseau;

    /** Activité du projet sur les {@code jours} derniers jours, aujourd'hui compris (fuseau commun). */
    public VueActivite activite(UUID projectId, UUID accountId, int jours) {
        return activite(projectId, accountId, jours, LectureHeure.jour(horloge));
    }

    /** Activité du projet sur les {@code jours} jours qui se terminent le jour {@code fin}. */
    @Transactional
    public VueActivite activite(UUID projectId, UUID accountId, int jours, LocalDate fin) {
        if (jours < 1 || jours > JOURS_MAX) {
            throw new DonneeInvalide("PERIODE_INVALIDE", "la période doit compter de 1 à " + JOURS_MAX + " jours", "jours");
        }
        LocalDate debut = fin.minusDays(jours - 1L);
        return Jdbc.surConnexion(dataSource, "lecture de l'activité impossible", connexion -> {
            ContexteBase.appliquer(connexion, ContexteBase.Contexte.duCompte(accountId));
            return new VueActivite(projectId, new VueActivite.Periode(debut, fin, jours), compteurs(connexion, projectId, debut, fin),
                    jalons(connexion, projectId), fraicheur(connexion, projectId));
        });
    }

    /** Somme d'un type de compteur sur la période. */
    private record Total(Agregation.Type type, int valeur) {
    }

    private static VueActivite.Compteurs compteurs(Connection connexion, UUID projectId, LocalDate debut, LocalDate fin) {
        Map<Agregation.Type, Integer> totaux = new EnumMap<>(Agregation.Type.class);
        Jdbc.lister(connexion, """
                SELECT type, sum(valeur) FROM activite_compteur
                WHERE project_id = ? AND jour BETWEEN ? AND ? GROUP BY type
                """, Jdbc.parametres(projectId, debut, fin),
                resultat -> new Total(Agregation.Type.valueOf(resultat.getString(1)),
                        (int) Math.min(Integer.MAX_VALUE, resultat.getLong(2))))
                .forEach(total -> totaux.put(total.type(), total.valeur()));
        return new VueActivite.Compteurs(nombre(totaux, Agregation.Type.TICKET_OUVERT), nombre(totaux, Agregation.Type.TICKET_FERME),
                nombre(totaux, Agregation.Type.FUSION_OUVERTE), nombre(totaux, Agregation.Type.FUSION_FUSIONNEE),
                nombre(totaux, Agregation.Type.PIPELINE_REUSSI), nombre(totaux, Agregation.Type.PIPELINE_ECHOUE),
                nombre(totaux, Agregation.Type.PIPELINE_AUTRE), nombre(totaux, Agregation.Type.VERSION_PUBLIEE));
    }

    private static int nombre(Map<Agregation.Type, Integer> totaux, Agregation.Type type) {
        return totaux.getOrDefault(type, 0);
    }

    private static List<VueActivite.Jalon> jalons(Connection connexion, UUID projectId) {
        return Jdbc.lister(connexion, """
                SELECT titre, etat, echeance, tickets_fermes, tickets_total FROM activite_jalon WHERE project_id = ?
                ORDER BY etat DESC, echeance NULLS LAST, titre, reference
                """, Jdbc.parametres(projectId), ActiviteQueries::jalon);
    }

    private static VueActivite.Jalon jalon(ResultSet resultat) throws SQLException {
        int fermes = resultat.getInt(4);
        int total = resultat.getInt(5);
        return new VueActivite.Jalon(resultat.getString(1), resultat.getString(2), resultat.getObject(3, LocalDate.class), fermes,
                total, Avancement.calculer(fermes, total).orElse(null));
    }

    private static VueActivite.Fraicheur fraicheur(Connection connexion, UUID projectId) {
        return Jdbc.unique(connexion, """
                SELECT etat, derniere_mise_a_jour, prochaine_collecte, complet, donnees_depuis, motif
                FROM activite_collecte WHERE project_id = ?
                """, Jdbc.parametres(projectId), resultat -> new VueActivite.Fraicheur(resultat.getString(1),
                        Conversions.instant(resultat, 2), Conversions.instant(resultat, 3), resultat.getBoolean(4),
                        resultat.getObject(5, LocalDate.class), resultat.getString(6)))
                .orElseGet(() -> new VueActivite.Fraicheur("JAMAIS_COLLECTE", null, null, false, null, null));
    }
}
