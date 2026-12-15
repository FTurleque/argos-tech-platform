package io.argos.ingestion;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Set;

/**
 * Contrôle de l'adresse configurée d'une source externe (ENT-19, EMP-04) : schéma {@code http} ou {@code https} et hôte
 * présent ; {@code http} seulement vers la machine locale ({@code localhost}, {@code 127.0.0.1}, {@code [::1]}), pour qu'une
 * clé, un jeton ou un contact ne parte jamais en clair vers un hôte distant. Appelé par le constructeur d'un bean créé au
 * démarrage : une adresse refusée arrête le démarrage, avec un message qui nomme la propriété sans reprendre l'adresse.
 */
public final class AdresseSource {

    /** Hôtes pour lesquels http est admis (serveur simulé des tests, machine locale). */
    private static final Set<String> HOTES_LOCAUX = Set.of("localhost", "127.0.0.1", "[::1]");

    private AdresseSource() {
    }

    /**
     * @param propriete nom de la propriété de configuration, repris dans le message de refus
     * @param valeur    adresse configurée
     * @return l'adresse, inchangée
     * @throws IllegalArgumentException si l'adresse n'est pas en http ou https avec un hôte, ou en http vers un hôte distant
     */
    public static String exigerAdresseSure(String propriete, String valeur) {
        URI adresse = lire(propriete, valeur);
        String schema = adresse.getScheme();
        if (!"http".equals(schema) && !"https".equals(schema) || adresse.getHost() == null) {
            throw new IllegalArgumentException(propriete + " : adresse http ou https attendue");
        }
        if ("http".equals(schema) && !HOTES_LOCAUX.contains(adresse.getHost())) {
            throw new IllegalArgumentException(propriete + " : https attendu, http n'est admis que vers la machine locale");
        }
        return valeur;
    }

    /** Adresse analysée ; une adresse mal formée est refusée sans que le message la reprenne. */
    private static URI lire(String propriete, String valeur) {
        try {
            return new URI(valeur);
        } catch (URISyntaxException malFormee) {
            throw new IllegalArgumentException(propriete + " : adresse http ou https attendue");
        }
    }
}
