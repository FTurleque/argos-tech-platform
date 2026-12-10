package io.argos.commun.http;

/** Statuts HTTP lus par les clients des sources externes. */
public final class StatutsHttp {

    public static final int SUCCES = 200;
    public static final int REQUETE_INVALIDE = 400;
    public static final int NON_AUTORISE = 401;
    public static final int INTERDIT = 403;
    public static final int INTROUVABLE = 404;
    public static final int LIMITE = 429;
    public static final int ERREUR_SERVEUR = 500;
    public static final int INDISPONIBLE = 503;

    private StatutsHttp() {
    }
}
