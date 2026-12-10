package io.argos.ingestion.francetravail;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.databind.JsonNode;

import io.argos.ingestion.francetravail.DonneesMarcheTravail.Publication;
import io.argos.ingestion.francetravail.DonneesMarcheTravail.Reponse;
import io.argos.ingestion.francetravail.DonneesMarcheTravail.UniteSalaire;

/**
 * Lecture d'une réponse de l'API Marché du travail : le contenu est une donnée non fiable. Le format attendu est, tant que la
 * documentation de l'API n'est pas relevée (question G-Q68), un objet {@code {"periodes": [...]}} dont chaque ligne porte
 * {@code debut} et {@code fin} (dates ISO), {@code valeur} (nombre, ou texte pour un indicateur textuel), {@code unite} (salaire
 * seulement) et {@code publieLe} (date, facultative). Une ligne illisible est écartée et comptée, jamais devinée ; une réponse
 * sans la liste est refusée en entier.
 */
final class LecteurMarcheTravail {

    /** Nombre maximal de lignes lues d'une réponse ; les suivantes sont écartées. */
    static final int PERIODES_MAX = 200;

    /** Longueur maximale d'une valeur textuelle, celle de la colonne {@code valeur_texte}. */
    static final int TEXTE_MAX = 100;

    private static final BigDecimal NOMBRE_MAX = new BigDecimal("1e12");

    private LecteurMarcheTravail() {
    }

    /** Publications de l'indicateur lues de la racine de la réponse ; vide si la liste des périodes manque. */
    static Optional<Reponse> publications(IndicateurMarche indicateur, JsonNode racine) {
        JsonNode periodes = racine.get("periodes");
        if (periodes == null || !periodes.isArray()) {
            return Optional.empty();
        }
        List<Publication> lues = new ArrayList<>();
        int ecartees = 0;
        int rang = 0;
        for (JsonNode ligne : periodes) {
            Optional<Publication> publication = rang++ < PERIODES_MAX ? publication(indicateur, ligne) : Optional.empty();
            if (publication.isPresent()) {
                lues.add(publication.get());
            } else {
                ecartees++;
            }
        }
        return Optional.of(new Reponse(lues, ecartees));
    }

    private static Optional<Publication> publication(IndicateurMarche indicateur, JsonNode ligne) {
        if (!ligne.isObject()) {
            return Optional.empty();
        }
        try {
            LocalDate debut = date(ligne.get("debut"));
            LocalDate fin = date(ligne.get("fin"));
            boolean publieLeDonnee = ligne.hasNonNull("publieLe");
            LocalDate publieLe = publieLeDonnee ? date(ligne.get("publieLe")) : null;
            boolean periodeLisible = debut != null && fin != null && !fin.isBefore(debut);
            boolean publicationLisible = !publieLeDonnee || publieLe != null;
            if (!periodeLisible || !publicationLisible) {
                return Optional.empty();
            }
            return valeur(indicateur, ligne, debut, fin, publieLe);
        } catch (DateTimeParseException illisible) {
            return Optional.empty();
        }
    }

    private static Optional<Publication> valeur(IndicateurMarche indicateur, JsonNode ligne, LocalDate debut, LocalDate fin,
            LocalDate publieLe) {
        JsonNode valeur = ligne.get("valeur");
        if (indicateur.textuel()) {
            String texte = texte(valeur);
            return texte == null ? Optional.empty()
                    : Optional.of(new Publication(indicateur, debut, fin, null, texte, null, publieLe));
        }
        BigDecimal nombre = nombre(valeur);
        UniteSalaire unite = indicateur.avecUnite() ? unite(ligne.get("unite")) : null;
        if (nombre == null || indicateur.avecUnite() && unite == null) {
            return Optional.empty();
        }
        return Optional.of(new Publication(indicateur, debut, fin, nombre, null, unite, publieLe));
    }

    private static LocalDate date(JsonNode noeud) {
        return noeud != null && noeud.isTextual() ? LocalDate.parse(noeud.textValue()) : null;
    }

    private static String texte(JsonNode noeud) {
        if (noeud == null || !noeud.isTextual()) {
            return null;
        }
        String texte = noeud.textValue().strip();
        boolean valide = !texte.isEmpty() && texte.length() <= TEXTE_MAX && texte.chars().noneMatch(Character::isISOControl);
        return valide ? texte : null;
    }

    private static BigDecimal nombre(JsonNode noeud) {
        if (noeud == null || !noeud.isNumber()) {
            return null;
        }
        BigDecimal nombre = noeud.decimalValue();
        return nombre.signum() < 0 || nombre.compareTo(NOMBRE_MAX) > 0 ? null : nombre;
    }

    private static UniteSalaire unite(JsonNode noeud) {
        if (noeud == null || !noeud.isTextual()) {
            return null;
        }
        try {
            return UniteSalaire.valueOf(noeud.textValue());
        } catch (IllegalArgumentException inconnue) {
            return null;
        }
    }
}
