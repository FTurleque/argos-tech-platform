package io.argos.signal.opportunite;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithName;

/**
 * Noms des champs d'une réponse de l'API data.culture.gouv.fr, réglés par l'exploitation et lus par
 * {@link CollecteOpportunites}.
 */
@ConfigMapping(prefix = "argos.profil-artiste.data-culture.champ")
public interface ChampsDataCulture {

    String identifiant();

    String titre();

    String organisme();

    String criteres();

    String lien();

    String discipline();

    String territoire();

    @WithName("date-limite")
    String dateLimite();
}
