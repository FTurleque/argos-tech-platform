package io.argos.aigateway;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Contrôle de langue des sorties de modèle (IAG-08-S1) : un texte qui contient une lettre hors alphabet latin, rédigé
 * pour l'essentiel en anglais ou assez long sans marque de français est refusé ; un texte français, même chargé de termes
 * techniques ou d'un titre anglais cité, est admis. Les limites connues de l'heuristique (texte trop court pour être jugé)
 * sont fixées ici pour qu'aucun changement ne les déplace sans le dire.
 */
class LangueSortieTest {

    /** Six mots, aucun marqueur français, aucun marqueur anglais. */
    static final String SIX_MOTS_SANS_MARQUE = "Keycloak authorization bypass via incorrect comparison.";
    /** Cinq mots, aucun marqueur. */
    static final String CINQ_MOTS_SANS_MARQUE = "Keycloak authorization bypass via comparison.";
    /** Six mots, un marqueur français : « par ». */
    static final String SIX_MOTS_UNE_MARQUE = "Keycloak contournement autorisation par comparaison incorrecte.";
    /** Trois marqueurs anglais (« is », « and », « the »), deux marqueurs français (« le », « dans »). */
    static final String TROIS_ANGLAIS_DEUX_FRANCAIS = "Le serveur Vite is exposed and patched dans the cluster.";
    /** Le même texte et un troisième marqueur français : « pour ». */
    static final String TROIS_ANGLAIS_TROIS_FRANCAIS = "Le serveur Vite is exposed and patched dans the cluster pour maintenance.";
    /** Deux marqueurs anglais (« is », « to »), aucun marqueur français. */
    static final String DEUX_ANGLAIS = "Keycloak is exposed to attackers.";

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

    /** IAG-08-S1 : résumés relevés à la recette R-10 du 2026-12-11 (chinois, titres et phrases anglaises), refusés. */
    @Test
    void iag08S1ResumesDeLaRecetteR10Refuses() {
        for (String releve : List.of(
                "Keycloak中发现了一个漏洞，允许未授权访问资源。",
                "minimatch 10.2.6 可能导致拒绝服务攻击，影响使用该库的应用。",
                "Glob: `ignore` pattern silently bypassed when `root`/`cwd` path contains braces",
                "Vite: `server.fs.deny` bypassed, sensitive files accessible via queries to the dev server",
                "Keycloak 4.0.0 vulnerable to authorization bypass via incorrect URI comparison.")) {
            assertFalse(LangueSortie.francais(releve), releve);
        }
    }

    /** IAG-08-S1 : un résumé court en anglais, sans mot outil, relevé à la recette R-10, est refusé dès six mots. */
    @Test
    void iag08S1ResumeCourtEnAnglaisRefuse() {
        assertFalse(LangueSortie.francais(
                "Vite: `server.fs.deny` bypassed, sensitive files accessible via queries."));
        assertFalse(LangueSortie.francais("Keycloak authorization bypass via incorrect comparison."));
    }

    /** IAG-08-S1 : toute lettre hors alphabet latin est refusée, même citée ou isolée dans une phrase française. */
    @Test
    void iag08S1LettreHorsAlphabetLatinRefusee() {
        assertFalse(LangueSortie.francais("Une faille de Keycloak permet l'accès aux ressources : 漏洞."));
        assertFalse(LangueSortie.francais("L'avis « 漏洞 » touche glob dans les versions antérieures à 10.4.5."));
        assertFalse(LangueSortie.francais("Уязвимость dans la bibliothèque permet de lire des fichiers du serveur."));
        assertFalse(LangueSortie.francais("ثغرة dans la bibliothèque permet de lire des fichiers du serveur."));
    }

    /** Un résumé nominal, télégraphique, reste admis dès qu'il compte un marqueur français. */
    @Test
    void resumeTelegraphiqueAdmis() {
        for (String telegraphique : List.of(
                "Vulnérabilité critique corrigée dans glob 10.4.5, versions antérieures concernées.",
                "Fin de support publiée, version recommandée désormais obsolète.",
                "Failles corrigées avant la version 10.4.5, contournement possible sous Windows.")) {
            assertTrue(LangueSortie.francais(telegraphique), telegraphique);
        }
    }

    /** Les symboles grecs (µ, μ, Ω) d'un texte français ne sont pas une écriture étrangère. */
    @Test
    void symbolesGrecsAdmis() {
        assertTrue(LangueSortie.francais("Latence de 12 \u03bcs et résistance de 5 \u03a9 mesurées sur le serveur de test."));
    }

