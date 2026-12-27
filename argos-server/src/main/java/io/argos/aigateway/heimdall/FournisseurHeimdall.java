package io.argos.aigateway.heimdall;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.aigateway.FournisseurModele;
import io.argos.commun.http.ClientsHttp;
import io.argos.commun.http.LectureBornee;
import io.quarkus.runtime.StartupEvent;

/**
 * Fournisseur HEIMDALL : passerelle locale de résumé, {@code POST /v1/summaries} avec un jeton porteur. Désactivé par
 * défaut ({@code argos.ia.heimdall.active}) ; actif, il ne sert que les tâches de résumé, que
 * {@code FournisseurModeleParTache} lui adresse.
 *
 * <p>La demande porte le message de la tâche ({@code text}) et le schéma de sa sortie ({@code responseSchema}) ; les
 * consignes d'ARGOS ne sont pas transmises, HEIMDALL applique la sienne. La réponse porte {@code output}, que
 * l'adaptateur resérialise en texte pour la validation de la passerelle ({@code ValidationSortie}). Le jeton vient de
 * la configuration ({@code argos.ia.heimdall.jeton}) et n'est jamais écrit dans un message d'erreur ni un journal.
 *
 * <p>Une demande part une seule fois : aucune répétition, même après un délai dépassé ou une connexion coupée, car
 * HEIMDALL a pu commencer l'inférence. Les refus que HEIMDALL prononce avant toute inférence (400, 401, 403, 413, 415, 422,
 * 429) lèvent {@link RefusAvantInference}, dont la passerelle rend le quota ; les autres statuts et les réponses
 * illisibles lèvent une {@link IOException} ordinaire. Un échange sans réponse (connexion refusée ou trop lente, adresse
 * introuvable, délai dépassé) lève {@link PanneComptee} : HEIMDALL n'a prononcé aucun refus, le quota reste compté.
 * Le délai d'attente dépasse l'échéance totale de HEIMDALL, qui répond lui-même 504 : ARGOS reçoit alors une réponse
 * au lieu d'abandonner un travail en cours. Ce délai borne la
 * demande entière : l'attente des en-têtes puis la lecture du corps, dont le reste est interrompu par
 * {@link LectureBornee} ({@code LectureTropLongue}) si le serveur s'arrête après les en-têtes.
 *
 * <p>L'adresse vient de la configuration d'exploitation, jamais d'une entrée utilisateur ; sans identifiants, en http
 * seulement vers la boucle locale ou vers un hôte que l'exploitant déclare dans {@code argos.ia.heimdall.hotes-http}
 * (le jeton et les textes ne circulent pas en clair ailleurs), en https sinon. Un hôte déclaré est le nom d'un service
 * d'un réseau de conteneurs interne (un seul libellé, sans point) ou {@code host.docker.internal}. Le jeton
 * se compose de caractères visibles. Aucune redirection n'est suivie et aucun mandataire n'est utilisé.
 */
@ApplicationScoped
public class FournisseurHeimdall implements FournisseurModele {

    /** Nom du fournisseur tracé dans le journal des appels. */
    static final String NOM = "HEIMDALL";
    /** Modèle tracé : HEIMDALL choisit seul le sien et ne le révèle pas. */
    static final String MODELE_TRACE = "heimdall";
    /** Échéance totale de HEIMDALL depuis la réception de la demande (contrat HEIMDALL, valeur de laboratoire). */
    static final Duration ECHEANCE_HEIMDALL = Duration.ofSeconds(30);
    /** Texte maximal accepté par HEIMDALL, en caractères (contrat {@code Input.text}). */
    static final int TEXTE_MAX = 12_000;
    /** En-tête de corrélation : identifiant aléatoire par demande, sans lien avec le contenu. */
    static final String ENTETE_CORRELATION = "X-Correlation-Id";

