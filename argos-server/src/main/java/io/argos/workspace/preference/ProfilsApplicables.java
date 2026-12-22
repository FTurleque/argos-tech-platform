package io.argos.workspace.preference;

import java.util.List;

/**
 * Règle qui donne les profils à appliquer à un compte d'après ses préférences enregistrées : profils encore publiés au
 * catalogue, sinon profils par défaut de la plateforme (PRF-01, INV-1).
 *
 * <p>Ce paquetage ne connaît pas le catalogue : la règle est réalisée par {@code api}, et les modules qui ne lisent pas le
 * catalogue ({@code alerting}) l'appliquent par ce contrat.
 */
public interface ProfilsApplicables {

    /** Profils actifs à appliquer, jamais vides. */
    List<String> profilsApplicables(PreferencesUtilisateur enregistrees);
}
