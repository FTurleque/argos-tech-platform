package io.argos.chain;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.alerting.RappelsReglementaires;
import io.argos.horloge.LectureHeure;
import io.argos.testsupport.Api;
import io.argos.testsupport.ArtisteFixtures;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;

/**
 * Bornes du dictionnaire métier et des rappels de la veille réglementaire (changement
 * {@code borner-listes-et-refus-de-la-veille-reglementaire}) : domaines d'un espace (REG-16), règles et experts d'un domaine
 * (REG-17, REG-18), jours de rappel (REG-07-S2, REG-19) et rattrapage d'un rappel manqué (REG-24). Les refus se prouvent
 * par l'API, sous des jetons réels ; l'état antérieur est posé en base.
 */
@QuarkusTest
class BornesVeilleReglementaireTest extends AppuiVeilleReglementaire {

    private static final int DOMAINES_MAX = 100;
    private static final int REGLES_MAX = 200;
    private static final int EXPERTS_MAX = 50;
    private static final String CARRIERE = "/domaines/carriere";
    private static final String REGLES = CARRIERE + "/regles";
    private static final String EXPERTS = CARRIERE + "/experts";
    private static final String RAPPELS = "/rappels";
    /** Sujet des comptes posés en base, retirés après chaque test : les comptes survivent à la remise à zéro. */
    private static final String PREFIXE_COMPTES = "bornes-reglementaires-";

    @Inject
    RappelsReglementaires rappels;

    private UUID jules;
    private LocalDate aujourdhui;

    @BeforeEach
    void preparerLesProfils() {
        jules = Api.compte("jules");
        aujourdhui = LectureHeure.jour(horloge);
        ArtisteFixtures.activer("hugo", "developpeur");
        ArtisteFixtures.activer("ines", "expert-metier");
        ArtisteFixtures.activer("jules", "developpeur");
        // Karim administre un autre espace : ce rôle ne lui donne aucun droit sur celui de hugo.
        Api.nouvelEspace("karim", "Autre espace réglementaire");
    }

    @AfterEach
    void retirerLesComptesPoses() {
        String poses = PREFIXE_COMPTES + "%";
        baseDeTest.exec("DELETE FROM expert_domaine WHERE compte_id IN (SELECT id FROM compte WHERE sujet_oidc LIKE ?)", poses);
        baseDeTest.exec("DELETE FROM appartenance WHERE compte_id IN (SELECT id FROM compte WHERE sujet_oidc LIKE ?)", poses);
        baseDeTest.exec("DELETE FROM compte WHERE sujet_oidc LIKE ?", poses);
    }

    // ------------------------------------------------------------------ REG-16 : domaines d'un espace

    /** Complète l'espace jusqu'au nombre de domaines donné. */
    private void completerLesDomaines(int nombre) {
        baseDeTest.exec("""
                INSERT INTO domaine_metier (espace_id, code, libelle, modifie_par, modifie_le)
                SELECT ?, 'domaine-' || rang, 'Domaine ' || rang, ?, now() FROM generate_series(?, ?) AS rang
                """, espace, ines, (int) domaines() + 1, nombre);
        assertEquals(nombre, domaines());
    }

    private long domaines() {
        return baseDeTest.count("SELECT count(*) FROM domaine_metier WHERE espace_id = ?", espace);
    }

    private ValidatableResponse nommer(String utilisateur, String code, String libelle) {
        return remplacer(utilisateur, "/domaines/" + code, Map.of("libelle", libelle));
    }

    /** REG-16-S1 : le centième domaine est enregistré. */
    @Test
    void reg16S1CentiemeDomaine() {
        completerLesDomaines(DOMAINES_MAX - 1);

        nommer("hugo", "retraite", "Retraite").statusCode(200).body("code", equalTo("retraite"));

        assertEquals(DOMAINES_MAX, domaines());
    }

    /** REG-16-S2 : le cent unième domaine est refusé, rien n'est enregistré. */
    @Test
    void reg16S2CentUniemeDomaine() {
        completerLesDomaines(DOMAINES_MAX);

        verifierSaisieRefusee(nommer("hugo", "retraite", "Retraite"), "code");

        assertEquals(DOMAINES_MAX, domaines());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM domaine_metier WHERE espace_id = ? AND code = 'retraite'", espace));
    }

