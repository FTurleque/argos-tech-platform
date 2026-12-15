package io.argos.entites;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.catalog.TexteComparable;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.ingestion.tmdb.DonneesTmdb;

/**
 * Ce que la collecte planifiée a observé chez TMDB, écrit sous le rôle technique (aucune donnée de compte) : l'œuvre avec ses
 * sorties par pays et type et l'historique des reports (ENT-05), ses offres de visionnage repérées (ENT-06) et ses
 * bandes-annonces en liens (tâche 3.5), et les liens d'une entité vers ses œuvres (ENT-07). Chaque écriture est idempotente et
 * tient en une transaction ; aucune n'est ouverte autour d'un appel réseau.
 */
@ApplicationScoped
class StockOeuvres {

    /** Sortie déjà enregistrée. */
    private record Enregistree(UUID id, LocalDate date, String statut) {
    }

    /** Lien d'une entité vers une œuvre, avec le titre qui sert à créer la copie locale de l'œuvre. */
    record LienOeuvre(IdentifiantEntite oeuvre, String titre, String fonction) {
    }

    @Inject
    Jdbc jdbc;

    /**
     * Écrit les sorties, offres et bandes-annonces de l'œuvre, et la crée si elle n'a pas de copie locale. Un bloc absent de
     * la réponse (liste nulle) laisse ce qui est déjà enregistré : seule une liste présente, même vide, retire ce qui ne
     * figure plus dans la réponse.
     */
    @Transactional
    void enregistrer(IdentifiantEntite entite, DonneesTmdb.Oeuvre oeuvre, Instant instant) {
        assurer(entite, oeuvre.titre(), instant);
        if (oeuvre.sorties() != null) {
            enregistrerSorties(entite, oeuvre.sorties(), instant);
        }
        if (oeuvre.offres() != null) {
            enregistrerOffres(entite, oeuvre.offres(), instant);
        }
        if (oeuvre.videos() != null) {
            enregistrerVideos(entite, oeuvre.videos(), instant);
        }
    }

    /**
     * Écrit les liens du parent vers ses œuvres, et retire ceux qui ne figurent plus dans la réponse de la source. Le parent
     * est daté comme ses œuvres : une collection, une société ou une personne que seul un univers désigne reste conservée
     * tant que cet univers est suivi (ENT-10).
     */
    @Transactional
    void enregistrerLiens(IdentifiantEntite parent, List<LienOeuvre> liens, Instant instant) {
        jdbc.modifier("UPDATE entite SET suivie_le = ? WHERE identifiant = ?",
                Jdbc.parametres(Conversions.utc(instant), parent.texte()));
        for (LienOeuvre lien : liens) {
            assurer(lien.oeuvre(), lien.titre(), instant);
            jdbc.modifier("""
                    INSERT INTO entite_lien (parent, enfant, fonction, observe_le) VALUES (?, ?, ?, ?)
                    ON CONFLICT (parent, enfant, fonction) DO UPDATE SET observe_le = EXCLUDED.observe_le
                    """, Jdbc.parametres(parent.texte(), lien.oeuvre().texte(), lien.fonction(), Conversions.utc(instant)));
        }
        jdbc.modifier("DELETE FROM entite_lien WHERE parent = ? AND (enfant || '|' || fonction) <> ALL (?)",
                Jdbc.parametres(parent.texte(), new Jdbc.Tableau("text",
                        liens.stream().map(lien -> lien.oeuvre().texte() + "|" + lien.fonction()).toList())));
    }

    /**
     * Crée la copie locale de l'œuvre, sans alias, ou la renomme et la date : une œuvre que la collecte atteint par une
     * entité suivie reste conservée tant que cette entité l'est (ENT-10). Le nom normalisé suit le nom (ENT-21) ; une copie
     * pas encore reprise le reste, ses deux formes nulles ensemble, jusqu'à la tâche {@code entites-reprise-noms}.
     */
    private void assurer(IdentifiantEntite entite, String nom, Instant instant) {
        jdbc.modifier("""
                INSERT INTO entite (identifiant, source, type, nom, nom_normalise, alias_normalises, mis_a_jour_le, suivie_le)
                VALUES (?, ?, ?, ?, ?, '{}', ?, ?)
                ON CONFLICT (identifiant) DO UPDATE SET nom = EXCLUDED.nom,
                    nom_normalise = CASE WHEN entite.alias_normalises IS NULL THEN NULL ELSE EXCLUDED.nom_normalise END,
                    mis_a_jour_le = EXCLUDED.mis_a_jour_le, suivie_le = EXCLUDED.suivie_le
                """, Jdbc.parametres(entite.texte(), entite.source().code(), entite.source().type().name(), nom,
                TexteComparable.normaliser(nom), Conversions.utc(instant), Conversions.utc(instant)));
    }

