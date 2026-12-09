package io.argos.ingestion.francetravail;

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
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.commun.http.ClientsHttp;
import io.argos.commun.http.LectureBornee;
import io.argos.commun.http.ReponseTropVolumineuse;
import io.argos.ingestion.francetravail.DonneesMarcheTravail.Reponse;
import io.argos.ingestion.tmdb.LimiteurDebit;

/**
 * Client de l'API Marché du travail de France Travail (ADR-0046, EMP-04) : jeton OAuth2 {@code client_credentials}, puis une
 * requête par indicateur, métier et territoire.
 *
 * <p>Protections : adresses et chemins viennent de la configuration ({@link ParametresMarcheTravail}) ; le code du métier et le
 * territoire sont contrôlés par motif avant de former l'adresse ; les identifiants du client voyagent dans le corps du
 * formulaire de jeton, le jeton dans l'en-tête {@code Authorization}, jamais dans une adresse ; sans configuration aucune
 * requête ne part ; aucune redirection n'est suivie ; durée, taille de la réponse et débit local (jeton compris, sous la limite
 * de 10 appels par seconde de l'API) sont bornés ; la réponse est une donnée non fiable ({@link LecteurMarcheTravail}). Rien
 * de ce qui désigne un baromètre (métier, territoire) ni aucun secret n'est écrit dans un message ou le journal. Chaque appel
 * met à jour {@link EtatMarcheTravail}.
 */
@ApplicationScoped
public class ClientMarcheTravail {