    /** REG-16-S3 : à la borne, le libellé d'un domaine existant reste modifiable. */
    @Test
    void reg16S3LibelleModifieALaBorne() {
        reg.domaine(espace, "paie", "Paie", ines);
        completerLesDomaines(DOMAINES_MAX);

        nommer("hugo", "paie", "Paie et cotisations").statusCode(200).body("libelle", equalTo("Paie et cotisations"));

        assertEquals("Paie et cotisations",
                baseDeTest.string("SELECT libelle FROM domaine_metier WHERE espace_id = ? AND code = 'paie'", espace));
        assertEquals(DOMAINES_MAX, domaines());
    }

    /** REG-16-S4 : un contributeur ne crée aucun domaine, le refus est journalisé. */
    @Test
    void reg16S4MembreNonAdministrateur() {
        nommer("ines", "retraite", "Retraite").statusCode(403);

        assertEquals(List.of("PUT " + chemin("/domaines/retraite")), refus("ines", "ROLE_INSUFFISANT"));
        assertEquals(1, domaines(), "le seul domaine reste « carrière »");
    }

    /** REG-16-S5 : l'administrateur d'un autre espace reçoit 404 ; celui de l'espace crée le même domaine. */
    @Test
    void reg16S5AdministrateurDUnAutreEspace() {
        nommer("karim", "retraite", "Retraite").statusCode(404);
        assertEquals(1, domaines(), "le seul domaine reste « carrière »");

        nommer("hugo", "retraite", "Retraite").statusCode(200);
        assertEquals(2, domaines());
    }

    // ------------------------------------------------------------------ REG-17 : règles d'un domaine

    private static List<Map<String, String>> motsCles(int nombre) {
        return IntStream.rangeClosed(1, nombre).mapToObj(rang -> Map.of("type", "MOT_CLE", "valeur", "mot " + rang)).toList();
    }

    private List<String> regles() {
        return baseDeTest.strings("SELECT type || ' : ' || valeur FROM regle_dictionnaire WHERE espace_id = ?"
                + " AND domaine = 'carriere' ORDER BY type, valeur", espace);
    }

    private void poserUneRegle() {
        remplacer("hugo", REGLES, Map.of("regles", List.of(Map.of("type", "MOT_CLE", "valeur", "bulletin de paie"))))
                .statusCode(200);
        assertEquals(List.of("MOT_CLE : bulletin de paie"), regles());
    }

    /** REG-17-S1 : 200 règles distinctes sont enregistrées. */
    @Test
    void reg17S1DeuxCentsRegles() {
        ValidatableResponse reponse = remplacer("hugo", REGLES, Map.of("regles", motsCles(REGLES_MAX))).statusCode(200);

        assertEquals(REGLES_MAX, reponse.extract().jsonPath().getList("regles").size());
        assertEquals(REGLES_MAX, regles().size());
    }

    /** REG-17-S2 : 201 règles sont refusées, la règle en place est conservée. */
    @Test
    void reg17S2DeuxCentUneRegles() {
        poserUneRegle();

        verifierSaisieRefusee(remplacer("hugo", REGLES, Map.of("regles", motsCles(REGLES_MAX + 1))), "regles");

        assertEquals(List.of("MOT_CLE : bulletin de paie"), regles());
    }

    /** REG-17-S3 : l'administrateur d'un autre espace reçoit 404, les règles sont inchangées. */
    @Test
    void reg17S3AdministrateurDUnAutreEspace() {
        poserUneRegle();

        remplacer("karim", REGLES, Map.of("regles", motsCles(1))).statusCode(404);

        assertEquals(List.of("MOT_CLE : bulletin de paie"), regles());
    }

    // ------------------------------------------------------------------ REG-18 : experts d'un domaine

    /** Membres contributeurs de l'espace, posés en base. */
    private List<String> contributeurs(int nombre) {
        baseDeTest.exec("INSERT INTO compte (id, sujet_oidc, nom_affiche) SELECT gen_random_uuid(), ?::text || rang,"
                + " 'Contributeur ' || rang FROM generate_series(1, ?) AS rang", PREFIXE_COMPTES, nombre);
        baseDeTest.exec("INSERT INTO appartenance (espace_id, compte_id, role) SELECT ?, id, 'CONTRIBUTEUR' FROM compte"
                + " WHERE sujet_oidc LIKE ?::text || '%'", espace, PREFIXE_COMPTES);
        return baseDeTest.strings("SELECT id::text FROM compte WHERE sujet_oidc LIKE ?::text || '%' ORDER BY id::text",
                PREFIXE_COMPTES);
    }