    private void enregistrerSorties(IdentifiantEntite entite, List<DonneesTmdb.Sortie> sorties, Instant instant) {
        LocalDate aujourdhui = instant.atZone(java.time.ZoneOffset.UTC).toLocalDate();
        Map<String, Enregistree> existantes = new HashMap<>();
        jdbc.lister("SELECT id, pays, type_sortie, date_sortie, statut FROM entite_evenement WHERE entite = ?",
                Jdbc.parametres(entite.texte()), ligne -> existantes.put(ligne.getString(2) + ":" + ligne.getString(3),
                        new Enregistree(ligne.getObject(1, UUID.class), ligne.getObject(4, LocalDate.class),
                                ligne.getString(5))));
        List<String> vues = new ArrayList<>();
        for (DonneesTmdb.Sortie sortie : sorties) {
            TypeSortie.depuis(sortie.type()).ifPresent(type -> {
                String cle = sortie.pays() + ":" + type.name();
                if (!vues.contains(cle)) {
                    vues.add(cle);
                    ecrireSortie(entite, sortie, type, existantes.get(cle), aujourdhui, instant);
                }
            });
        }
        existantes.forEach((cle, existante) -> {
            if (!vues.contains(cle) && !"RETIRE".equals(existante.statut())) {
                jdbc.modifier("UPDATE entite_evenement SET statut = 'RETIRE', observe_le = ? WHERE id = ?",
                        Jdbc.parametres(Conversions.utc(instant), existante.id()));
            }
        });
    }

    private void ecrireSortie(IdentifiantEntite entite, DonneesTmdb.Sortie sortie, TypeSortie type, Enregistree existante,
            LocalDate aujourdhui, Instant instant) {
        boolean passee = sortie.date().isBefore(aujourdhui);
        if (existante == null) {
            jdbc.modifier("""
                    INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, Jdbc.parametres(UUID.randomUUID(), entite.texte(), sortie.pays(), type.name(), sortie.date(),
                    passee ? "PASSE" : "ANNONCE", Conversions.utc(instant)));
            return;
        }
        boolean reportee = !sortie.date().equals(existante.date());
        if (reportee) {
            jdbc.modifier("""
                    INSERT INTO entite_evenement_historique (id, evenement_id, date_avant, date_apres, observe_le)
                    VALUES (?, ?, ?, ?, ?)
                    """, Jdbc.parametres(UUID.randomUUID(), existante.id(), existante.date(), sortie.date(),
                    Conversions.utc(instant)));
        }
        boolean gardeReportee = "REPORTE".equals(existante.statut());
        String statut = passee ? "PASSE" : reportee || gardeReportee ? "REPORTE" : "ANNONCE";
        jdbc.modifier("UPDATE entite_evenement SET date_sortie = ?, statut = ?, observe_le = ? WHERE id = ?",
                Jdbc.parametres(sortie.date(), statut, Conversions.utc(instant), existante.id()));
    }

    private void enregistrerOffres(IdentifiantEntite entite, List<DonneesTmdb.Offre> offres, Instant instant) {
        for (DonneesTmdb.Offre offre : offres) {
            jdbc.modifier("""
                    INSERT INTO entite_disponibilite (id, entite, pays, fournisseur, offre, plateforme, lien, repere_le, vu_le)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (entite, pays, fournisseur, offre)
                    DO UPDATE SET plateforme = EXCLUDED.plateforme, lien = EXCLUDED.lien, vu_le = EXCLUDED.vu_le
                    """, Jdbc.parametres(UUID.randomUUID(), entite.texte(), offre.pays(), offre.fournisseur(), offre.offre(),
                    offre.plateforme(), offre.lien(), Conversions.utc(instant), Conversions.utc(instant)));
        }
        jdbc.modifier("""
                DELETE FROM entite_disponibilite WHERE entite = ? AND (pays || ':' || fournisseur || ':' || offre) <> ALL (?)
                """, Jdbc.parametres(entite.texte(), new Jdbc.Tableau("text", offres.stream()
                .map(offre -> offre.pays() + ":" + offre.fournisseur() + ":" + offre.offre()).toList())));
    }

    private void enregistrerVideos(IdentifiantEntite entite, List<DonneesTmdb.Video> videos, Instant instant) {
        for (DonneesTmdb.Video video : videos) {
            jdbc.modifier("""
                    INSERT INTO entite_video (id, entite, site, cle, nom, lien, publie_le, observe_le)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (entite, site, cle)
                    DO UPDATE SET nom = EXCLUDED.nom, lien = EXCLUDED.lien, publie_le = EXCLUDED.publie_le,
                        observe_le = EXCLUDED.observe_le
                    """, Jdbc.parametres(UUID.randomUUID(), entite.texte(), video.site(), video.cle(), video.nom(),
                    video.lien(), Conversions.utc(video.publieLe()), Conversions.utc(instant)));
        }
        jdbc.modifier("DELETE FROM entite_video WHERE entite = ? AND (site || ':' || cle) <> ALL (?)",
                Jdbc.parametres(entite.texte(), new Jdbc.Tableau("text",
                        videos.stream().map(video -> video.site() + ":" + video.cle()).toList())));
    }
}
