package io.argos.ingestion.musicbrainz;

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
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.commun.http.ClientsHttp;
import io.argos.commun.http.LectureBornee;
import io.argos.commun.http.ReponseTropVolumineuse;
import io.argos.ingestion.RetryPolicy;
import io.argos.ingestion.Sleeper;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Credit;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Edition;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Genre;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Groupe;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Identite;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Resultat;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.SousLabel;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Tranche;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * Client de l'API MusicBrainz (ADR-0045, ENT-12 à ENT-17) : recherche d'artistes et de labels, identité, groupes de
 * parutions, éditions, crédits et sous-labels.
 *
 * <p>Protections : l'adresse de base vient de la configuration ; les identifiants ont la forme d'un MBID et le texte cherché
 * est échappé puis encodé ; le {@code User-Agent} nomme Argos, sa version et le contact de l'exploitant, sans quoi aucune
 * requête ne part ; aucune redirection n'est suivie, sauf une fois, vers l'identifiant courant d'une entité fusionnée de la
 * même ressource ; durée et taille de la réponse sont bornées ; la réponse est une donnée non fiable
 * ({@link LecteurMusicBrainz}).
 *
 * <p>Débit (ENT-17) : toutes les requêtes de l'instance partent à la file, au plus une par {@code intervalle}, dans l'ordre
 * d'arrivée. Une recherche d'utilisateur n'attend qu'un temps borné et ne reprend pas ; un passage de collecte attend son
 * tour et, sur une réponse 503 ou 429, recule de la durée demandée par la source avant de reprendre la même requête.
 * Chaque appel met à jour {@link EtatMusicBrainz}.
 */
@ApplicationScoped
public class ClientMusicBrainz {

