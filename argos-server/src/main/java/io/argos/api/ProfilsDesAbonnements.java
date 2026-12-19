package io.argos.api;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.api.preference.ResolutionPreferences;
import io.argos.catalog.profil.CatalogueProfils;
import io.argos.catalog.profil.ManifesteProfil;
import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.catalog.sujet.FicheSujet;
import io.argos.commun.DonneeInvalide;
import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.subscription.SubscriptionRequest;

/**
 * Profil de veille d'un abonnement personnel (ABO-14, ARCH-0060) : celui que la demande nomme, sinon celui de l'objet suivi,
 * sinon {@value #PROFIL_PREFERE} s'il est actif, sinon le premier profil actif du catalogue. La migration V57 applique la
 * même règle aux abonnements créés avant elle. Le profil n'accorde aucun droit (PRF-05).
 */
@ApplicationScoped
class ProfilsDesAbonnements {

    /** Profil retenu, s'il est actif, quand ni la demande ni l'objet suivi n'en désignent un. */
    static final String PROFIL_PREFERE = "developpeur";

    @Inject
    CatalogueProfils profils;

    @Inject
    CatalogueSujets sujets;

    @Inject
    PreferencesService preferences;

    @Inject
    ResolutionPreferences resolution;

    /**
     * Profil d'un abonnement personnel à créer.
     *
     * @param demande profil nommé par la demande ; absent ou blanc pour un client antérieur
     * @param filtres filtres de la demande, pas encore validés
     * @throws DonneeInvalide si le profil nommé n'est pas publié au catalogue
     */
    String aLaCreation(String demande, List<SubscriptionRequest.Filter> filtres, UUID compteId) {
        if (demande != null && !demande.isBlank()) {
            return publie(demande);
        }
        List<SubscriptionRequest.Filter> recus = filtres == null ? List.of() : filtres;
        return recus.stream().filter(Objects::nonNull).map(this::profilDeLObjet).flatMap(Optional::stream).findFirst()
                .orElseGet(() -> parDefaut(compteId));
    }

    /**
     * Profil demandé, s'il est publié au catalogue : il peut être inactif, l'abonnement est alors masqué (ARCH-0060).
     *
     * @throws DonneeInvalide si le profil est absent ou inconnu (ABO-14-S3)
     */
    String publie(String demande) {
        return profils.trouver(demande == null ? null : demande.strip()).map(ManifesteProfil::identifiant)
                .orElseThrow(() -> new DonneeInvalide("DONNEE_INVALIDE",
                        "Le profil de l'abonnement doit être un profil publié au catalogue.", "profil"));
    }

    /** Profil du sujet, de l'entité ou du baromètre que désigne le filtre ; vide pour un critère d'un autre type. */
    private Optional<String> profilDeLObjet(SubscriptionRequest.Filter filtre) {
        String type = filtre.type() == null ? "" : filtre.type().strip();
        if (SubscriptionRequest.Filter.SUJET.equalsIgnoreCase(type) && filtre.value() != null) {
            return sujets.trouver(filtre.value().strip()).map(FicheSujet::profil);
        }
        if (SubscriptionRequest.Filter.ENTITE.equalsIgnoreCase(type)) {
            return Optional.of(SuiviDesEntites.PROFIL_CULTURE);
        }
        return SubscriptionRequest.Filter.BAROMETRE.equalsIgnoreCase(type) ? Optional.of(SuiviDesBarometres.PROFIL)
                : Optional.empty();
    }

    private String parDefaut(UUID compteId) {
        List<String> actifs = resolution.resoudre(preferences.lire(compteId)).profilsActifs();
        if (actifs.contains(PROFIL_PREFERE)) {
            return PROFIL_PREFERE;
        }
        return profils.publies().stream().map(ManifesteProfil::identifiant).filter(actifs::contains).findFirst().orElseThrow();
    }
}
