package io.argos.ingestion.tmdb;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import jakarta.inject.Inject;
import jakarta.enterprise.context.ApplicationScoped;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.commun.http.ClientsHttp;
import io.argos.commun.http.LectureBornee;
import io.argos.commun.http.ReponseTropVolumineuse;
import io.argos.ingestion.tmdb.DonneesTmdb.Credit;
import io.argos.ingestion.tmdb.DonneesTmdb.Nom;
import io.argos.ingestion.tmdb.DonneesTmdb.Oeuvre;
import io.argos.ingestion.tmdb.DonneesTmdb.OeuvreLiee;
import io.argos.ingestion.tmdb.DonneesTmdb.Resultat;

/**
 * Client de l'API TMDB v3 (ADR-0045, ENT-02, ENT-05 à ENT-07) : recherche multiple, détails d'un film ou d'une série avec
 * dates de sortie, bandes-annonces et fournisseurs de visionnage en une requête, crédits combinés d'une personne, œuvres
 * d'une collection ou d'une société, noms.
 *
 * <p>Protections : l'adresse de base vient de la configuration ; les identifiants sont des nombres, le texte cherché est
 * encodé ; la clé d'API (secret de configuration, jamais écrite dans le dépôt, un journal ou un message) voyage dans
 * l'en-tête {@code Authorization} et jamais dans l'adresse ; sans clé aucune requête ne part ; aucune redirection n'est
 * suivie ; durée, taille de la réponse et débit local sont bornés ; la réponse est une donnée non fiable ({@link LecteurTmdb}).
 * Chaque appel met à jour {@link EtatTmdb}.
 */
@ApplicationScoped
public class ClientTmdb {

