package io.argos.api.preference;

import java.util.List;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * Préférences appliquées à l'utilisateur, après confrontation au catalogue (DF-AFF-1, INV-2).
 *
 * @param miseEnPage             mise en page à appliquer, toujours publiée
 * @param miseEnPageChoisie      mise en page enregistrée, absente si jamais choisie
 * @param miseEnPageIndisponible vrai si la mise en page choisie a été retirée du catalogue (AFF-04-S2)
 * @param message                information destinée à l'utilisateur, absente s'il n'y a rien à signaler
 * @param profilsActifs          profils à appliquer, tous publiés, jamais vide (INV-1)
 * @param profilsParDefaut       vrai si les profils appliqués sont ceux par défaut de la plateforme
 * @param profilsIndisponibles   profils enregistrés mais retirés du catalogue, ignorés
 * @param presentation           présentation de « Ma veille » à appliquer : {@code DATE} (défaut) ou {@code PRIORITE}
 * @param presentationChoisie    présentation enregistrée, absente si jamais choisie
 * @param contenu                contenu des éléments de veille à appliquer : {@code FAITS} (défaut) ou {@code FAITS_ET_RESUME}
 * @param contenuChoisi          contenu enregistré, absent si jamais choisi
 * @param theme                  thème d'affichage à appliquer : {@code SYSTEME} (défaut), {@code CLAIR} ou {@code SOMBRE}
 * @param themeChoisi            thème enregistré, absent si jamais choisi
 * @param profilAffiche          profil à afficher (PRF-22), toujours l'un des profils actifs : celui choisi s'il l'est, sinon
 *                               le premier profil actif dans l'ordre du catalogue
 */
@Schema(name = "PreferencesEffectives")
public record PreferencesEffectives(
        String miseEnPage,
        String miseEnPageChoisie,
        boolean miseEnPageIndisponible,
        String message,
        List<String> profilsActifs,
        boolean profilsParDefaut,
        List<String> profilsIndisponibles,
        String presentation,
        String presentationChoisie,
        String contenu,
        String contenuChoisi,
        String theme,
        String themeChoisi,
        String profilAffiche) {
}
