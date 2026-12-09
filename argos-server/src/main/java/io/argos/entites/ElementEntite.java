package io.argos.entites;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Élément rattaché à une entité : un événement daté ou un article (ENT-05, ENT-09). Un article n'est ici qu'une
 * référence à l'article collecté, avec les indices de son rattachement ; sa lecture revient au module qui le détient.
 *
 * @param type     nature de l'élément
 * @param id       identifiant de l'événement, ou de l'article collecté
 * @param entite   entité à laquelle l'élément est rattaché
 * @param nom      nom de cette entité
 * @param pays     code pays d'un événement ; {@code null} pour un article
 * @param date     date d'un événement ; {@code null} pour un article
 * @param statut   statut d'un événement ({@code ANNONCE}, {@code REPORTE}, {@code PASSE}) ; {@code null} pour un article
 * @param indices  indices du rattachement d'un article, dans l'ordre enregistré ; vide pour un événement
 * @param instant  dernière observation d'un événement, ou rattachement d'un article
 */
public record ElementEntite(Type type, UUID id, IdentifiantEntite entite, String nom, String pays, LocalDate date,
        String statut, List<String> indices, Instant instant) {

    /** Nature d'un élément. */
    public enum Type { EVENEMENT, ARTICLE }
}
