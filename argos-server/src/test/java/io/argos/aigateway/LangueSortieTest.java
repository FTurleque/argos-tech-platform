package io.argos.aigateway;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Contrôle de langue des sorties de modèle (IAG-08-S1) : un texte rédigé pour l'essentiel en anglais est refusé, un texte
 * français, même chargé de termes techniques ou d'un titre anglais cité, est admis. Les limites connues de l'heuristique
 * (phrase anglaise trop courte, citation entière) sont fixées ici pour qu'aucun changement ne les déplace sans le dire.
 */
class LangueSortieTest {

    /** IAG-08-S1 : réponses anglaises du type observé à la recette du 2026-12-11, refusées. */
    @Test
    void iag08S1TexteAnglaisRefuse() {
        for (String anglais : List.of(
                "The glob CLI allows attackers to bypass the ignore option when patterns are passed from untrusted input.",
                "A vulnerability in Vite could allow an attacker to read arbitrary files when the dev server is exposed.",
                "Users of affected versions should upgrade to the patched release.")) {
            assertFalse(LangueSortie.francais(anglais), anglais);
        }
    }

    /** IAG-08-S1 : résumés français, élisions et apostrophes typographiques comprises, admis. */
    @Test
    void iag08S1TexteFrancaisAdmis() {
        for (String francais : List.of(
                "Une faille de Vite permet de lire des fichiers du serveur de développement quand il est exposé au réseau.",
                "L’avis touche glob 10.x : l'option ignore peut être contournée ; la version 10.4.5 corrige le défaut.",
                "Quarkus 3.40 est une version LTS.",
                "Résumé.",
                "La CLI de glob exécute les commandes passées par -c/--cmd avec shell:true dans les versions 10.3.7 à 11.0.3.")) {
            assertTrue(LangueSortie.francais(francais), francais);
        }
    }

    /** Un titre ou une option en anglais cité entre guillemets ou accents graves ne compte pas. */
    @Test
    void passagesCitesIgnores() {
        assertTrue(LangueSortie.francais("L'avis « Path traversal in the glob package allows bypass of the ignore option »"
                + " touche glob."));
        assertTrue(LangueSortie.francais("Le paquet expose “is the server reachable from the network” et `--host to all`."));
        assertTrue(LangueSortie.francais("L'avis \"Path traversal in the glob package allows bypass of the ignore option\""
                + " touche glob."));
    }

    /** Un nom de paquet à trait d'union, de module ou de chemin est un identifiant, pas une suite de mots anglais. */
    @Test
    void identifiantsNonComptes() {
        assertTrue(LangueSortie.francais("Les projets qui dépendent de is-glob, path-to-regexp, has-flag ou the-answer"
                + " sont concernés."));
        assertTrue(LangueSortie.francais("Le module node:fs/promises et le paquet @types/is-in-ci restent concernés."));
    }

    /** Limites assumées : une phrase anglaise sous le seuil, ou entièrement citée, passe le contrôle. */
    @Test
    void limitesDeLHeuristique() {
        assertTrue(LangueSortie.francais("Upgrade to 10.4.5."), "sous le seuil de " + LangueSortie.MOTS_ANGLAIS_MIN);
        assertTrue(LangueSortie.francais("« The glob CLI allows attackers to bypass the ignore option. »"));
    }
}
