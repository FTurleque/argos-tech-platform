package io.argos.workspace.preference;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Règles propres aux préférences d'un utilisateur (DC-1).
 *
 * <p>Applique INV-1 (au moins un profil actif). La confrontation au catalogue (INV-2)
 * est faite par l'appelant avant l'appel.
 */
@ApplicationScoped
public class PreferencesService {

    private final PreferencesRepository repository;

    @Inject
    public PreferencesService(PreferencesRepository repository) {
        this.repository = repository;
    }

    public PreferencesUtilisateur lire(UUID compte) {
        return repository.lire(Objects.requireNonNull(compte));
    }

    /** Remplace la mise en page de l'utilisateur. */
    public PreferencesUtilisateur choisirMiseEnPage(UUID compte, String miseEnPage) {
        return remplacer(compte, miseEnPage, repository::enregistrerMiseEnPage);
    }

    /** Remplace la présentation de « Ma veille » de l'utilisateur (PRF-14-S3). */
    public PreferencesUtilisateur choisirPresentation(UUID compte, PresentationVeille presentation) {
        return remplacer(compte, presentation, repository::enregistrerPresentation);
    }

    /** Remplace le contenu des éléments de veille de l'utilisateur (IAG-06). */
    public PreferencesUtilisateur choisirContenu(UUID compte, ContenuVeille contenu) {
        return remplacer(compte, contenu, repository::enregistrerContenu);
    }

    /** Remplace le thème d'affichage de l'utilisateur (AFF-12). */
    public PreferencesUtilisateur choisirTheme(UUID compte, ThemeAffichage theme) {
        return remplacer(compte, theme, repository::enregistrerTheme);
    }

    /** Remplace le profil affiché dans « Ma veille » et « Actualités » (PRF-22) ; l'appelant vérifie qu'il est actif. */
    public PreferencesUtilisateur choisirProfilAffiche(UUID compte, String profil) {
        return remplacer(compte, profil, repository::enregistrerProfilAffiche);
    }

    /** Enregistre la valeur choisie par l'utilisateur, puis rend ses préférences à jour. */
    private <T> PreferencesUtilisateur remplacer(UUID compte, T valeur, BiConsumer<UUID, T> enregistrement) {
        enregistrement.accept(Objects.requireNonNull(compte), Objects.requireNonNull(valeur));
        return repository.lire(compte);
    }

    /**
     * Remplace l'ensemble des profils actifs.
     *
     * @throws AucunProfilActifException si l'ensemble est vide (PRF-01-S2)
     */
    public PreferencesUtilisateur remplacerProfils(UUID compte, Set<String> profilsActifs) {
        Objects.requireNonNull(compte);
        if (profilsActifs == null || profilsActifs.isEmpty()) {
            throw new AucunProfilActifException();
        }
        repository.enregistrerProfils(compte, profilsActifs);
        return repository.lire(compte);
    }

    /**
     * Ajoute un profil aux profils actifs de façon atomique : deux ajouts simultanés pour le même compte gardent chacun le
     * leur. Sans effet si le profil est déjà effectif. Comme {@link #remplacerProfils}, aucun profil n'est retiré.
     *
     * @param profilsEffectifs profils actifs que l'appelant applique aux préférences enregistrées, défauts compris
     *                         (INV-2 : la confrontation au catalogue est celle de l'appelant)
     */
    public void activerProfil(UUID compte, String profil, Function<PreferencesUtilisateur, List<String>> profilsEffectifs) {
        repository.activerProfil(Objects.requireNonNull(compte), Objects.requireNonNull(profil),
                Objects.requireNonNull(profilsEffectifs));
    }

    /**
     * Active des profils pour un compte qui n'en a encore enregistré aucun (profil par défaut à la
     * création du compte, PRF-01) ; sans effet si le compte a déjà choisi ses profils.
     */
    public void activerSiAucun(UUID compte, Set<String> profilsActifs) {
        Objects.requireNonNull(compte);
        if (profilsActifs == null || profilsActifs.isEmpty()) {
            throw new AucunProfilActifException();
        }
        repository.enregistrerProfilsSiAucun(compte, profilsActifs);
    }

    /**
     * Préférences enregistrées de plusieurs comptes en une requête (lecture technique pour les alertes, ALR-10) ; un compte
     * qui n'a rien enregistré a {@link PreferencesUtilisateur#aucune}.
     */
    public Map<UUID, PreferencesUtilisateur> lireTous(Collection<UUID> comptes) {
        return repository.lireTous(Objects.requireNonNull(comptes));
    }

    /** Parmi les comptes donnés, ceux qui ont activé le profil (lecture technique pour les alertes). */
    public Set<UUID> comptesAvecProfil(Collection<UUID> comptes, String profil) {
        return repository.comptesAvecProfil(Objects.requireNonNull(comptes), Objects.requireNonNull(profil));
    }
}