    private static final Logger LOG = Logger.getLogger(ClientMarcheTravail.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern CODE_ROME = Pattern.compile("[A-Z][0-9]{4}");
    private static final Pattern TERRITOIRE = Pattern.compile("FR|REG-[0-9A-Z]{2}|DEP-[0-9A-Z]{2,3}");
    private static final Duration MARGE_JETON = Duration.ofSeconds(60);
    private static final int HTTP_REQUETE_INVALIDE = 400;
    private static final int HTTP_NON_AUTORISE = 401;
    private static final int HTTP_INTERDIT = 403;
    private static final int HTTP_INTROUVABLE = 404;
    private static final int HTTP_LIMITE = 429;
    private static final int HTTP_ERREUR_SERVEUR = 500;

    private final ParametresMarcheTravail parametres;
    private final Clock horloge;
    private final EtatMarcheTravail etat;
    private final LimiteurDebit limiteur;
    private final HttpClient client;
    private String jeton;
    private Instant expiration = Instant.MIN;

    @Inject
    public ClientMarcheTravail(ParametresMarcheTravail parametres, Clock horloge, EtatMarcheTravail etat) {
        this.parametres = parametres;
        this.horloge = horloge;
        this.etat = etat;
        this.limiteur = new LimiteurDebit(horloge, parametres.debitParSeconde());
        this.client = ClientsHttp.client(parametres.delai());
    }

    /** Vrai si les adresses et les identifiants sont réglés : sans eux, aucun appel n'est fait. */
    public boolean configure() {
        return parametres.configure();
    }

    /**
     * Publications d'un indicateur pour un métier et un territoire ; une liste vide si l'API n'a rien publié pour ce couple
     * (404 ou aucune période).
     *
     * @param codeRome   code ROME, une lettre et quatre chiffres
     * @param territoire {@code FR}, {@code REG-<code>} ou {@code DEP-<code>}
     * @throws IllegalArgumentException si le métier ou le territoire est mal formé : aucune requête n'est partie
     * @throws ErreurMarcheTravail      si l'appel échoue ; le motif dit s'il faut reporter, arrêter ou renoncer
     */
    public Reponse publications(IndicateurMarche indicateur, String codeRome, String territoire) {
        if (codeRome == null || !CODE_ROME.matcher(codeRome).matches()) {
            throw new IllegalArgumentException("code ROME mal formé");
        }
        if (territoire == null || !TERRITOIRE.matcher(territoire).matches()) {
            throw new IllegalArgumentException("territoire mal formé");
        }
        if (!configure() || !parametres.ressourceReglee(indicateur)) {
            throw new ErreurMarcheTravail(ErreurMarcheTravail.Motif.NON_CONFIGUREE, "Marché du travail : source non configurée");
        }
        try {
            Reponse reponse = lire(indicateur, parametres.adresse(indicateur, codeRome, territoire));
            etat.reussite(horloge.instant());
            return reponse;
        } catch (ErreurMarcheTravail erreur) {
            if (erreur.motif() != ErreurMarcheTravail.Motif.DEBIT_LOCAL) {
                etat.echec(erreur.motif());
                LOG.warnf("Marché du travail : appel de l'indicateur %s en échec (%s)", indicateur, erreur.motif());
            }
            throw erreur;
        }
    }

    @Override
    public String toString() {
        return "ClientMarcheTravail[configure=" + configure() + "]";
    }

    private Reponse lire(IndicateurMarche indicateur, String adresse) {
        String entete = "Bearer " + jeton();
        reserverAppel();
        HttpRequest requete = ClientsHttp.requete(URI.create(adresse), parametres.delai()).header("Accept", "application/json")
                .header("Authorization", entete).build();
        try {
            JsonNode racine = envoyer(requete, ErreurMarcheTravail.Motif.REFUSEE);
            if (racine == null) {
                return new Reponse(List.of(), 0);
            }
            Reponse reponse = LecteurMarcheTravail.publications(indicateur, racine);
            if (reponse == null) {
                throw new ErreurMarcheTravail(ErreurMarcheTravail.Motif.REPONSE_INVALIDE, "Marché du travail : réponse illisible");
            }
            return reponse;
        } catch (ErreurMarcheTravail erreur) {
            if (erreur.motif() == ErreurMarcheTravail.Motif.REFUSEE) {
                oublierJeton();
            }
            throw erreur;
        }
    }

    private void reserverAppel() {
        if (!limiteur.prendre()) {
            throw new ErreurMarcheTravail(ErreurMarcheTravail.Motif.DEBIT_LOCAL, "Marché du travail : débit local atteint");
        }
    }

    /** Jeton en cours de validité, demandé au service d'authentification s'il manque ou si son terme approche. */
    private synchronized String jeton() {
        if (jeton != null && horloge.instant().isBefore(expiration)) {
            return jeton;
        }
        reserverAppel();
        HttpRequest requete = ClientsHttp.requete(URI.create(parametres.urlJeton()), parametres.delai())
                .header("Accept", "application/json").header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulaireDeJeton())).build();
        try {
            JsonNode racine = envoyer(requete, ErreurMarcheTravail.Motif.JETON_REFUSE);
            return retenir(racine);
        } catch (ErreurMarcheTravail erreur) {
            throw erreur.motif() == ErreurMarcheTravail.Motif.REPONSE_INVALIDE ? jetonInexploitable() : erreur;
        }
    }

    private String retenir(JsonNode racine) {
        JsonNode valeur = racine == null ? null : racine.get("access_token");
        JsonNode duree = racine == null ? null : racine.get("expires_in");
        if (valeur == null || !valeur.isTextual() || valeur.textValue().isBlank() || duree == null || !duree.canConvertToLong()
                || duree.asLong() <= 0) {
            throw jetonInexploitable();
        }
        Duration validite = Duration.ofSeconds(duree.asLong());
        jeton = valeur.textValue();
        expiration = horloge.instant().plus(validite.compareTo(MARGE_JETON) > 0 ? validite.minus(MARGE_JETON) : Duration.ZERO);
        return jeton;
    }

    private static ErreurMarcheTravail jetonInexploitable() {
        return new ErreurMarcheTravail(ErreurMarcheTravail.Motif.JETON_REFUSE, "Marché du travail : jeton refusé ou inexploitable");
    }

    private synchronized void oublierJeton() {
        jeton = null;
        expiration = Instant.MIN;
    }

    private String formulaireDeJeton() {
        StringBuilder formulaire = new StringBuilder("grant_type=client_credentials&client_id=")
                .append(encoder(parametres.identifiant())).append("&client_secret=").append(encoder(parametres.secret()));
        parametres.portee().ifPresent(portee -> formulaire.append("&scope=").append(encoder(portee)));
        return formulaire.toString();
    }

    /**
     * Envoie la requête et lit le corps JSON ; {@code null} pour une absence (404). {@code motifRefus} est le motif d'un
     * refus d'accès (400, 401, 403).
     */
    private JsonNode envoyer(HttpRequest requete, ErreurMarcheTravail.Motif motifRefus) {
        try {
            HttpResponse<InputStream> reponse = client.send(requete, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream corps = reponse.body()) {
                if (reponse.statusCode() == HTTP_INTROUVABLE && motifRefus == ErreurMarcheTravail.Motif.REFUSEE) {
                    return null;
                }
                verifier(reponse, motifRefus);
                return JSON.readTree(LectureBornee.octets(corps, parametres.tailleMax()));
            }
        } catch (ReponseTropVolumineuse depassement) {
            throw new ErreurMarcheTravail(ErreurMarcheTravail.Motif.REPONSE_TROP_VOLUMINEUSE,
                    "Marché du travail : réponse trop volumineuse", depassement, null);
        } catch (HttpTimeoutException delaiDepasse) {
            throw new ErreurMarcheTravail(ErreurMarcheTravail.Motif.DELAI, "Marché du travail : délai dépassé", delaiDepasse, null);
        } catch (JsonProcessingException illisible) {
            throw new ErreurMarcheTravail(ErreurMarcheTravail.Motif.REPONSE_INVALIDE, "Marché du travail : réponse illisible",
                    illisible, null);
        } catch (IOException injoignable) {
            throw new ErreurMarcheTravail(ErreurMarcheTravail.Motif.INJOIGNABLE,
                    "Marché du travail : source injoignable (" + injoignable.getClass().getSimpleName() + ")", injoignable, null);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new ErreurMarcheTravail(ErreurMarcheTravail.Motif.INJOIGNABLE, "Marché du travail : appel interrompu",
                    interruption, null);
        }
    }

    private static void verifier(HttpResponse<?> reponse, ErreurMarcheTravail.Motif motifRefus) {
        int statut = reponse.statusCode();
        if (statut == 200) {
            return;
        }
        String message = "Marché du travail : HTTP " + statut;
        boolean refus = statut == HTTP_NON_AUTORISE || statut == HTTP_INTERDIT
                || statut == HTTP_REQUETE_INVALIDE && motifRefus == ErreurMarcheTravail.Motif.JETON_REFUSE;
        if (refus) {
            throw new ErreurMarcheTravail(motifRefus, message);
        }
        if (statut == HTTP_LIMITE) {
            Duration attente = reponse.headers().firstValue("Retry-After").map(ClientMarcheTravail::secondes).orElse(null);
            throw new ErreurMarcheTravail(ErreurMarcheTravail.Motif.LIMITEE, message, null, attente);
        }
        throw new ErreurMarcheTravail(statut >= HTTP_ERREUR_SERVEUR ? ErreurMarcheTravail.Motif.ERREUR_SERVEUR
                : ErreurMarcheTravail.Motif.REPONSE_INVALIDE, message);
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