    /**
     * Justification et autres champs qui ne sont pas des résumés : alphabet latin et pas d'anglais, sans minimum de
     * marqueurs français ; un libellé nominal est admis.
     */
    @Test
    void iag08S1ChampHorsResumeSansMinimumDeMarquesFrancaises() {
        assertTrue(LangueSortie.nonAnglais("Domaine correspondant: fiscalité locale, taxes foncières, collectivités territoriales."));
        assertTrue(LangueSortie.nonAnglais("Projet Alpha dépend directement du paquet glob."));
        assertFalse(LangueSortie.nonAnglais("The project depends on the glob package that is affected by the issue."));
        assertFalse(LangueSortie.nonAnglais("项目依赖受影响的软件包。"));
    }

    /** Les lettres latines accentuées, la ponctuation et le signe micro ne sont pas des écritures étrangères. */
    @Test
    void lettresLatinesAccentueesEtSigneMicroAdmis() {
        assertTrue(LangueSortie.francais("Œuvre, naïveté, façon : la latence de 12 µs est mesurée sur le serveur de test."));
    }

    /** IAG-08-S1 : un texte assez long, sans le minimum de marqueurs français, est refusé même sans marqueur anglais. */
    @Test
    void iag08S1TexteLongSansMarqueFrancaisRefuse() {
        assertFalse(LangueSortie.francais("Vite bypassed sensitive files accessible queries server exposed network"));
        assertFalse(LangueSortie.francais("Keycloak Vulnerabilite autorisation contournement comparaison incorrecte adresses mal"));
    }

    /** Limites assumées : un texte trop court pour être jugé passe ; un texte entièrement cité n'est plus admis. */
    @Test
    void limitesDeLHeuristique() {
        assertTrue(LangueSortie.francais("Upgrade to 10.4.5."), "sous le seuil de " + LangueSortie.MOTS_ANGLAIS_MIN);
        assertTrue(LangueSortie.francais("Faille Keycloak"), "sous le seuil de " + LangueSortie.MOTS_MIN_POUR_JUGER + " mots");
        assertFalse(LangueSortie.francais("« The glob CLI allows attackers to bypass the ignore option. »"));
    }

    /** IAG-08-S4 : six mots, le seuil de jugement, sans marqueur français. */
    @Test
    void iag08S4ResumeDeSixMotsSansMarqueDeFrancaisRefuse() {
        assertFalse(LangueSortie.francais(SIX_MOTS_SANS_MARQUE));
        assertTrue(LangueSortie.nonAnglais(SIX_MOTS_SANS_MARQUE), "refusé faute de français, pas comme anglais");
    }

    /** IAG-08-S5 : cinq mots, juste sous le seuil de jugement. */
    @Test
    void iag08S5ResumeDeCinqMotsSansMarqueDeFrancaisAdmis() {
        assertTrue(LangueSortie.francais(CINQ_MOTS_SANS_MARQUE));
    }

    /** IAG-08-S6 : six mots, un seul marqueur français suffit. */
    @Test
    void iag08S6ResumeDeSixMotsAvecUneMarqueDeFrancaisAdmis() {
        assertTrue(LangueSortie.francais(SIX_MOTS_UNE_MARQUE));
    }

    /** IAG-08-S7 : trois marqueurs anglais plus nombreux que les français sont refusés, à égalité le texte est admis. */
    @Test
    void iag08S7TroisMarqueursAnglaisRefuses() {
        assertFalse(LangueSortie.nonAnglais(TROIS_ANGLAIS_DEUX_FRANCAIS));
        assertFalse(LangueSortie.francais(TROIS_ANGLAIS_DEUX_FRANCAIS));
        assertTrue(LangueSortie.nonAnglais(TROIS_ANGLAIS_TROIS_FRANCAIS));
        assertTrue(LangueSortie.francais(TROIS_ANGLAIS_TROIS_FRANCAIS));
    }

    /** IAG-08-S8 : deux marqueurs anglais, sans marqueur français, ne font pas un texte anglais ; un troisième, si. */
    @Test
    void iag08S8DeuxMarqueursAnglaisAdmis() {
        assertTrue(LangueSortie.nonAnglais(DEUX_ANGLAIS));
        assertFalse(LangueSortie.nonAnglais("Keycloak is exposed to the attackers."), "trois marqueurs anglais");
    }
}
