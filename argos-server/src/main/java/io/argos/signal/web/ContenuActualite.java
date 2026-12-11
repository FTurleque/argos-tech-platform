package io.argos.signal.web;

import java.time.Instant;

/**
 * Contenu d'une actualité à créer par {@link StockActualites} : type, titre, lien, texte et date de publication.
 *
 * @param type     {@code ARTICLE} pour un élément de flux, {@code CHANGEMENT_PAGE} pour une page modifiée
 * @param texte    texte de l'actualité, ou {@code null} quand la source n'en donne aucun
 * @param publieLe date de publication donnée par la source, ou date du constat du changement
 */
record ContenuActualite(String type, String titre, String lien, String texte, Instant publieLe) {
}
