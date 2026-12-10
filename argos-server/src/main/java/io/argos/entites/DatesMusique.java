package io.argos.entites;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dates de MusicBrainz, données externes à la précision variable : {@code AAAA}, {@code AAAA-MM} ou {@code AAAA-MM-JJ}. Une
 * date partielle est complétée au premier jour de sa période et garde sa précision (ENT-13) ; une date absente ou illisible
 * n'est pas une date.
 */
final class DatesMusique {

    /** Date complète déduite d'une date de MusicBrainz et précision de la date d'origine. */
    record Date(LocalDate jour, String precision) {
    }

    static final String JOUR = "JOUR";
    static final String MOIS = "MOIS";
    static final String ANNEE = "ANNEE";

    private static final Pattern FORME = Pattern.compile("^([1-9]\\d{3})(?:-(\\d{2})(?:-(\\d{2}))?)?$");

    private DatesMusique() {
    }

    /** Date complétée au premier jour avec sa précision ; vide si le texte est absent ou illisible. */
    static Optional<Date> lire(String texte) {
        if (texte == null) {
            return Optional.empty();
        }
        Matcher forme = FORME.matcher(texte.strip());
        return forme.matches() ? completee(forme) : Optional.empty();
    }

    /** Date d'une forme reconnue, complétée au premier jour de sa période ; vide si elle n'existe pas (2024-02-30). */
    private static Optional<Date> completee(Matcher forme) {
        try {
            int annee = Integer.parseInt(forme.group(1));
            if (forme.group(2) == null) {
                return Optional.of(new Date(LocalDate.of(annee, 1, 1), ANNEE));
            }
            int mois = Integer.parseInt(forme.group(2));
            if (forme.group(3) == null) {
                return Optional.of(new Date(LocalDate.of(annee, mois, 1), MOIS));
            }
            return Optional.of(new Date(LocalDate.of(annee, mois, Integer.parseInt(forme.group(3))), JOUR));
        } catch (DateTimeException dateInexistante) {
            return Optional.empty();
        }
    }

    /**
     * Vrai si la date tombe entre le premier jour du début et le dernier jour de la fin de la période, bornes comprises ; une
     * fin vide laisse la période ouverte. Une date, ou un début, absent ou illisible : faux, rien n'est déduit.
     */
    static boolean dansLaPeriode(String date, String debut, String fin) {
        Optional<Date> jour = lire(date);
        Optional<Date> premier = lire(debut);
        if (jour.isEmpty() || premier.isEmpty() || jour.get().jour().isBefore(premier.get().jour())) {
            return false;
        }
        Optional<Date> dernier = lire(fin);
        return dernier.isEmpty() || !jour.get().jour().isAfter(finDePeriode(dernier.get()));
    }

    private static LocalDate finDePeriode(Date date) {
        return switch (date.precision()) {
            case ANNEE -> date.jour().with(TemporalAdjusters.lastDayOfYear());
            case MOIS -> date.jour().with(TemporalAdjusters.lastDayOfMonth());
            default -> date.jour();
        };
    }
}