    private List<String> experts() {
        return baseDeTest.strings("SELECT compte_id::text FROM expert_domaine WHERE espace_id = ? AND domaine = 'carriere'"
                + " ORDER BY compte_id::text", espace);
    }

    /** REG-18-S1 : 50 membres contributeurs sont désignés. */
    @Test
    void reg18S1CinquanteExperts() {
        List<String> comptes = contributeurs(EXPERTS_MAX);

        remplacer("hugo", EXPERTS, Map.of("comptes", comptes)).statusCode(200);

        assertEquals(EXPERTS_MAX, comptes.size());
        assertEquals(comptes, experts());
    }

    /** REG-18-S2 : 51 comptes, tous membres contributeurs, sont refusés ; l'experte en place est conservée. */
    @Test
    void reg18S2CinquanteEtUnComptes() {
        verifierSaisieRefusee(remplacer("hugo", EXPERTS, Map.of("comptes", contributeurs(EXPERTS_MAX + 1))), "comptes");

        assertEquals(List.of(ines.toString()), experts());
    }

    /** REG-18-S3 : l'administrateur d'un autre espace reçoit 404, les experts sont inchangés. */
    @Test
    void reg18S3AdministrateurDUnAutreEspace() {
        remplacer("karim", EXPERTS, Map.of("comptes", List.of(Api.compte("karim").toString()))).statusCode(404);

        assertEquals(List.of(ines.toString()), experts());
    }

    // ------------------------------------------------------------------ REG-07, REG-19 : jours de rappel

    private ValidatableResponse regler(String utilisateur, List<Integer> jours) {
        return remplacer(utilisateur, RAPPELS, Map.of("rappelsJours", jours));
    }

    private void verifierJours(Integer... jours) {
        Api.enTantQue("jules").when().get(chemin(RAPPELS)).then().statusCode(200).body("rappelsJours", contains(jours));
    }

    /** REG-07-S2 : un espace jamais réglé rappelle à 90, 30 et 7 jours. */
    @Test
    void reg07S2JoursDeRappelParDefaut() {
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM reg_parametres WHERE espace_id = ?", espace));

        verifierJours(90, 30, 7);
    }

    /** REG-19-S1 : dix jours distincts, dont 0 et 365, sont enregistrés et rendus du plus lointain au plus proche. */
    @Test
    void reg19S1DixValeursAuxBornes() {
        regler("hugo", List.of(7, 0, 365, 30, 90, 1, 180, 15, 60, 45)).statusCode(200);

        verifierJours(365, 180, 90, 60, 45, 30, 15, 7, 1, 0);
    }

    /** REG-19-S2 : onze jours distincts sont refusés. */
    @Test
    void reg19S2OnzeValeurs() {
        verifierSaisieRefusee(regler("hugo", List.of(7, 0, 365, 30, 90, 1, 180, 15, 60, 45, 120)), "rappelsJours");

        verifierJours(90, 30, 7);
    }

    /** REG-19-S3 : 366 jours dépassent la borne, la valeur admise qui l'accompagne n'est pas retenue. */
    @Test
    void reg19S3ValeurDe366Jours() {
        verifierSaisieRefusee(regler("hugo", List.of(45, 366)), "rappelsJours");

        verifierJours(90, 30, 7);
    }

    /** REG-19-S4 : une valeur négative est refusée, les jours réglés sont conservés. */
    @Test
    void reg19S4ValeurNegative() {
        regler("hugo", List.of(45)).statusCode(200);

        verifierSaisieRefusee(regler("hugo", List.of(-1)), "rappelsJours");

        verifierJours(45);
    }

    /** REG-19-S5 : une liste vide est refusée, les jours réglés sont conservés. */
    @Test
    void reg19S5ListeVide() {
        regler("hugo", List.of(45)).statusCode(200);

        verifierSaisieRefusee(regler("hugo", List.of()), "rappelsJours");

        verifierJours(45);
    }

    /** REG-19-S6 : un contributeur ne règle pas les rappels, le refus est journalisé. */
    @Test
    void reg19S6MembreNonAdministrateur() {
        regler("ines", List.of(15)).statusCode(403);

        assertEquals(List.of("PUT " + chemin(RAPPELS)), refus("ines", "ROLE_INSUFFISANT"));
        verifierJours(90, 30, 7);
    }

