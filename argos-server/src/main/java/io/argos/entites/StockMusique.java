package io.argos.entites;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.catalog.TexteComparable;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz;

/**
 * Ce que la collecte planifiée a observé chez MusicBrainz, écrit sous le rôle technique (aucune donnée de compte) : le nom,
 * les autres noms et l'identifiant courant de l'artiste ou du label, et ses parutions, éditions et participations (INV-5,
 * INV-6). Chaque écriture est idempotente et tient en une transaction ; aucune n'est ouverte autour d'un appel réseau.
 *
 * <p>Ce qu'enregistre la première collecte d'une entité n'est pas restitué : un nouvel abonné ne reçoit pas tout le passé.
 * Une édition n'est restituée que si son groupe de parutions était déjà connu avant le passage : les éditions d'un groupe
 * vu pour la première fois en même temps que lui n'en sont pas les rééditions. Une parution déjà enregistrée garde son
 * statut de restitution : une date corrigée la met à jour sans nouvelle alerte.
 */
@ApplicationScoped
class StockMusique {

    /**
     * Parution observée.
     *
     * @param nature    {@code PARUTION}, {@code EDITION} ou {@code PARTICIPATION}
     * @param reference MBID du groupe de parutions, ou de l'édition pour une édition
     * @param groupe    MBID du groupe de parutions de l'édition ; vide s'il est inconnu ; celui de la parution sinon
     * @param role      rôle d'une participation ; vide sinon
     * @param pays      code pays ou zone de MusicBrainz ({@code XW} pour un groupe de parutions)
     * @param genre     {@code ALBUM}, {@code EP}, {@code SINGLE} ; {@code EDITION} pour une édition
     * @param date      date complétée au premier jour ; {@code null} si MusicBrainz n'en donne pas
     * @param precision {@code JOUR}, {@code MOIS} ou {@code ANNEE} ; sans objet si la date est absente
     */
    record Ligne(ElementEntite.Parution.Nature nature, String reference, String groupe, String role, String pays,
            String genre, String titre, String format, String label, LocalDate date, String precision) {
    }

    /** Clé d'unicité d'une parution enregistrée (INV-5, INV-6). */
    private record Cle(String nature, String reference, String role, String pays, String genre) {
    }

    /** Parution déjà enregistrée : sa ligne, sa date et la précision de sa date. */
    private record Enregistree(UUID id, LocalDate date, String precision) {
    }

    @Inject
    Jdbc jdbc;

    /**
     * Écrit l'identité et les parutions de l'entité et date sa collecte. Une parution absente de la réponse reste
     * enregistrée : le catalogue d'une entité ne se retire pas.
     */
    @Transactional
    void enregistrer(IdentifiantEntite entite, DonneesMusicBrainz.Identite identite, List<Ligne> lignes, Instant instant) {
        boolean premiere = jdbc.unique("SELECT parutions_collectees_le IS NULL FROM entite WHERE identifiant = ?",
                Jdbc.parametres(entite.texte()), ligne -> ligne.getBoolean(1)).orElse(true);
        jdbc.modifier("""
                UPDATE entite SET nom = ?, alias = ?, nom_normalise = ?, alias_normalises = ?,
                    identifiants_externes = identifiants_externes || jsonb_build_object('musicbrainz', ?::text),
                    mis_a_jour_le = ?, parutions_collectees_le = ?
                WHERE identifiant = ?
                """, Jdbc.parametres(identite.nom(), new Jdbc.Tableau("text", identite.alias()),
                TexteComparable.normaliser(identite.nom()), new Jdbc.Tableau("text", NomsNormalises.alias(identite.alias())),
                identite.mbid(), Conversions.utc(instant), Conversions.utc(instant), entite.texte()));
        Map<Cle, Enregistree> existantes = new HashMap<>();
        Set<String> groupesConnus = new HashSet<>();
        jdbc.lister("""
                SELECT type_evenement, reference, role, pays, type_sortie, id, date_sortie, precision_date
                FROM entite_evenement WHERE entite = ? AND type_evenement <> 'SORTIE'
                """, Jdbc.parametres(entite.texte()), ligne -> Map.entry(new Cle(ligne.getString(1), ligne.getString(2),
                        ligne.getString(3), ligne.getString(4), ligne.getString(5)), new Enregistree(ligne.getObject(6, UUID.class),
                        ligne.getObject(7, LocalDate.class), ligne.getString(8))))
                .forEach(lue -> {
                    existantes.put(lue.getKey(), lue.getValue());
                    if (!ElementEntite.Parution.Nature.EDITION.name().equals(lue.getKey().nature())) {
                        groupesConnus.add(lue.getKey().reference());
                    }
                });
        LocalDate aujourdhui = instant.atZone(ZoneOffset.UTC).toLocalDate();
        for (Ligne ligne : lignes) {
            Enregistree existante = existantes.get(new Cle(ligne.nature().name(), ligne.reference(), ligne.role(),
                    ligne.pays(), ligne.genre()));
            if (existante == null) {
                boolean restituee = !premiere && (ligne.nature() != ElementEntite.Parution.Nature.EDITION
                        || groupesConnus.contains(ligne.groupe()));
                inserer(entite, ligne, restituee, aujourdhui, instant);
            } else {
                mettreAJour(existante, ligne, aujourdhui, instant);
            }
        }
    }

    private void inserer(IdentifiantEntite entite, Ligne ligne, boolean restituee, LocalDate aujourdhui, Instant instant) {
        LocalDate jour = ligne.date() == null ? aujourdhui : ligne.date();
        String precision = ligne.date() == null ? DatesMusique.JOUR : ligne.precision();
        jdbc.modifier("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le, type_evenement,
                                              reference, titre, format, label, role, precision_date, restitue)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, Jdbc.parametres(UUID.randomUUID(), entite.texte(), ligne.pays(), ligne.genre(), jour,
                statut(jour, aujourdhui), Conversions.utc(instant), ligne.nature().name(), ligne.reference(), ligne.titre(),
                ligne.format(), ligne.label(), ligne.role(), precision, restituee));
    }

    /** Met à jour la date, la précision, le titre, le format et le label ; une date absente garde celle déjà enregistrée. */
    private void mettreAJour(Enregistree existante, Ligne ligne, LocalDate aujourdhui, Instant instant) {
        LocalDate jour = ligne.date() == null ? existante.date() : ligne.date();
        String precision = ligne.date() == null ? existante.precision() : ligne.precision();
        jdbc.modifier("""
                UPDATE entite_evenement SET date_sortie = ?, precision_date = ?, statut = ?, observe_le = ?, titre = ?,
                    format = ?, label = ? WHERE id = ?
                """, Jdbc.parametres(jour, precision, statut(jour, aujourdhui), Conversions.utc(instant), ligne.titre(),
                ligne.format(), ligne.label(), existante.id()));
    }

    private static String statut(LocalDate jour, LocalDate aujourdhui) {
        return jour.isBefore(aujourdhui) ? "PASSE" : "ANNONCE";
    }
}
