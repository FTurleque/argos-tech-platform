package io.argos.ingestion.musicbrainz;

import java.time.Duration;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.eclipse.microprofile.config.Config;

import io.argos.ingestion.AccesSource;
import io.quarkus.runtime.Startup;

/**
 * Configuration de la source MusicBrainz (ENT-17, ADR-0045) : adresse de l'API, contact du {@code User-Agent}, délais,
 * taille maximale d'une réponse, intervalle entre deux requêtes de l'instance et bornes d'un passage de collecte. Le
 * contact est une donnée de l'exploitant, jamais celle d'un utilisateur ; sans lui, aucune requête ne part. L'adresse est en
 * https, http n'étant admis que vers la machine locale ({@link AccesSource}, ENT-19) : créés au démarrage, les paramètres
 * l'arrêtent si l'adresse est refusée.
 */
@Singleton
@Startup
public final class ParametresMusicBrainz {

    private static final String PREFIXE = "argos.entites.musicbrainz";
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
     * @param configuration propriétés {@code argos.entites.musicbrainz.*} : accès à la source ({@link AccesSource}), son
     *                      identification étant {@code contact} ; {@code intervalle}, temps minimal entre le départ de deux
     *                      requêtes de l'instance ; {@code attente-recherche}, temps pendant lequel une recherche
     *                      d'utilisateur attend son tour avant de renoncer ; {@code pages-max}, nombre maximal de pages de
     *                      cent éléments lues pour un parcours d'un artiste ou d'un label
     * @throws IllegalArgumentException si l'adresse est refusée, ou si le contact contient un caractère de contrôle ou une
     *                                  parenthèse
     */
    @Inject
    public ParametresMusicBrainz(Config configuration) {
        AccesSource acces = AccesSource.lire(configuration, PREFIXE, "contact");
        this.base = acces.base();
        this.contact = acces.identification();
        this.version = configuration.getOptionalValue("quarkus.application.version", String.class).orElse("inconnue");
        this.delai = acces.delai();
        this.tailleMax = acces.tailleMaxOctets();
        this.intervalle = configuration.getValue(PREFIXE + ".intervalle", Duration.class);
        this.attenteRecherche = configuration.getValue(PREFIXE + ".attente-recherche", Duration.class);
        this.pagesMax = Math.max(1, configuration.getValue(PREFIXE + ".pages-max", Integer.class));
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