    private static final Set<String> HOTES_BOUCLE_LOCALE = Set.of("127.0.0.1", "localhost", "[::1]");
    private static final Pattern JETON_VISIBLE = Pattern.compile("[\\x21-\\x7E]+");
    /**
     * Hôte déclarable pour le clair : le nom d'un service du réseau interne (un libellé) ou l'alias de l'hôte Docker. Un
     * libellé fait d'un seul nombre, décimal ou hexadécimal, est refusé : un résolveur peut y lire une adresse IPv4.
     */
    private static final Pattern HOTE_EN_CLAIR = Pattern.compile("(?!(?:\\d+|0x[0-9a-f]*)$)"
            + "(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?|host\\.docker\\.internal)");
    private static final int TAILLE_MAX_REPONSE = 1024 * 1024;
    private static final Duration CONNEXION_MAX = Duration.ofSeconds(5);
    private static final int STATUT_CONTEXTE_INSUFFISANT = 422;
    private static final int STATUT_FILE_SATUREE = 429;
    /** Statuts de refus prononcés par HEIMDALL avant toute inférence (entrée, jeton, droit, taille, média, contexte, file). */
    private static final Set<Integer> REFUS_AVANT_INFERENCE = Set.of(HttpURLConnection.HTTP_BAD_REQUEST,
            HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN, HttpURLConnection.HTTP_ENTITY_TOO_LARGE,
            HttpURLConnection.HTTP_UNSUPPORTED_TYPE, STATUT_CONTEXTE_INSUFFISANT, STATUT_FILE_SATUREE);

    @ConfigProperty(name = "argos.ia.heimdall.active")
    boolean active;

    @ConfigProperty(name = "argos.ia.heimdall.url")
    String url;

    @ConfigProperty(name = "argos.ia.heimdall.jeton")
    Optional<String> jeton;

    @ConfigProperty(name = "argos.ia.heimdall.delai")
    Duration delai;

    @ConfigProperty(name = "argos.ia.heimdall.hotes-http")
    Optional<List<String>> hotesHttp = Optional.empty();

    @Inject
    ObjectMapper json;

    private HttpClient client;
    private URI resumes;
    private String autorisation;

    /** Vrai si HEIMDALL est activé par {@code argos.ia.heimdall.active}. */
    public boolean actif() {
        return active;
    }

    void verifierAuDemarrage(@Observes StartupEvent demarrage) {
        initialiser();
    }

    /** Sans effet tant que HEIMDALL est désactivé ; sinon refuse une configuration incomplète ou dangereuse. */
    void initialiser() {
        if (!active) {
            return;
        }
        Set<String> hotesEnClair = hotesEnClairValides();
        URI base = adresseValide(hotesEnClair);
        String jetonPorteur = jetonValide();
        if (delai.compareTo(ECHEANCE_HEIMDALL) <= 0) {
            throw new IllegalStateException("argos.ia.heimdall.delai doit dépasser l'échéance de HEIMDALL ("
                    + ECHEANCE_HEIMDALL.toSeconds() + " s) : " + delai);
        }
        resumes = URI.create(base + "/v1/summaries");
        autorisation = "Bearer " + jetonPorteur;
        client = ClientsHttp.clientSansProxy(CONNEXION_MAX);
    }

    /** Hôtes déclarés pour le clair : chacun un libellé de service ou {@code host.docker.internal}, sans motif ni port. */
    private Set<String> hotesEnClairValides() {
        Set<String> hotes = new LinkedHashSet<>();
        for (String declare : hotesHttp.orElse(List.of())) {
            String hote = declare.strip().toLowerCase(Locale.ROOT);
            if (hote.isEmpty()) {
                continue;
            }
            if (!HOTE_EN_CLAIR.matcher(hote).matches()) {
                throw new IllegalStateException("argos.ia.heimdall.hotes-http invalide : « " + declare.strip()
                        + " » n'est ni un nom de service sans point (adresse IP exclue) ni host.docker.internal");
            }
            hotes.add(hote);
        }
        return hotes;
    }

