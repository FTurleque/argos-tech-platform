package io.argos.testsupport;

import java.util.Map;

import io.argos.catalog.media.FamilleMedia;
import io.argos.catalog.media.FicheMedia;
import io.argos.catalog.media.RegleMedia;
import io.argos.testsupport.StubServer.Stub;

/** Flux RSS et fiches de médias fictifs des tests de collecte : le serveur de flux est simulé, aucun média réel n'est joint. */
public final class FluxMedias {

    public static final String NOM = "Mad Movies (test)";
    public static final String IDENTIFIANT = "mad-movies-test";
    public static final String CHEMIN = "/flux/mad-movies";

    private static final String CONDITIONS = "https://exemple.invalid/conditions";
    private static final String TYPE_FLUX = "application/rss+xml; charset=utf-8";

    private FluxMedias() {
    }

    /** Fiche d'un média dont le flux est servi par le serveur simulé, à l'adresse {@code chemin}. */
    public static FicheMedia media(String identifiant, String chemin, RegleMedia regle) {
        return new FicheMedia(FicheMedia.FORMAT_COURANT, identifiant, NOM, FamilleMedia.CINEMA, StubServer.base() + chemin,
                CONDITIONS, regle);
    }

    public static FicheMedia media() {
        return media(IDENTIFIANT, CHEMIN, null);
    }

    public static String item(String titre, String guid, String description) {
        return "<item><title>" + titre + "</title><link>https://media.exemple.invalid/" + guid + "</link><guid>" + guid
                + "</guid><description><![CDATA[" + description + "]]></description></item>";
    }

    public static String flux(String... items) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><rss version=\"2.0\"><channel><title>" + NOM
                + "</title><link>https://media.exemple.invalid/</link><description>Flux de test</description>"
                + String.join("", items) + "</channel></rss>";
    }

    /** Fait servir ce flux à ce chemin par le serveur simulé. */
    public static void servir(String chemin, String contenu) {
        StubServer.programmer(chemin, new Stub(200, contenu, Map.of("Content-Type", TYPE_FLUX)));
    }
}