    private static final Logger LOG = Logger.getLogger(ClientMusicBrainz.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Duration DUREE_CACHE = Duration.ofDays(30);
    /** Éléments demandés par page d'un parcours ; le parcours avance de cette taille, quel que soit le nombre d'éléments gardés. */
    public static final int TAILLE_PAGE = LecteurMusicBrainz.ELEMENTS_MAX;
    private static final int RESULTATS_RECHERCHE = 25;
    private static final int HTTP_OK = 200;
    private static final int HTTP_NON_AUTORISE = 401;
    private static final int HTTP_INTERDIT = 403;
    private static final int HTTP_INTROUVABLE = 404;
    private static final int HTTP_LIMITE = 429;
    private static final int HTTP_ERREUR_SERVEUR = 500;
    private static final int HTTP_INDISPONIBLE = 503;
    private static final List<Integer> REDIRECTIONS = List.of(301, 302, 307, 308);

    /** Requête à envoyer : chemin, paramètres, mode de la file et, pour une consultation, l'identifiant demandé. */
    private record Appel(String chemin, String parametres, boolean interactif, String mbid) {

        /** Chemin sans l'identifiant, ou {@code null} pour un parcours : seule une consultation peut être redirigée. */
        String prefixe() {
            return mbid == null ? null : chemin.substring(0, chemin.length() - mbid.length());
        }

        Appel redirige(String nouveauMbid) {
            return new Appel(prefixe() + nouveauMbid, parametres, interactif, nouveauMbid);
        }
    }

    /** Réponse d'un envoi : statut, texte (pour un 200 seulement), adresse de redirection et délai demandé. */
    private record Retour(int statut, String texte, String emplacement, Duration reessayerApres) {
    }

    private final ParametresMusicBrainz parametres;
    private final Clock horloge;
    private final Sleeper sommeil;
    private final RetryPolicy reprise;
    private final EtatMusicBrainz etat;
    private final CacheMusicBrainz cache;
    private final HttpClient client;
    private final ReentrantLock file = new ReentrantLock(true);
    private final AtomicInteger enAttente = new AtomicInteger();
    private final Counter limitations;
    private Instant prochainDepart;

    @Inject
    public ClientMusicBrainz(ParametresMusicBrainz parametres, Clock horloge, Sleeper sommeil, RetryPolicy reprise,
            EtatMusicBrainz etat, CacheMusicBrainz cache, MeterRegistry registre) {
        this.parametres = parametres;
        this.horloge = horloge;
        this.sommeil = sommeil;
        this.reprise = reprise;
        this.etat = etat;
        this.cache = cache;
        this.client = ClientsHttp.client(parametres.delai());
        this.limitations = Counter.builder("argos.musicbrainz.limitations")
                .description("Réponses 503 ou 429 de MusicBrainz").register(registre);
        Gauge.builder("argos.musicbrainz.file", enAttente, AtomicInteger::get)
                .description("Requêtes MusicBrainz en attente de leur créneau").register(registre);
    }

    /** Vrai si un contact est configuré : sans lui, aucun appel n'est fait. */
    public boolean configure() {
        return parametres.configure();
    }

    /** Artistes ou labels dont le nom correspond au texte ; recherche d'un utilisateur, sans reprise. */
    public List<Resultat> chercher(Genre genre, String texte) {
        if (texte == null || texte.isBlank()) {
            throw new IllegalArgumentException("texte cherché vide");
        }
        String borne = texte.strip();
        borne = borne.length() > DonneesMusicBrainz.TEXTE_MAX ? borne.substring(0, DonneesMusicBrainz.TEXTE_MAX) : borne;
        String phrase = "\"" + borne.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        Appel appel = new Appel("/" + genre.chemin(), "query=" + encoder(phrase) + "&limit=" + RESULTATS_RECHERCHE, true, null);
        return lire(appel, null, racine -> LecteurMusicBrainz.recherche(racine, genre));
    }

    /** Identité courante d'un artiste ou d'un label ; un identifiant fusionné rend celui de l'entité qui l'a absorbé. */
    public Identite identite(Genre genre, String mbid) {
        return lireIdentite(genre, mbid, false);
    }

    /**
     * Identité demandée par un utilisateur : comme une recherche, elle n'attend son tour que le temps accordé et ne reprend pas
     * sur un 503 ou un 429, pour ne pas retenir la requête HTTP derrière la collecte.
     */
    public Identite identiteEnLigne(Genre genre, String mbid) {
        return lireIdentite(genre, mbid, true);
    }

    private Identite lireIdentite(Genre genre, String mbid, boolean interactif) {
        Appel appel = consultation("/" + genre.chemin() + "/", mbid, "inc=aliases", interactif);
        return lire(appel, "identite-" + genre.chemin(), racine -> LecteurMusicBrainz.identite(racine, mbid));
    }

    /** Une page des groupes de parutions d'un artiste, avec le crédit de chacun. */
    public Tranche<Groupe> groupes(String artiste, int decalage) {
        Appel appel = parcours("/release-group", "artist=" + exigerMbid(artiste) + "&inc=artist-credits", decalage);
        return lire(appel, null, LecteurMusicBrainz::groupes);
    }

    /** Une page des éditions d'un artiste ou d'un label, avec le groupe, le format, le pays et les labels de chacune. */
    public Tranche<Edition> editionsDe(Genre genre, String mbid, int decalage) {
        Appel appel = parcours("/release", genre.chemin() + "=" + exigerMbid(mbid) + "&inc=release-groups+labels+media", decalage);
        return lire(appel, null, LecteurMusicBrainz::editions);
    }

    /** Crédits de production, de composition et d'arrangement d'un artiste sur des éditions. */
    public List<Credit> credits(String artiste) {
        return lire(consultation("/artist/", artiste, "inc=release-rels"), null, LecteurMusicBrainz::credits);
    }

    /** Groupe de parutions d'une édition ; gardé en cache, un groupe ne change pas d'édition. */
    public Optional<Groupe> groupeDeLEdition(String edition) {
        return lire(consultation("/release/", edition, "inc=release-groups"), "groupe-edition",
                LecteurMusicBrainz::groupeDeLEdition);
    }

    /** Labels que possède un label par une relation datée. */
    public List<SousLabel> sousLabels(String label) {
        return lire(consultation("/label/", label, "inc=label-rels"), null, LecteurMusicBrainz::sousLabels);
    }

    @Override
    public String toString() {
        return "ClientMusicBrainz[configure=" + configure() + "]";
    }

    private Appel consultation(String prefixe, String mbid, String parametresDeConsultation) {
        return consultation(prefixe, mbid, parametresDeConsultation, false);
    }

    private Appel consultation(String prefixe, String mbid, String parametresDeConsultation, boolean interactif) {
        return new Appel(prefixe + exigerMbid(mbid), parametresDeConsultation, interactif, mbid);
    }

    private Appel parcours(String chemin, String filtre, int decalage) {
        return new Appel(chemin, filtre + "&limit=" + TAILLE_PAGE + "&offset=" + Math.max(0, decalage), false, null);
    }

    private static String exigerMbid(String mbid) {
        if (!LecteurMusicBrainz.estMbid(mbid)) {
            throw new IllegalArgumentException("identifiant MusicBrainz mal formé");
        }
        return mbid;
    }

    /**
     * Appelle MusicBrainz puis lit la réponse, depuis le cache si {@code ressource} en désigne un. L'état de santé compte une
     * réussite seulement si la réponse est exploitable ; une réponse illisible compte comme un échec.
     */
    private <T> T lire(Appel appel, String ressource, Function<JsonNode, T> lecteur) {
        if (!configure()) {
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.CONTACT_ABSENT, "MusicBrainz : aucun contact configuré");
        }
        try {
            T resultat = lireDuCacheOuDeLaSource(appel, ressource, lecteur);
            etat.reussite(horloge.instant());
            return resultat;
        } catch (ErreurMusicBrainz erreur) {
            if (erreur.motif() == ErreurMusicBrainz.Motif.INTROUVABLE) {
                etat.reussite(horloge.instant());
            } else if (erreur.motif() != ErreurMusicBrainz.Motif.FILE_PLEINE) {
                etat.echec(erreur.motif());
                LOG.warnf("MusicBrainz : appel de %s en échec (%s)", appel.chemin().replaceAll("[0-9a-f-]{36}", "<mbid>"),
                        erreur.motif());
            }
            throw erreur;
        }
    }

