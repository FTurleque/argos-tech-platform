package io.argos.signal.web;

import java.text.Collator;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;

/** Règle d'attribution automatique du thème d'une source (WEB-11), sans base ni réseau. */
final class Rangement {

    private Rangement() {
    }

    /**
     * Thème attribué : le libellé du premier sujet, dans l'ordre alphabétique français, dont la source est une source
     * éditoriale ; sinon la catégorie déclarée par le flux ; sinon vide. Un nom que {@link NomsDeTheme#admis} écarte est
     * ignoré.
     *
     * @param sujets    libellés des sujets de la source, vide si elle n'est source éditoriale d'aucun
     * @param categorie catégorie déclarée par le flux, contenu externe non fiable, ou nul
     */
    static Optional<String> attribuer(Collection<String> sujets, String categorie) {
        return sujets.stream().sorted(Collator.getInstance(Locale.FRENCH)).map(NomsDeTheme::admis)
                .flatMap(Optional::stream).findFirst().or(() -> NomsDeTheme.admis(categorie));
    }
}
