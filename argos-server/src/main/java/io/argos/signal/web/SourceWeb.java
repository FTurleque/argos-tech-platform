package io.argos.signal.web;

import java.time.Instant;
import java.util.UUID;

/**
 * Source de veille web : flux RSS/Atom ou page surveillée, d'un espace ou personnelle (WEB-01,
 * WEB-02), ou source éditoriale du catalogue de sujets, tenue par le serveur et absente des listes des utilisateurs
 * (SUJ-12, ADR-0050). L'état {@code EN_ERREUR} porte le motif du dernier échec (WEB-03-S2). {@code theme} est le thème de
 * la source (WEB-08), nul si elle n'en a pas ; {@code themeAutomatique} est vrai si ce thème a été attribué par la règle
 * automatique (WEB-11), faux s'il a été choisi à la main ou si la source n'a pas de thème.
 */
public record SourceWeb(UUID id, String portee, UUID espaceId, UUID proprietaireId, String type, String adresse,
        String libelle, String etat, int echecsConsecutifs, String derniereErreur, Instant derniereCollecteLe,
        Instant dernierSuccesLe, Instant prochaineCollecteLe, Instant creeLe, String theme, boolean themeAutomatique) {

    public static final String ESPACE = "ESPACE";
    public static final String PERSONNELLE = "PERSONNELLE";
    public static final String CATALOGUE = "CATALOGUE";
    public static final String FLUX = "FLUX";
    public static final String PAGE = "PAGE";

    public boolean personnelle() {
        return PERSONNELLE.equals(portee);
    }
}
