package io.argos.ingestion;

import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.EnumMap;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.commun.http.ClientsHttp;
import io.argos.commun.http.LectureBornee;
import io.argos.commun.http.LectureTropLongue;
import io.argos.commun.http.ReponseTropVolumineuse;
import io.argos.commun.http.StatutsHttp;

/**
 * Appel borné d'une source externe (ARCH-0053) : client de {@link ClientsHttp} (aucune redirection suivie, délai de
 * connexion), corps lu sous la taille maximale et le délai de la source par {@link LectureBornee} pour un statut 200
 * seulement. Un dépassement de taille, un délai, une panne, une interruption ou un contenu JSON illisible deviennent une
 * {@link Defaillance}, que la source change en son propre motif ({@link Traduction}, en général {@link #traduction}). Le
 * classement des statuts, l'authentification, le débit et le décodage restent à la source.
 */
public final class AppelBorne {

    private static final ObjectMapper JSON = new ObjectMapper();

    /** Défaillance d'un appel, indépendante de la source, et nom du motif commun qui la porte chez chaque source. */
    public enum Defaillance {
        /** Réponse au-delà de la taille maximale. */
        TROP_VOLUMINEUSE("REPONSE_TROP_VOLUMINEUSE"),
        /** Délai dépassé, avant les en-têtes ou pendant la lecture du corps. */
        DELAI("DELAI"),
        /** Source injoignable. */
        INJOIGNABLE("INJOIGNABLE"),
        /** Appel interrompu, compté comme une source injoignable : l'indicateur d'interruption du fil est rétabli. */
        INTERROMPU("INJOIGNABLE"),
        /** Contenu JSON illisible. */
        ILLISIBLE("REPONSE_INVALIDE");

        private final String motifCommun;

        Defaillance(String motifCommun) {
            this.motifCommun = motifCommun;
        }
    }

    /** Change une défaillance en erreur de la source, avec le message et la cause donnés. */
    @FunctionalInterface
    public interface Traduction {
        ErreurSource erreur(Defaillance defaillance, String message, Throwable cause);
    }

    /** Erreur d'une source construite à partir de son motif. */
    @FunctionalInterface
    public interface FabriqueErreur<M extends Enum<M> & MotifSource> {
        ErreurSource erreur(M motif, String message, Throwable cause);
    }

    /**
     * Réponse d'un appel.
     *
     * @param corps corps lu sous la taille maximale pour un statut 200, vide sinon
     */
    public record Reponse(int statut, HttpHeaders entetes, byte[] corps) {
    }

    private final String source;
    private final Duration delai;
    private final long tailleMax;
    private final Traduction traduction;
    private final HttpClient client;

    /**
     * @param source     nom de la source, en tête de chaque message
     * @param delai      délai de connexion du client, puis durée maximale de lecture d'un corps
     * @param tailleMax  taille maximale d'un corps, en octets
     * @param traduction changement d'une défaillance en erreur de la source
     */
    public AppelBorne(String source, Duration delai, long tailleMax, Traduction traduction) {
        this.source = source;
        this.delai = delai;
        this.tailleMax = tailleMax;
        this.traduction = traduction;
        this.client = ClientsHttp.client(delai);
    }

    /**
     * Traduction de chaque défaillance vers le motif commun de même nom de la source.
     *
     * @throws IllegalArgumentException si un motif commun manque aux motifs de la source
     */
    public static <M extends Enum<M> & MotifSource> Traduction traduction(Class<M> motifs, FabriqueErreur<M> fabrique) {
        EnumMap<Defaillance, M> correspondance = new EnumMap<>(Defaillance.class);
        for (Defaillance defaillance : Defaillance.values()) {
            correspondance.put(defaillance, Enum.valueOf(motifs, defaillance.motifCommun));
        }
        return (defaillance, message, cause) -> fabrique.erreur(correspondance.get(defaillance), message, cause);
    }

    /** Envoie la requête et lit le corps d'une réponse 200. */
    public Reponse envoyer(HttpRequest requete) {
        try {
            HttpResponse<InputStream> reponse = client.send(requete, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream flux = reponse.body()) {
                byte[] corps = reponse.statusCode() == StatutsHttp.SUCCES
                        ? LectureBornee.octets(flux, tailleMax, delai) : new byte[0];
                return new Reponse(reponse.statusCode(), reponse.headers(), corps);
            }
        } catch (ReponseTropVolumineuse depassement) {
            throw traduction.erreur(Defaillance.TROP_VOLUMINEUSE, source + " : réponse trop volumineuse", depassement);
        } catch (HttpTimeoutException | LectureTropLongue delaiDepasse) {
            throw traduction.erreur(Defaillance.DELAI, source + " : délai dépassé", delaiDepasse);
        } catch (IOException injoignable) {
            throw injoignable(injoignable);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw traduction.erreur(Defaillance.INTERROMPU, source + " : appel interrompu", interruption);
        }
    }

    /** Arbre JSON d'un corps lu ; un corps vide donne {@code null} ou un nœud manquant, selon Jackson. */
    public JsonNode json(byte[] corps) {
        try {
            return JSON.readTree(corps);
        } catch (JsonProcessingException illisible) {
            throw traduction.erreur(Defaillance.ILLISIBLE, source + " : réponse illisible", illisible);
        } catch (IOException injoignable) {
            throw injoignable(injoignable);
        }
    }

    private ErreurSource injoignable(IOException erreur) {
        return traduction.erreur(Defaillance.INJOIGNABLE,
                source + " : source injoignable (" + erreur.getClass().getSimpleName() + ")", erreur);
    }
}
