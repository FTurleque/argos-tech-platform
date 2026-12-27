package io.argos.aigateway;

import java.sql.Connection;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.argos.commun.Jdbc;
import io.argos.horloge.LectureHeure;

/**
 * Plafond journalier de l'instance (Q-1 : 1 000 appels), quota journalier par espace (Q-2 : 100
 * appels), quota journalier par compte pour les demandes explicites d'un utilisateur (20 appels) et
 * sous-budget des résumés de veille, part du quota d'espace réservée aux résumés produits en arrière-plan
 * (50 appels par espace, et par jour pour l'ensemble des éléments sans espace), paramétrables (IAG-03, IAG-06, IAG-18, IAG-19).
 * Le jour est celui du fuseau commun d'Argos ({@code argos.ia.fuseau}, par défaut celui des alertes).
 *
 * <p>Une réservation incrémente atomiquement, dans une seule transaction, le compteur de l'instance
 * et ceux de l'espace et du compte imputés, chacun seulement s'il est sous sa limite : deux demandes
 * simultanées ne peuvent pas dépasser une limite. Seuls les appels transmis au fournisseur sont
 * comptés : un refus de classification ne consomme rien, et une réservation est rendue
 * ({@link #liberer}) quand Ollama n'a pas pu être joint ou que HEIMDALL refuse la demande avant l'inférence.
 */
@ApplicationScoped
public class QuotasIa {

    /** Résultat d'une réservation. */
    enum Reservation { ACCORDEE, PLAFOND_INSTANCE, QUOTA_ESPACE, QUOTA_COMPTE, QUOTA_RESUMES_VEILLE }

    static final String INSTANCE = "INSTANCE";

    /** Portée du sous-budget des résumés de veille des éléments sans espace (actualités personnelles). */
    static final String RESUMES_VEILLE_SANS_ESPACE = "VEILLE_PERSO";

    @Inject
    Clock horloge;

    @Inject
    DataSource dataSource;

    @ConfigProperty(name = "argos.ia.plafond-instance-jour")
    int plafondInstance;

    @ConfigProperty(name = "argos.ia.quota-espace-jour")
    int quotaEspace;

    @ConfigProperty(name = "argos.ia.quota-compte-jour")
    int quotaCompte;

    @ConfigProperty(name = "argos.ia.resumes.quota-jour")
    int quotaResumesVeille;

    @ConfigProperty(name = "argos.ia.fuseau")
    ZoneId fuseau;

    LocalDate aujourdhui() {
        return LectureHeure.jour(horloge.withZone(fuseau));
    }

    /** Vrai si un appel imputé à cet espace ({@code null} : instance seule) serait accepté maintenant. */
    public boolean disponible(UUID espaceId) {
        LocalDate jour = aujourdhui();
        return Jdbc.surConnexion(dataSource, "lecture des quotas IA impossible", connexion -> {
            if (appels(connexion, jour, INSTANCE) >= plafondInstance) {
                return false;
            }
            return espaceId == null || appels(connexion, jour, espaceId.toString()) < quotaEspace;
        });
    }

    /** Portée du compteur d'un compte : « C » suivi des 32 chiffres hexadécimaux de l'identifiant. */
    static String porteeCompte(UUID compteId) {
        return "C" + compteId.toString().replace("-", "");
    }

    Reservation reserver(UUID espaceId) {
        return reserver(espaceId, null, DemandeIa.SousBudget.AUCUN);
    }

    Reservation reserver(UUID espaceId, UUID compteId, DemandeIa.SousBudget sousBudget) {
        LocalDate jour = aujourdhui();
        try {
            return QuarkusTransaction.requiringNew().call(() -> Jdbc.surConnexion(dataSource, "réservation d'un appel IA impossible",
                    connexion -> reserver(connexion, jour, espaceId, compteId, sousBudget)));
        } catch (Refus refus) {
            // Issue prévue : Refus traverse la transaction pour l'annuler, et son motif est le résultat rendu à l'appelant.
            return refus.reservation;
        }
    }

