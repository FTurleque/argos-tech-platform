package io.argos.api.preference;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.catalog.miseenpage.CatalogueMisesEnPage;
import io.argos.catalog.profil.CatalogueProfils;
import io.argos.catalog.profil.ManifesteProfil;
import io.argos.workspace.preference.ContenuVeille;
import io.argos.workspace.preference.PreferencesUtilisateur;
import io.argos.workspace.preference.PresentationVeille;
import io.argos.workspace.preference.ProfilsApplicables;
import io.argos.workspace.preference.ThemeAffichage;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Confronte les préférences enregistrées au catalogue (INV-2, AFF-04, DF-AFF-1).
 *
 * <p>Une mise en page absente ou retirée laisse place à {@code classique} ; un profil retiré
 * est ignoré. Si aucun profil enregistré n'est publié, ou si l'utilisateur n'a jamais choisi,
 * les profils par défaut de la plateforme ({@code argos.preferences.profils-par-defaut})
 * s'appliquent, ce qui garantit INV-1. Un profil affiché qui n'est pas actif laisse place au premier
 * profil actif du catalogue (PRF-22-S3).
 */
@ApplicationScoped
public class ResolutionPreferences implements ProfilsApplicables {

    static final String MESSAGE_MISE_EN_PAGE_RETIREE =
            "Votre mise en page « %s » n'est plus disponible : la mise en page « %s » s'applique.";

    private final CatalogueMisesEnPage misesEnPage;
    private final CatalogueProfils profils;
    private final List<String> profilsParDefaut;

    @Inject
    public ResolutionPreferences(CatalogueMisesEnPage misesEnPage, CatalogueProfils profils,
            @ConfigProperty(name = "argos.preferences.profils-par-defaut") List<String> profilsParDefaut) {
        this.misesEnPage = misesEnPage;
        this.profils = profils;
        this.profilsParDefaut = profilsParDefaut.stream().filter(profils::estPublie).toList();
        if (this.profilsParDefaut.isEmpty()) {
            throw new IllegalStateException(
                    "argos.preferences.profils-par-defaut doit désigner au moins un profil publié : " + profilsParDefaut);
        }
    }

    @Override
    public List<String> profilsApplicables(PreferencesUtilisateur enregistrees) {
        return resoudre(enregistrees).profilsActifs();
    }

    public PreferencesEffectives resoudre(PreferencesUtilisateur enregistrees) {
        MiseEnPageResolue miseEnPage = miseEnPage(enregistrees.miseEnPage().orElse(null));
        Optional<PresentationVeille> presentation = enregistrees.presentation().flatMap(PresentationVeille::reconnue);
        Optional<ContenuVeille> contenu = enregistrees.contenu().flatMap(ContenuVeille::reconnu);
        Optional<ThemeAffichage> theme = enregistrees.theme().flatMap(ThemeAffichage::reconnu);
        List<String> publies = new ArrayList<>();
        List<String> ignores = new ArrayList<>();
        for (String profil : enregistrees.profilsActifs()) {
            (profils.estPublie(profil) ? publies : ignores).add(profil);
        }
        boolean parDefaut = publies.isEmpty();
        List<String> actifs = parDefaut ? profilsParDefaut : List.copyOf(publies);
        return new PreferencesEffectives(miseEnPage.appliquee(), miseEnPage.choisie(), miseEnPage.indisponible(),
                miseEnPage.message(), actifs, parDefaut, List.copyOf(ignores),
                presentation.orElse(PresentationVeille.PAR_DEFAUT).name(), presentation.map(Enum::name).orElse(null),
                contenu.orElse(ContenuVeille.PAR_DEFAUT).name(), contenu.map(Enum::name).orElse(null),
                theme.orElse(ThemeAffichage.PAR_DEFAUT).name(), theme.map(Enum::name).orElse(null),
                profilAffiche(enregistrees.profilAffiche(), actifs));
    }

    /** Profil choisi s'il est actif, sinon le premier profil actif dans l'ordre du catalogue (PRF-22, INV-2). */
    private String profilAffiche(Optional<String> choisi, List<String> actifs) {
        return choisi.filter(actifs::contains).orElseGet(() -> profils.publies().stream().map(ManifesteProfil::identifiant)
                .filter(actifs::contains).findFirst().orElseThrow());
    }

    /** Mise en page appliquée : celle choisie si elle est publiée, sinon celle par défaut avec un message. */
    private record MiseEnPageResolue(String appliquee, String choisie, boolean indisponible, String message) {
    }

    private MiseEnPageResolue miseEnPage(String choisie) {
        if (choisie == null) {
            return new MiseEnPageResolue(CatalogueMisesEnPage.PAR_DEFAUT, null, false, null);
        }
        if (misesEnPage.estPubliee(choisie)) {
            return new MiseEnPageResolue(choisie, choisie, false, null);
        }
        return new MiseEnPageResolue(CatalogueMisesEnPage.PAR_DEFAUT, choisie, true,
                MESSAGE_MISE_EN_PAGE_RETIREE.formatted(choisie, CatalogueMisesEnPage.PAR_DEFAUT));
    }
}
