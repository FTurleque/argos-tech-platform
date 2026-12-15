package io.argos.ingestion.musicbrainz;

import java.time.Duration;
import java.util.Optional;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.argos.ingestion.AdresseSource;
import io.quarkus.runtime.Startup;

/**
 * Configuration de la source MusicBrainz (ENT-17, ADR-0045) : adresse de l'API, contact du {@code User-Agent}, délais,
 * taille maximale d'une réponse, intervalle entre deux requêtes de l'instance et bornes d'un passage de collecte. Le
 * contact est une donnée de l'exploitant, jamais celle d'un utilisateur ; sans lui, aucune requête ne part. L'adresse est en
 * https, http n'étant admis que vers la machine locale ({@link AdresseSource}, ENT-19) : créés au démarrage, les paramètres
 * l'arrêtent si l'adresse est refusée.
 */
@Singleton
@Startup
public final class ParametresMusicBrainz {

    private static final String NOM_APPLICATION = "Argos";

    private final String base;
    private final String contact;
    private final String version;
    private final Duration delai;
    private final long tailleMax;
    private final Duration intervalle;
    private final Duration attenteRecherche;
    private final int pagesMax;

    /**
     * @param contact          adresse électronique ou adresse web de l'exploitant ; vide, la source est inactive
     * @param intervalle       temps minimal entre le départ de deux requêtes, pour toute l'instance
     * @param attenteRecherche temps pendant lequel une recherche d'utilisateur attend son tour avant de renoncer
     * @param pagesMax         nombre maximal de pages de cent éléments lues pour un parcours d'un artiste ou d'un label
     * @param base             adresse de l'API, en https ; http n'est admis que vers la machine locale (ENT-19)
     * @throws IllegalArgumentException si l'adresse est refusée par {@link AdresseSource}, ou si le contact contient un
     *                                  caractère de contrôle ou une parenthèse
     */
    @Inject
    public ParametresMusicBrainz(@ConfigProperty(name = "argos.entites.musicbrainz.url") String base,
            @ConfigProperty(name = "argos.entites.musicbrainz.contact") Optional<String> contact,
            @ConfigProperty(name = "quarkus.application.version", defaultValue = "inconnue") String version,
            @ConfigProperty(name = "argos.entites.musicbrainz.delai") Duration delai,
            @ConfigProperty(name = "argos.entites.musicbrainz.taille-max-octets") long tailleMax,
            @ConfigProperty(name = "argos.entites.musicbrainz.intervalle") Duration intervalle,
            @ConfigProperty(name = "argos.entites.musicbrainz.attente-recherche") Duration attenteRecherche,
            @ConfigProperty(name = "argos.entites.musicbrainz.pages-max") int pagesMax) {
        this.base = AdresseSource.exigerAdresseSure("argos.entites.musicbrainz.url", base).replaceAll("/+$", "");
        this.contact = contact.map(String::strip).orElse("");
        this.version = version;
        this.delai = delai;
        this.tailleMax = tailleMax;
        this.intervalle = intervalle;
        this.attenteRecherche = attenteRecherche;
        this.pagesMax = Math.max(1, pagesMax);
        if (this.contact.chars().anyMatch(caractere -> Character.isISOControl(caractere) || caractere == '(' || caractere == ')')) {
            throw new IllegalArgumentException("argos.entites.musicbrainz.contact : ni caractère de contrôle ni parenthèse");
        }
    }

    /** Vrai si un contact est configuré : sans lui, aucune requête ne part. */
    public boolean configure() {
        return !contact.isEmpty();
    }

    /** {@code User-Agent} que MusicBrainz exige : nom de l'application, version et contact. */
    String agent() {
        return NOM_APPLICATION + "/" + version + " ( " + contact + " )";
    }

    String base() {
        return base;
    }

    Duration delai() {
        return delai;
    }

    long tailleMax() {
        return tailleMax;
    }

    Duration intervalle() {
        return intervalle;
    }

    Duration attenteRecherche() {
        return attenteRecherche;
    }

    /** Nombre maximal de pages lues pour un parcours. */
    public int pagesMax() {
        return pagesMax;
    }

    @Override
    public String toString() {
        return "ParametresMusicBrainz[configure=" + configure() + "]";
    }
}