    /** Incrémente les compteurs imputés ; un compteur à sa limite annule la transaction par {@link Refus}. */
    private Reservation reserver(Connection connexion, LocalDate jour, UUID espaceId, UUID compteId,
            DemandeIa.SousBudget sousBudget) {
        if (!incrementer(connexion, jour, INSTANCE, plafondInstance)) {
            throw new Refus(Reservation.PLAFOND_INSTANCE);
        }
        if (espaceId != null && !incrementer(connexion, jour, espaceId.toString(), quotaEspace)) {
            throw new Refus(Reservation.QUOTA_ESPACE);
        }
        if (compteId != null && !incrementer(connexion, jour, porteeCompte(compteId), quotaCompte)) {
            throw new Refus(Reservation.QUOTA_COMPTE);
        }
        if (sousBudget == DemandeIa.SousBudget.RESUMES_VEILLE
                && !incrementer(connexion, jour, porteeResumesVeille(espaceId), quotaResumesVeille)) {
            throw new Refus(Reservation.QUOTA_RESUMES_VEILLE);
        }
        return Reservation.ACCORDEE;
    }

    /** Refus d'une réservation : lancé pour annuler les compteurs déjà incrémentés dans la transaction. */
    private static final class Refus extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private final transient Reservation reservation;

        Refus(Reservation reservation) {
            super(reservation.name(), null, false, false);
            this.reservation = reservation;
        }
    }

    /** Rend une réservation accordée dont l'appel n'a pas été transmis au fournisseur. */
    void liberer(UUID espaceId, UUID compteId, DemandeIa.SousBudget sousBudget) {
        LocalDate jour = aujourdhui();
        Jdbc.surConnexion(dataSource, "restitution d'un appel IA impossible", connexion -> Jdbc.modifierParLot(connexion,
                "UPDATE ia_quota_jour SET appels = appels - 1 WHERE jour = ? AND portee = ? AND appels > 0",
                portees(espaceId, compteId, sousBudget), portee -> Jdbc.parametres(jour, portee)));
    }

    /** Portée du sous-budget des résumés de veille : « V » et les 32 chiffres hexadécimaux de l'espace, ou la portée sans espace. */
    static String porteeResumesVeille(UUID espaceId) {
        return espaceId == null ? RESUMES_VEILLE_SANS_ESPACE : "V" + espaceId.toString().replace("-", "");
    }

    private static List<String> portees(UUID espaceId, UUID compteId, DemandeIa.SousBudget sousBudget) {
        List<String> portees = new ArrayList<>();
        portees.add(INSTANCE);
        if (espaceId != null) {
            portees.add(espaceId.toString());
        }
        if (compteId != null) {
            portees.add(porteeCompte(compteId));
        }
        if (sousBudget == DemandeIa.SousBudget.RESUMES_VEILLE) {
            portees.add(porteeResumesVeille(espaceId));
        }
        return portees;
    }

    private static boolean incrementer(Connection connexion, LocalDate jour, String portee, int limite) {
        if (limite <= 0) {
            return false;
        }
        return Jdbc.unique(connexion, """
                INSERT INTO ia_quota_jour (jour, portee, appels) VALUES (?, ?, 1)
                ON CONFLICT (jour, portee) DO UPDATE SET appels = ia_quota_jour.appels + 1
                WHERE ia_quota_jour.appels < ?
                RETURNING appels
                """, Jdbc.parametres(jour, portee, limite), resultat -> resultat.getInt(1)).isPresent();
    }

    private static int appels(Connection connexion, LocalDate jour, String portee) {
        return Jdbc.unique(connexion, "SELECT appels FROM ia_quota_jour WHERE jour = ? AND portee = ?",
                Jdbc.parametres(jour, portee), resultat -> resultat.getInt(1)).orElse(0);
    }
}