    private <T> T lireDuCacheOuDeLaSource(Appel appel, String ressource, Function<JsonNode, T> lecteur) {
        if (ressource != null) {
            Optional<String> gardee = cache.lire(appel.mbid(), ressource, horloge.instant().minus(DUREE_CACHE));
            if (gardee.isPresent()) {
                return lecteur.apply(analyser(gardee.get()));
            }
        }
        String texte = obtenir(appel);
        T resultat = lecteur.apply(analyser(texte));
        if (ressource != null) {
            cache.ecrire(appel.mbid(), ressource, texte, horloge.instant());
        }
        return resultat;
    }

    /** Texte de la réponse ; une consultation d'un identifiant fusionné est reprise une fois à l'identifiant courant. */
    private String obtenir(Appel appel) {
        Retour retour = envoyerAvecReprises(appel);
        if (REDIRECTIONS.contains(retour.statut())) {
            Optional<String> courant = identifiantCourant(appel, retour.emplacement());
            if (courant.isEmpty()) {
                throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.REPONSE_INVALIDE, "MusicBrainz : redirection refusée");
            }
            retour = envoyerAvecReprises(appel.redirige(courant.get()));
        }
        return verifier(retour);
    }

    /** Identifiant vers lequel redirige MusicBrainz, s'il est de la même ressource, du même serveur et bien formé. */
    private Optional<String> identifiantCourant(Appel appel, String emplacement) {
        if (appel.prefixe() == null || emplacement == null) {
            return Optional.empty();
        }
        try {
            URI base = URI.create(parametres.base() + appel.chemin());
            URI cible = base.resolve(emplacement);
            String prefixe = URI.create(parametres.base()).getPath() + appel.prefixe();
            boolean memeServeur = base.getScheme().equals(cible.getScheme()) && base.getHost().equals(cible.getHost())
                    && base.getPort() == cible.getPort();
            String chemin = cible.getPath();
            if (memeServeur && chemin != null && chemin.startsWith(prefixe)
                    && LecteurMusicBrainz.estMbid(chemin.substring(prefixe.length()))) {
                return Optional.of(chemin.substring(prefixe.length()));
            }
            return Optional.empty();
        } catch (IllegalArgumentException illisible) {
            return Optional.empty();
        }
    }

    /** Envoie la requête à son tour ; sur un 503 ou un 429, recule puis reprend la même requête, dans la limite des reprises. */
    private Retour envoyerAvecReprises(Appel appel) {
        int tentatives = appel.interactif() ? 1 : reprise.maxAttempts();
        for (int tentative = 1;; tentative++) {
            prendreCreneau(appel.interactif());
            Retour retour = envoyer(appel);
            if (retour.statut() != HTTP_INDISPONIBLE && retour.statut() != HTTP_LIMITE) {
                return retour;
            }
            etat.reponseLimitee();
            limitations.increment();
            if (tentative >= tentatives) {
                throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.LIMITEE, "MusicBrainz : HTTP " + retour.statut(), null,
                        retour.reessayerApres());
            }
            reculer(reprise.delayAfter(tentative, Optional.ofNullable(retour.reessayerApres())));
        }
    }

    /** Reporte le départ de la prochaine requête de l'instance d'au moins la durée donnée. */
    private void reculer(Duration duree) {
        file.lock();
        try {
            Instant limite = horloge.instant().plus(duree);
            if (prochainDepart == null || limite.isAfter(prochainDepart)) {
                prochainDepart = limite;
            }
        } finally {
            file.unlock();
        }
    }

    /**
     * Attend son tour dans la file de l'instance, puis réserve le créneau suivant. Une recherche d'utilisateur n'attend ni le
     * verrou ni l'heure de départ au-delà du délai accordé : elle renonce sans envoyer de requête.
     */
    private void prendreCreneau(boolean interactif) {
        enAttente.incrementAndGet();
        try {
            if (!verrouiller(interactif)) {
                throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.FILE_PLEINE, "MusicBrainz : file des requêtes pleine");
            }
            try {
                Duration attente = prochainDepart == null ? Duration.ZERO : Duration.between(horloge.instant(), prochainDepart);
                if (!attente.isNegative() && !attente.isZero()) {
                    if (interactif && attente.compareTo(parametres.attenteRecherche()) > 0) {
                        throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.FILE_PLEINE,
                                "MusicBrainz : file des requêtes pleine");
                    }
                    sommeil.sleep(attente);
                }
                prochainDepart = horloge.instant().plus(parametres.intervalle());
            } finally {
                file.unlock();
            }
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.INJOIGNABLE, "MusicBrainz : attente interrompue", interruption,
                    null);
        } finally {
            enAttente.decrementAndGet();
        }
    }

    private boolean verrouiller(boolean interactif) throws InterruptedException {
        if (interactif) {
            return file.tryLock(parametres.attenteRecherche().toMillis(), TimeUnit.MILLISECONDS);
        }
        file.lockInterruptibly();
        return true;
    }

    private Retour envoyer(Appel appel) {
        URI adresse = URI.create(parametres.base() + appel.chemin() + "?" + appel.parametres() + "&fmt=json");
        HttpRequest requete = ClientsHttp.requete(adresse, parametres.delai()).setHeader("User-Agent", parametres.agent())
                .header("Accept", "application/json").build();
        try {
            HttpResponse<InputStream> reponse = client.send(requete, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream corps = reponse.body()) {
                int statut = reponse.statusCode();
                String texte = statut == HTTP_OK
                        ? new String(LectureBornee.octets(corps, parametres.tailleMax()), StandardCharsets.UTF_8) : "";
                return new Retour(statut, texte, reponse.headers().firstValue("Location").orElse(null),
                        reponse.headers().firstValue("Retry-After").map(ClientMusicBrainz::secondes).orElse(null));
            }
        } catch (ReponseTropVolumineuse depassement) {
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.REPONSE_TROP_VOLUMINEUSE,
                    "MusicBrainz : réponse trop volumineuse", depassement, null);
        } catch (HttpTimeoutException delaiDepasse) {
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.DELAI, "MusicBrainz : délai dépassé", delaiDepasse, null);
        } catch (IOException illisible) {
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.INJOIGNABLE,
                    "MusicBrainz : source injoignable (" + illisible.getClass().getSimpleName() + ")", illisible, null);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.INJOIGNABLE, "MusicBrainz : appel interrompu", interruption,
                    null);
        }
    }

    private static String verifier(Retour retour) {
        int statut = retour.statut();
        if (statut == HTTP_OK) {
            return retour.texte();
        }
        String message = "MusicBrainz : HTTP " + statut;
        if (statut == HTTP_INTROUVABLE) {
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.INTROUVABLE, message);
        }
        if (statut == HTTP_NON_AUTORISE || statut == HTTP_INTERDIT || statut == 400) {
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.REFUSEE, message);
        }
        throw new ErreurMusicBrainz(statut >= HTTP_ERREUR_SERVEUR ? ErreurMusicBrainz.Motif.ERREUR_SERVEUR
                : ErreurMusicBrainz.Motif.REPONSE_INVALIDE, message);
    }

    private static JsonNode analyser(String texte) {
        try {
            return JSON.readTree(texte);
        } catch (JsonProcessingException illisible) {
            throw new ErreurMusicBrainz(ErreurMusicBrainz.Motif.REPONSE_INVALIDE, "MusicBrainz : réponse illisible", illisible,
                    null);
        }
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
