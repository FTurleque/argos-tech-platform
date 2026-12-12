package io.argos.signal.web;

import java.text.Collator;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;

/**
 * Thème attribué à une source par la règle automatique (WEB-11) et son origine ; le thème est nul quand ni un sujet ni le
 * flux n'en donne un.
 */
record Rangement(String theme, Origine origine) {

    /** D'où vient le thème attribué. */
    enum Origine {
        SUJET, CATEGORIE, AUCUNE
    }

    /**
     * Règle d'attribution : le libellé du premier sujet, dans l'ordre alphabétique français, dont la source est une source
     * éditoriale ; sinon la catégorie déclarée par le flux ; sinon aucun thème. Un nom que WEB-08 refuse, une fois nettoyé,
     * est ignoré.
     *
     * @param sujets    libellés des sujets de la source, vide si elle n'est source éditoriale d'aucun
     * @param categorie catégorie déclarée par le flux, contenu externe non fiable, ou nul
     */
    static Rangement attribuer(Collection<String> sujets, String categorie) {
        Optional<String> sujet = sujets.stream().sorted(Collator.getInstance(Locale.FRENCH)).map(NomsDeTheme::admis)
                .flatMap(Optional::stream).findFirst();
        if (sujet.isPresent()) {
            return new Rangement(sujet.get(), Origine.SUJET);
        }
        return NomsDeTheme.admis(categorie).map(theme -> new Rangement(theme, Origine.CATEGORIE))
                .orElseGet(() -> new Rangement(null, Origine.AUCUNE));
    }
}