    /**
     * Adresse de HEIMDALL : http(s) sans identifiants ; le clair (http) n'est admis que sur la boucle locale ou vers un
     * hôte déclaré.
     */
    private URI adresseValide(Set<String> hotesEnClair) {
        URI base = URI.create(url.endsWith("/") ? url.substring(0, url.length() - 1) : url);
        if (!ClientsHttp.adresseHttpNue(base)) {
            throw new IllegalStateException("argos.ia.heimdall.url invalide : adresse http(s) sans identifiants attendue");
        }
        String hote = base.getHost().toLowerCase(Locale.ROOT);
        if (!"https".equals(base.getScheme()) && !HOTES_BOUCLE_LOCALE.contains(hote) && !hotesEnClair.contains(hote)) {
            throw new IllegalStateException("argos.ia.heimdall.url refusée : le jeton et les textes ne partent en clair que vers la"
                    + " boucle locale ou un hôte déclaré par argos.ia.heimdall.hotes-http");
        }
        return base;
    }

    /** Jeton porteur : non vide, en caractères visibles (un autre caractère ferait échouer l'en-tête en citant la valeur). */
    private String jetonValide() {
        String valeur = jeton.map(String::strip).orElse("");
        if (valeur.isEmpty()) {
            throw new IllegalStateException("argos.ia.heimdall.jeton absent : HEIMDALL actif exige un jeton porteur");
        }
        if (!JETON_VISIBLE.matcher(valeur).matches()) {
            throw new IllegalStateException("argos.ia.heimdall.jeton invalide : caractères visibles sans espace attendus");
        }
        return valeur;
    }

    @Override
    public String nom(String tache) {
        return NOM;
    }

    @Override
    public Reponse executer(Requete demande) throws IOException, InterruptedException {
        if (client == null) {
            throw new IllegalStateException("HEIMDALL désactivé : aucune demande ne doit lui parvenir");
        }
        if (demande.message().length() > TEXTE_MAX) {
            throw new RefusAvantInference("message de " + demande.message().length() + " caractères, HEIMDALL en accepte "
                    + TEXTE_MAX + " : demande non envoyée");
        }
        String correlation = UUID.randomUUID().toString();
        Map<String, Object> corps = Map.of("text", demande.message(), "responseSchema", demande.schema());
        HttpRequest requete = ClientsHttp.requete(resumes, delai)
                .header("Content-Type", "application/json")
                .header("Authorization", autorisation)
                .header(ENTETE_CORRELATION, correlation)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(corps), StandardCharsets.UTF_8))
                .build();
        long debutNanos = System.nanoTime();
        HttpResponse<InputStream> reponse = envoyer(requete, correlation);
        byte[] octets;
        try (InputStream flux = reponse.body()) {
            int statut = reponse.statusCode();
            if (statut != HttpURLConnection.HTTP_OK) {
                throw refus(statut, correlation);
            }
            octets = LectureBornee.octets(flux, TAILLE_MAX_REPONSE, delai.minusNanos(System.nanoTime() - debutNanos));
        }
        return new Reponse(json.writeValueAsString(sortie(octets, correlation)), MODELE_TRACE, 0, 0, BigDecimal.ZERO);
    }

    /** Envoie la demande une fois ; un échange sans réponse est une panne comptée, qui garde l'erreur du client en cause. */
    private HttpResponse<InputStream> envoyer(HttpRequest requete, String correlation) throws IOException, InterruptedException {
        try {
            return client.send(requete, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException erreur) {
            throw new PanneComptee("aucune réponse de HEIMDALL (corrélation " + correlation + ")", erreur);
        }
    }

    /** Objet {@code output} de la réponse ; un corps illisible n'est jamais cité, ni par son texte ni par la cause. */
    private JsonNode sortie(byte[] octets, String correlation) throws IOException {
        JsonNode sortie;
        try {
            sortie = json.readTree(octets).path("output");
        } catch (JsonProcessingException illisible) {
            throw new IOException("réponse de HEIMDALL illisible (corrélation " + correlation + ")");
        }
        if (!sortie.isObject()) {
            throw new IOException("réponse de HEIMDALL sans objet output (corrélation " + correlation + ")");
        }
        return sortie;
    }

    /** Erreur d'un statut non 200 : refus antérieur à l'inférence, ou issue inconnue. Le corps n'est pas lu. */
    private static IOException refus(int statut, String correlation) {
        String message = "HEIMDALL a répondu " + statut + " (corrélation " + correlation + ")";
        return REFUS_AVANT_INFERENCE.contains(statut) ? new RefusAvantInference(message) : new IOException(message);
    }
}
