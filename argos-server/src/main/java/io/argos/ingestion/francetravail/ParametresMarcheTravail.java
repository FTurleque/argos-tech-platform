package io.argos.ingestion.francetravail;

import java.net.URI;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Configuration de la source France Travail « Marché du travail » (EMP-04, ADR-0046) : adresses du service d'authentification
 * et de l'API, portée, identifiants du client OAuth2 (secrets de l'exploitant, jamais écrits dans le dépôt, un journal ou un
 * message), chemin de chacune des sept ressources, délais, taille maximale d'une réponse et débit local. Sans adresses,
 * identifiants ni ressource, aucune requête ne part.
 *
 * <p>Les chemins des ressources se règlent par {@code argos.emploi.francetravail.ressources} sous la forme
 * {@code INDICATEUR=/chemin/{rome}/{territoire};…} : {@code {rome}} est remplacé par le code du métier, {@code {territoire}}
 * par le code de territoire d'Argos. Aucun chemin n'est supposé par défaut : ils se relèvent sur la documentation de l'API
 * obtenue avec l'accès (question G-Q68).
 */
@Singleton
public final class ParametresMarcheTravail {

    /** Hôtes pour lesquels http est admis (serveur simulé des tests, machine locale). */
    private static final Set<String> HOTES_LOCAUX = Set.of("localhost", "127.0.0.1", "[::1]");
    private static final String PLACE_METIER = "{rome}";
    private static final String PLACE_TERRITOIRE = "{territoire}";
    private static final Pattern CHEMIN_ADMIS = Pattern.compile("/[A-Za-z0-9_./{}-]*");
    private static final Pattern PLACES = Pattern.compile("\\{[^}]*}");
    private static final String SEPARATEUR_RESSOURCES = ";";

    private final String urlJeton;
    private final String base;
    private final String portee;
    private final String identifiant;
    private final String secret;
    private final Map<IndicateurMarche, String> ressources;
    private final Duration delai;
    private final long tailleMax;
    private final int debitParSeconde;

    /**
     * @throws IllegalArgumentException si une adresse n'est pas en http ou https, si la liste des ressources nomme un
     *                                  indicateur inconnu ou un chemin non admis
     */
    @Inject
    public ParametresMarcheTravail(@ConfigProperty(name = "argos.emploi.francetravail.url-jeton") Optional<String> urlJeton,
            @ConfigProperty(name = "argos.emploi.francetravail.url") Optional<String> base,
            @ConfigProperty(name = "argos.emploi.francetravail.portee") Optional<String> portee,
            @ConfigProperty(name = "argos.emploi.francetravail.identifiant") Optional<String> identifiant,
            @ConfigProperty(name = "argos.emploi.francetravail.secret") Optional<String> secret,
            @ConfigProperty(name = "argos.emploi.francetravail.ressources") Optional<String> ressources,
            @ConfigProperty(name = "argos.emploi.francetravail.delai") Duration delai,
            @ConfigProperty(name = "argos.emploi.francetravail.taille-max-octets") long tailleMax,
            @ConfigProperty(name = "argos.emploi.francetravail.debit-par-seconde") int debitParSeconde) {
        this.urlJeton = adresseConfiguree(urlJeton, "url-jeton");
        this.base = adresseConfiguree(base, "url").replaceAll("/+$", "");
        this.portee = nettoyer(portee);
        this.identifiant = nettoyer(identifiant);
        this.secret = nettoyer(secret);
        this.ressources = lireRessources(nettoyer(ressources));
        this.delai = delai;
        this.tailleMax = tailleMax;
        this.debitParSeconde = debitParSeconde;
    }

    /** Vrai si les deux adresses et les identifiants sont réglés : sans eux, aucune requête ne part. */
    public boolean configure() {
        return !urlJeton.isEmpty() && !base.isEmpty() && !identifiant.isEmpty() && !secret.isEmpty();
    }

    /** Vrai si le chemin de la ressource de cet indicateur est réglé. */
    boolean ressourceReglee(IndicateurMarche indicateur) {
        return ressources.containsKey(indicateur);
    }

    /** Adresse complète de la ressource, métier et territoire déjà contrôlés par l'appelant. */
    String adresse(IndicateurMarche indicateur, String codeRome, String territoire) {
        return base + ressources.get(indicateur).replace(PLACE_METIER, codeRome).replace(PLACE_TERRITOIRE, territoire);
    }

    String urlJeton() {
        return urlJeton;
    }

    Optional<String> portee() {
        return portee.isEmpty() ? Optional.empty() : Optional.of(portee);
    }

    String identifiant() {
        return identifiant;
    }

    String secret() {
        return secret;
    }

    Duration delai() {
        return delai;
    }

    long tailleMax() {
        return tailleMax;
    }

    int debitParSeconde() {
        return debitParSeconde;
    }

    @Override
    public String toString() {
        return "ParametresMarcheTravail[configure=" + configure() + ", ressources=" + ressources.size() + "]";
    }

    private static String nettoyer(Optional<String> valeur) {
        return valeur.map(String::strip).orElse("");
    }

    private static String adresseConfiguree(Optional<String> valeur, String nom) {
        String adresse = nettoyer(valeur);
        if (adresse.isEmpty()) {
            return adresse;
        }
        URI uri = URI.create(adresse);
        if (!"http".equals(uri.getScheme()) && !"https".equals(uri.getScheme()) || uri.getHost() == null) {
            throw new IllegalArgumentException("argos.emploi.francetravail." + nom + " : adresse http ou https attendue");
        }
        if ("http".equals(uri.getScheme()) && !HOTES_LOCAUX.contains(uri.getHost())) {
            throw new IllegalArgumentException("argos.emploi.francetravail." + nom
                    + " : https attendu, http n'est admis que vers la machine locale");
        }
        return adresse;
    }

    private static Map<IndicateurMarche, String> lireRessources(String declarations) {
        Map<IndicateurMarche, String> lues = new EnumMap<>(IndicateurMarche.class);
        if (declarations.isEmpty()) {
            return lues;
        }
        for (String declaration : declarations.split(SEPARATEUR_RESSOURCES)) {
            String[] morceaux = declaration.strip().split("=", 2);
            if (morceaux.length != 2) {
                throw new IllegalArgumentException("argos.emploi.francetravail.ressources : INDICATEUR=/chemin attendu");
            }
            IndicateurMarche indicateur = indicateur(morceaux[0].strip());
            String chemin = morceaux[1].strip();
            if (!CHEMIN_ADMIS.matcher(chemin).matches() || chemin.contains("..") || lues.containsKey(indicateur)
                    || placesInconnues(chemin)) {
                throw new IllegalArgumentException("argos.emploi.francetravail.ressources : chemin non admis pour "
                        + indicateur);
            }
            lues.put(indicateur, chemin);
        }
        return lues;
    }

    private static boolean placesInconnues(String chemin) {
        return PLACES.matcher(chemin).results().map(MatchResult::group)
                .anyMatch(place -> !PLACE_METIER.equals(place) && !PLACE_TERRITOIRE.equals(place));
    }

    private static IndicateurMarche indicateur(String nom) {
        try {
            return IndicateurMarche.valueOf(nom);
        } catch (IllegalArgumentException inconnu) {
            throw new IllegalArgumentException("argos.emploi.francetravail.ressources : indicateur inconnu : " + nom, inconnu);
        }
    }
}
