package io.argos.ingestion;

import java.time.Duration;

import org.eclipse.microprofile.config.Config;

/**
 * Accès réglé d'une source externe, lu sous le préfixe de ses propriétés : adresse de l'API contrôlée par
 * {@link AdresseSource} (ENT-19) et sans « / » final ({@code url}), clé ou contact sans espaces de bord, vide quand il n'est
 * pas réglé, délai d'un appel ({@code delai}) et taille maximale d'une réponse ({@code taille-max-octets}).
 */
public record AccesSource(String base, String identification, Duration delai, long tailleMaxOctets) {

    /**
     * @param prefixe        préfixe des propriétés de la source
     * @param identification nom, sous ce préfixe, de la propriété qui identifie l'appelant auprès de la source
     * @throws IllegalArgumentException si l'adresse est refusée
     * @throws java.util.NoSuchElementException si l'adresse, le délai ou la taille manque
     */
    public static AccesSource lire(Config configuration, String prefixe, String identification) {
        String url = prefixe + ".url";
        return new AccesSource(
                AdresseSource.exigerAdresseSure(url, configuration.getValue(url, String.class)).replaceAll("/+$", ""),
                configuration.getOptionalValue(prefixe + "." + identification, String.class).map(String::strip).orElse(""),
                configuration.getValue(prefixe + ".delai", Duration.class),
                configuration.getValue(prefixe + ".taille-max-octets", Long.class));
    }

    /** Sans {@code identification} : la clé et le contact ne sont écrits dans aucun journal. */
    @Override
    public String toString() {
        return "AccesSource[base=" + base + ", delai=" + delai + ", tailleMaxOctets=" + tailleMaxOctets + "]";
    }
}
