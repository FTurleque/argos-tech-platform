package io.argos.projectintel;

import java.sql.Connection;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.scm.ActiviteDepot;

/**
 * Écriture de l'activité agrégée et de l'état de la collecte. Traitement technique, exécuté sous
 * l'utilisateur de connexion comme les imports d'inventaire ; la lecture par un utilisateur passe par
 * {@link ActiviteQueries}, sous {@code argos_app}.
 */
@ApplicationScoped
class ActiviteStore {

    private static final int MOTIF_MAX = 500;

    @Inject
    DataSource dataSource;

    @Inject
    Jdbc jdbc;

    /** Date de prochaine collecte de chaque projet déjà collecté, en une requête (AUD-PER-13). */
    @Transactional
    Map<UUID, Instant> prochainesCollectes() {
        return jdbc.lister("SELECT project_id, prochaine_collecte FROM activite_collecte", Jdbc.sansParametre(),
                resultat -> Map.entry(resultat.getObject(1, UUID.class), Conversions.instant(resultat, 2)))
                .stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * Remplace les compteurs des jours {@code debut} à {@code fin} et l'état des jalons, puis marque la
     * collecte à jour. Rejouée sur la même fenêtre, elle produit le même résultat (idempotence).
     */
    @Transactional
    void enregistrer(UUID projectId, LocalDate debut, LocalDate fin, Map<LocalDate, Map<Agregation.Type, Integer>> compteurs,
            List<ActiviteDepot.Jalon> jalons, boolean complet, Instant maintenant, Instant prochaine) {
        Jdbc.surConnexion(dataSource, "enregistrement de l'activité impossible", connexion -> {
            remplacerCompteurs(connexion, projectId, debut, fin, compteurs);
            remplacerJalons(connexion, projectId, jalons, maintenant);
            return Jdbc.modifier(connexion, """
                    INSERT INTO activite_collecte(project_id, etat, derniere_mise_a_jour, prochaine_collecte, complet,
                                                  donnees_depuis, motif, tentee_le)
                    VALUES (?, 'A_JOUR', ?, ?, ?, ?, NULL, ?)
                    ON CONFLICT (project_id) DO UPDATE SET etat = 'A_JOUR',
                        derniere_mise_a_jour = excluded.derniere_mise_a_jour,
                        prochaine_collecte = excluded.prochaine_collecte, complet = excluded.complet,
                        donnees_depuis = LEAST(activite_collecte.donnees_depuis, excluded.donnees_depuis),
                        motif = NULL, tentee_le = excluded.tentee_le
                    """, Jdbc.parametres(projectId, Conversions.utc(maintenant), Conversions.utc(prochaine), complet, debut,
                    Conversions.utc(maintenant)));
        });
    }

    /** Valeur d'un compteur d'activité pour un jour. */
    private record Compteur(LocalDate jour, Agregation.Type type, int valeur) {
    }

    private static void remplacerCompteurs(Connection connexion, UUID projectId, LocalDate debut, LocalDate fin,
            Map<LocalDate, Map<Agregation.Type, Integer>> compteurs) {
        Jdbc.modifier(connexion, "DELETE FROM activite_compteur WHERE project_id = ? AND jour BETWEEN ? AND ?",
                Jdbc.parametres(projectId, debut, fin));
        List<Compteur> lignes = compteurs.entrySet().stream()
                .flatMap(jour -> jour.getValue().entrySet().stream()
                        .map(type -> new Compteur(jour.getKey(), type.getKey(), type.getValue())))
                .toList();
        Jdbc.modifierParLot(connexion, "INSERT INTO activite_compteur(project_id, jour, type, valeur) VALUES (?, ?, ?, ?)",
                lignes, ligne -> Jdbc.parametres(projectId, ligne.jour(), ligne.type().name(), ligne.valeur()));
    }

    private static void remplacerJalons(Connection connexion, UUID projectId, List<ActiviteDepot.Jalon> jalons, Instant maintenant) {
        Jdbc.modifier(connexion, "DELETE FROM activite_jalon WHERE project_id = ?", Jdbc.parametres(projectId));
        Jdbc.modifierParLot(connexion, """
                INSERT INTO activite_jalon(project_id, reference, titre, etat, echeance, tickets_fermes, tickets_total, releve_le)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (project_id, reference) DO NOTHING
                """, jalons, jalon -> Jdbc.parametres(projectId, jalon.reference(), jalon.titre(),
                jalon.ouvert() ? "OUVERT" : "FERME", jalon.echeance(), jalon.ticketsFermes(), jalon.ticketsTotal(),
                Conversions.utc(maintenant)));
    }

    /**
     * Reporte la collecte ({@code REPORTEE_QUOTA} ou {@code ECHEC}) sans toucher aux données ni à la date
     * de dernière mise à jour : l'âge des données affichées reste exact (PIN-05-S1).
     */
    @Transactional
    void reporter(UUID projectId, String etat, Instant prochaine, String motif, Instant maintenant) {
        jdbc.modifier("""
                INSERT INTO activite_collecte(project_id, etat, derniere_mise_a_jour, prochaine_collecte, complet,
                                              donnees_depuis, motif, tentee_le)
                VALUES (?, ?, NULL, ?, true, NULL, ?, ?)
                ON CONFLICT (project_id) DO UPDATE SET etat = excluded.etat,
                    prochaine_collecte = excluded.prochaine_collecte, motif = excluded.motif, tentee_le = excluded.tentee_le
                """, Jdbc.parametres(projectId, etat, Conversions.utc(prochaine), Conversions.couper(motif, MOTIF_MAX),
                Conversions.utc(maintenant)));
    }

    /**
     * Supprime l'historique antérieur au jour {@code limite} (conservation de 13 mois, Q-2) : compteurs
     * des jours plus anciens et jalons relevés avant cette date.
     *
     * @return nombre de lignes supprimées
     */
    @Transactional
    int purger(LocalDate limite, Instant limiteInstant) {
        return Jdbc.surConnexion(dataSource, "purge de l'activité impossible", connexion -> {
            int supprimees = Jdbc.modifier(connexion, "DELETE FROM activite_compteur WHERE jour < ?", Jdbc.parametres(limite));
            supprimees += Jdbc.modifier(connexion, "DELETE FROM activite_jalon WHERE releve_le < ?",
                    Jdbc.parametres(Conversions.utc(limiteInstant)));
            Jdbc.modifier(connexion, "UPDATE activite_collecte SET donnees_depuis = ? WHERE donnees_depuis < ?",
                    Jdbc.parametres(limite, limite));
            return supprimees;
        });
    }
}