    /** REG-19-S7 : l'administrateur d'un autre espace ne lit ni ne règle les rappels. */
    @Test
    void reg19S7AdministrateurDUnAutreEspace() {
        Api.enTantQue("karim").when().get(chemin(RAPPELS)).then().statusCode(404);
        regler("karim", List.of(15)).statusCode(404);

        verifierJours(90, 30, 7);
    }

    // ------------------------------------------------------------------ REG-24 : rattrapage d'un rappel manqué

    /** Fiche validée entrant en vigueur dans le nombre de jours donné, jamais rappelée. */
    private void poserFicheEntrantDans(int jours, String identifiant, String titre) {
        UUID texte = reg.texte(identifiant, titre, aujourdhui.minusDays(30), aujourdhui.plusDays(jours));
        reg.fiche(texte, espace, "carriere", "VALIDEE", "Résumé", ines);
    }

    /** Exécute la tâche des rappels au jour donné et rend le nombre de messages créés. */
    private int rappeler(LocalDate jour) {
        return rappels.executer(jour, horloge.instant()).resultats().size();
    }

    /** Rappels reçus par le compte, par titre. */
    private List<String> rappelsDe(UUID compte) {
        return baseDeTest.strings("SELECT titre FROM alerte WHERE nature = 'RAPPEL' AND compte_id = ? ORDER BY titre", compte);
    }

    private String titreAttendu(int jours, String titre) {
        return "Entrée en vigueur dans " + jours + " jours (" + aujourdhui.plusDays(jours) + ") : " + titre;
    }

    /** REG-24-S1 : manqué la veille, le rappel J-30 part à 29 jours, une seule fois, à l'experte et au profil expert-métier. */
    @Test
    void reg24S1RappelRattrapeLeLendemain() {
        ArtisteFixtures.activer("jules", "developpeur", "expert-metier");
        poserFicheEntrantDans(29, "JORFTEXT000099600001", "Décret au rappel manqué");

        assertEquals(2, rappeler(aujourdhui), "J-30 rattrapé à J-29");

        for (UUID destinataire : List.of(ines, jules)) {
            assertEquals(List.of(titreAttendu(29, "Décret au rappel manqué")), rappelsDe(destinataire));
        }
        assertEquals(0, rappeler(aujourdhui.plusDays(1)), "aucun second rappel J-30");
        assertEquals(0, rappeler(aujourdhui.plusDays(2)), "hors du rattrapage");
    }

    /** REG-24-S2 : dernier jour du rattrapage, le rappel J-30 part à 28 jours. */
    @Test
    void reg24S2DernierJourDuRattrapage() {
        poserFicheEntrantDans(28, "JORFTEXT000099600002", "Décret au dernier jour du rattrapage");

        assertEquals(1, rappeler(aujourdhui));

        assertEquals(List.of(titreAttendu(28, "Décret au dernier jour du rattrapage")), rappelsDe(ines));
    }

    /**
     * REG-24-S3 : à 27 jours, le rappel J-30 jamais parti ne part plus. La fiche n'a jamais été rappelée : la clé
     * d'idempotence n'explique pas l'absence. Le même passage rappelle une fiche à 28 jours, ce qui prouve qu'il a eu lieu.
     */
    @Test
    void reg24S3RattrapageDepasse() {
        poserFicheEntrantDans(27, "JORFTEXT000099600003", "Décret au rattrapage dépassé");
        poserFicheEntrantDans(28, "JORFTEXT000099600004", "Décret encore rattrapé");
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM alerte"));

        assertEquals(1, rappeler(aujourdhui));

        assertEquals(List.of(titreAttendu(28, "Décret encore rattrapé")), rappelsDe(ines));
    }

    /** REG-24-S4 : parti le jour prévu, le rappel J-30 ne part ni le lendemain ni le surlendemain. */
    @Test
    void reg24S4RappelDejaEnvoye() {
        poserFicheEntrantDans(30, "JORFTEXT000099600005", "Décret rappelé le jour prévu");
        assertEquals(1, rappeler(aujourdhui));

        assertEquals(0, rappeler(aujourdhui.plusDays(1)), "aucun second message le lendemain");
        assertEquals(0, rappeler(aujourdhui.plusDays(2)), "aucun second message le surlendemain");

        assertEquals(List.of(titreAttendu(30, "Décret rappelé le jour prévu")), rappelsDe(ines));
    }
}