    private static final Logger LOG = Logger.getLogger(ClientTmdb.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String LANGUE = "fr-FR";
    private static final String AJOUTS = "release_dates,videos,watch/providers";
    private static final int HTTP_NON_AUTORISE = 401;
    private static final int HTTP_INTERDIT = 403;
    private static final int HTTP_INTROUVABLE = 404;
    private static final int HTTP_LIMITE = 429;
    private static final int HTTP_ERREUR_SERVEUR = 500;

    private final String base;
    private final String cle;
    private final Duration delai;
    private final long tailleMax;
    private final Clock horloge;
    private final EtatTmdb etat;
    private final LimiteurDebit limiteur;
    private final HttpClient client;

    @Inject
    public ClientTmdb(@ConfigProperty(name = "argos.entites.tmdb.url") String base,
            @ConfigProperty(name = "argos.entites.tmdb.cle") Optional<String> cle,
            @ConfigProperty(name = "argos.entites.tmdb.delai") Duration delai,
            @ConfigProperty(name = "argos.entites.tmdb.taille-max-octets") long tailleMax,
            @ConfigProperty(name = "argos.entites.tmdb.debit-par-seconde") int debitParSeconde, Clock horloge, EtatTmdb etat) {
        this.base = base.replaceAll("/+$", "");
        this.cle = cle.map(String::strip).orElse("");
        this.delai = delai;
        this.tailleMax = tailleMax;
        this.horloge = horloge;
        this.etat = etat;
        this.limiteur = new LimiteurDebit(horloge, debitParSeconde);
        this.client = ClientsHttp.client(delai);
    }

    /** Vrai si une clé d'API est configurée : sans elle, aucun appel n'est fait. */
    public boolean configure() {
        return !cle.isEmpty();
    }

    /** Films, séries et personnes dont le nom correspond au texte. */
    public List<Resultat> chercher(String texte) {
        if (texte == null || texte.isBlank()) {
            throw new IllegalArgumentException("texte cherché vide");
        }
        return lire("/search/multi", "query=" + encoder(texte.strip()) + "&include_adult=false", LecteurTmdb::recherche);
    }

    /** Détails d'un film ou d'une série, avec sorties, bandes-annonces et offres de visionnage. */
    public Oeuvre oeuvre(TypeTmdb type, long id) {
        String chemin = switch (type) {
            case FILM -> "/movie/" + id;
            case SERIE -> "/tv/" + id;
            default -> throw new IllegalArgumentException("pas une œuvre : " + type);
        };
        return lire(chemin, "append_to_response=" + encoder(AJOUTS), racine -> LecteurTmdb.oeuvre(type, id, racine));
    }

    /** Crédits combinés (films et séries) d'une personne, avec sa fonction dans chaque œuvre. */
    public List<Credit> credits(long personne) {
        return lire("/person/" + personne + "/combined_credits", "", LecteurTmdb::credits);
    }

    /** Premiers films d'une collection ou d'une société. */
    public List<OeuvreLiee> oeuvresLiees(TypeTmdb type, long id) {
        return switch (type) {
            case COLLECTION -> lire("/collection/" + id, "", racine -> LecteurTmdb.oeuvresLiees(racine, "parts"));
            case SOCIETE -> lire("/discover/movie", "with_companies=" + id
                    + "&sort_by=primary_release_date.desc&include_adult=false",
                    racine -> LecteurTmdb.oeuvresLiees(racine, "results"));
            default -> throw new IllegalArgumentException("ni collection ni société : " + type);
        };
    }

    /** Nom et autres noms d'une entité. */
    public Nom nom(TypeTmdb type, long id) {
        String chemin = switch (type) {
            case FILM -> "/movie/" + id;
            case SERIE -> "/tv/" + id;
            case PERSONNE -> "/person/" + id;
            case COLLECTION -> "/collection/" + id;
            case SOCIETE -> "/company/" + id;
        };
        return lire(chemin, "", LecteurTmdb::nom);
    }

    @Override
    public String toString() {
        return "ClientTmdb[configure=" + configure() + "]";
    }

    /**
     * Appelle TMDB puis lit la réponse : l'état de santé compte une réussite seulement si la réponse est exploitable, une
     * réponse illisible compte comme un échec.
     */
    private <T> T lire(String chemin, String requete, Function<JsonNode, T> lecteur) {
        if (!configure()) {
            throw new ErreurTmdb(ErreurTmdb.Motif.CLE_ABSENTE, "TMDB : aucune clé d'API configurée");
        }
        if (!limiteur.prendre()) {
            throw new ErreurTmdb(ErreurTmdb.Motif.DEBIT_LOCAL, "TMDB : débit local atteint");
        }
        String complete = base + chemin + "?language=" + LANGUE + (requete.isEmpty() ? "" : "&" + requete);
        HttpRequest requeteHttp = ClientsHttp.requete(URI.create(complete), delai).header("Accept", "application/json")
                .header("Authorization", "Bearer " + cle).build();
        try {
            T resultat = lecteur.apply(envoyer(requeteHttp));
            etat.reussite(horloge.instant());
            return resultat;
        } catch (ErreurTmdb erreur) {
            if (erreur.motif() == ErreurTmdb.Motif.INTROUVABLE) {
                etat.reussite(horloge.instant());
            } else {
                etat.echec(erreur.motif());
                LOG.warnf("TMDB : appel de %s en échec (%s)", chemin, erreur.motif());
            }
            throw erreur;
        }
    }

    private JsonNode envoyer(HttpRequest requete) {
        try {
            HttpResponse<InputStream> reponse = client.send(requete, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream corps = reponse.body()) {
                verifier(reponse);
                return JSON.readTree(LectureBornee.octets(corps, tailleMax));
            }
        } catch (ReponseTropVolumineuse depassement) {
            throw new ErreurTmdb(ErreurTmdb.Motif.REPONSE_TROP_VOLUMINEUSE, "TMDB : réponse trop volumineuse", depassement, null);
        } catch (HttpTimeoutException delaiDepasse) {
            throw new ErreurTmdb(ErreurTmdb.Motif.DELAI, "TMDB : délai dépassé", delaiDepasse, null);
        } catch (IOException illisible) {
            throw motifDe(illisible);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new ErreurTmdb(ErreurTmdb.Motif.INJOIGNABLE, "TMDB : appel interrompu", interruption, null);
        }
    }

    /** Une erreur d'entrée-sortie est une panne de réseau, sauf si Jackson n'a pas pu lire le contenu. */
    private static ErreurTmdb motifDe(IOException erreur) {
        if (erreur instanceof com.fasterxml.jackson.core.JsonProcessingException) {
            return new ErreurTmdb(ErreurTmdb.Motif.REPONSE_INVALIDE, "TMDB : réponse illisible", erreur, null);
        }
        return new ErreurTmdb(ErreurTmdb.Motif.INJOIGNABLE, "TMDB : source injoignable (" + erreur.getClass().getSimpleName() + ")",
                erreur, null);
    }

    private static void verifier(HttpResponse<?> reponse) {
        int statut = reponse.statusCode();
        if (statut == 200) {
            return;
        }
        String message = "TMDB : HTTP " + statut;
        if (statut == HTTP_NON_AUTORISE || statut == HTTP_INTERDIT) {
            throw new ErreurTmdb(ErreurTmdb.Motif.REFUSEE, message);
        }
        if (statut == HTTP_INTROUVABLE) {
            throw new ErreurTmdb(ErreurTmdb.Motif.INTROUVABLE, message);
        }
        if (statut == HTTP_LIMITE) {
            Duration attente = reponse.headers().firstValue("Retry-After").map(ClientTmdb::secondes).orElse(null);
            throw new ErreurTmdb(ErreurTmdb.Motif.LIMITEE, message, null, attente);
        }
        throw new ErreurTmdb(statut >= HTTP_ERREUR_SERVEUR ? ErreurTmdb.Motif.ERREUR_SERVEUR : ErreurTmdb.Motif.REPONSE_INVALIDE,
                message);
    }

    private static Duration secondes(String valeur) {
        try {
            return Duration.ofSeconds(Math.max(0, Long.parseLong(valeur.strip())));
        } catch (NumberFormatException illisible) {
            return null;
        }
    }

    private static String encoder(String texte) {
        return URLEncoder.encode(texte, StandardCharsets.UTF_8);
    }
}
