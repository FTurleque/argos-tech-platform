package io.argos.ingestion.francetravail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.francetravail.DonneesMarcheTravail.Publication;
import io.argos.ingestion.francetravail.DonneesMarcheTravail.Reponse;
import io.argos.ingestion.francetravail.DonneesMarcheTravail.UniteSalaire;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.ServeurHttpSimule;
import io.argos.testsupport.ServeurHttpSimule.Stub;

/**
 * Client de l'API Marché du travail de France Travail (EMP-04) face à des réponses simulées servies par un serveur local :
 * aucune API réelle n'est contactée, et le format des réponses est celui, provisoire, décrit dans
 * {@code src/test/resources/fixtures/NOTICE} (question G-Q68). Les identifiants du client OAuth2 sont des secrets : ils ne
 * figurent ni dans une adresse, ni dans un message d'erreur, ni dans le journal ; ni le code du métier ni le territoire
 * d'un baromètre ne figurent dans le journal (EMP-09).
 */
class ClientMarcheTravailTest {

    private static final String IDENTIFIANT = "identifiant-de-test-client";
    private static final String SECRET = "secret-de-test-0123456789";
    private static final String JETON = "jeton-de-test-0123456789";
    private static final String PORTEE = "portee-de-test";
    private static final Duration DELAI = Duration.ofSeconds(5);
    private static final long TAILLE_MAX = 1_048_576;
    /** Assez pour le jeton, trop peu pour les publications des fixtures. */
    private static final long TAILLE_REDUITE = 200;
    private static final int DEBIT = 100;
    private static final Instant DEPART = Instant.parse("2026-12-09T10:00:00Z");
    private static final String METIER = "M1805";
    private static final String TERRITOIRE = "DEP-69";
    private static final String RESSOURCES = "DEMANDEURS_INSCRITS=/marche/demandeurs/{rome}/{territoire};"
            + "DIFFICULTES_RECRUTEMENT=/marche/difficultes/{rome}/{territoire};"
            + "SALAIRE_PROPOSE=/marche/salaires/{rome}/{territoire}";
    private static final String CHEMIN_DEMANDEURS = "/api/marche/demandeurs/" + METIER + "/" + TERRITOIRE;

    private ServeurHttpSimule serveur;
    private HorlogeReglable horloge;
    private EtatMarcheTravail etat;

    @BeforeEach
    void demarrer() {
        serveur = ServeurHttpSimule.demarrer();
        horloge = new HorlogeReglable(DEPART, ZoneOffset.UTC);
        etat = new EtatMarcheTravail();
        serveur.programmer("/jeton", Stub.succes(fixture("jeton.json")));
    }

    @AfterEach
    void arreter() {
        serveur.close();
    }

    private ParametresMarcheTravail parametres(Optional<String> secret, Duration delai, long tailleMax, int debit) {
        return new ParametresMarcheTravail(Optional.of(serveur.base() + "/jeton"), Optional.of(serveur.base() + "/api"),
                Optional.of(PORTEE), Optional.of(IDENTIFIANT), secret, Optional.of(RESSOURCES), delai, tailleMax, debit);
    }

    private ClientMarcheTravail client() {
        return client(parametres(Optional.of(SECRET), DELAI, TAILLE_MAX, DEBIT));
    }

    private ClientMarcheTravail client(ParametresMarcheTravail parametres) {
        return new ClientMarcheTravail(parametres, horloge, etat);
    }

    private static String fixture(String nom) {
        try {
            return Files.readString(Path.of("src/test/resources/fixtures/emploi", nom), StandardCharsets.UTF_8);
        } catch (IOException illisible) {
            throw new IllegalStateException("fixture " + nom, illisible);
        }
    }

    private void programmer(String chemin, String fixture) {
        serveur.programmer("/api" + chemin, Stub.succes(fixture(fixture)));
    }

    private Reponse demandeurs(ClientMarcheTravail client) {
        return client.publications(IndicateurMarche.DEMANDEURS_INSCRITS, METIER, TERRITOIRE);
    }

    /** EMP-04-S3 : chaque publication porte sa période et sa date de publication. */
    @Test
    void lesPublicationsNumeriquesPortentPeriodeEtDateDePublication() {
        programmer("/marche/demandeurs/" + METIER + "/" + TERRITOIRE, "demandeurs-inscrits.json");

        Reponse reponse = demandeurs(client());

        assertEquals(List.of(
                new Publication(IndicateurMarche.DEMANDEURS_INSCRITS, LocalDate.parse("2026-04-01"),
                        LocalDate.parse("2026-06-30"), new BigDecimal("1250"), null, null, LocalDate.parse("2026-07-20")),
                new Publication(IndicateurMarche.DEMANDEURS_INSCRITS, LocalDate.parse("2026-07-01"),
                        LocalDate.parse("2026-09-30"), new BigDecimal("1310.5"), null, null, LocalDate.parse("2026-10-20"))),
                reponse.publications());
        assertEquals(0, reponse.ecartees());
    }

    @Test
    void lesIndicateursTextuelsRendentUnTexte() {
        programmer("/marche/difficultes/" + METIER + "/" + TERRITOIRE, "difficultes-recrutement.json");

        Reponse reponse = client().publications(IndicateurMarche.DIFFICULTES_RECRUTEMENT, METIER, TERRITOIRE);

        assertEquals(2, reponse.publications().size());
        assertEquals("fortes", reponse.publications().get(0).texte());
        assertEquals("très fortes", reponse.publications().get(1).texte());
        assertEquals(null, reponse.publications().get(1).nombre());
    }

    /** EMP-06-S1 : le salaire garde l'unité publiée ; sans unité reconnue, la ligne est écartée. */
    @Test
    void leSalaireGardeSonUnite() {
        programmer("/marche/salaires/" + METIER + "/" + TERRITOIRE, "salaire-propose.json");

        Reponse reponse = client().publications(IndicateurMarche.SALAIRE_PROPOSE, METIER, TERRITOIRE);

        assertEquals(1, reponse.publications().size());
        assertEquals(UniteSalaire.BRUT_MENSUEL, reponse.publications().get(0).unite());
        assertEquals(new BigDecimal("3100"), reponse.publications().get(0).nombre());
        assertEquals(1, reponse.ecartees(), "salaire sans unité reconnue");
    }

    /** Une ligne illisible est écartée et comptée ; les autres sont gardées. */
    @Test
    void lesLignesIllisiblesSontEcarteesEtComptees() {
        programmer("/marche/demandeurs/" + METIER + "/" + TERRITOIRE, "reponse-partielle.json");

        Reponse reponse = demandeurs(client());

        assertEquals(List.of(LocalDate.parse("2026-07-01")),
                reponse.publications().stream().map(Publication::debut).toList());
        assertEquals(6, reponse.ecartees());
    }

    /** EMP-05 / design : une absence de données (secret statistique, petit effectif) n'est ni une erreur ni un zéro. */
    @Test
    void uneAbsenceDeDonneesNEstPasUneErreurNiUnZero() {
        programmer("/marche/demandeurs/" + METIER + "/" + TERRITOIRE, "periodes-vides.json");
        assertEquals(new Reponse(List.of(), 0), demandeurs(client()));

        serveur.programmer(CHEMIN_DEMANDEURS, Stub.status(404));
        assertEquals(new Reponse(List.of(), 0), demandeurs(client()));
        assertEquals(0, etat.echecsConsecutifs());
    }

    /** Les identifiants voyagent dans le corps du formulaire de jeton, jamais dans une adresse. */
    @Test
    void lesIdentifiantsVoyagentDansLeCorpsDuJetonEtLeJetonParEnTete() {
        programmer("/marche/demandeurs/" + METIER + "/" + TERRITOIRE, "demandeurs-inscrits.json");

        demandeurs(client());

        ServeurHttpSimule.Received jeton = serveur.received("/jeton").get(0);
        assertEquals("POST", jeton.method());
        assertTrue(jeton.body().contains("grant_type=client_credentials"), jeton.body());
        assertTrue(jeton.body().contains("client_id=" + IDENTIFIANT), jeton.body());
        assertTrue(jeton.body().contains("client_secret=" + SECRET), jeton.body());
        assertTrue(jeton.body().contains("scope=" + PORTEE), jeton.body());
        assertFalse(jeton.pathAndQuery().contains(SECRET));
        ServeurHttpSimule.Received donnees = serveur.received("/api/marche").get(0);
        assertEquals(List.of("Bearer " + JETON), donnees.headers().get("Authorization"));
        assertFalse(donnees.pathAndQuery().contains(SECRET));
        assertFalse(donnees.pathAndQuery().contains(JETON));
    }

    @Test
    void leJetonEstGardeJusqueSonExpirationPuisRenouvele() {
        programmer("/marche/demandeurs/" + METIER + "/" + TERRITOIRE, "demandeurs-inscrits.json");
        ClientMarcheTravail client = client();

        demandeurs(client);
        demandeurs(client);
        assertEquals(1, serveur.received("/jeton").size());

        horloge.avancer(Duration.ofMinutes(30));
        demandeurs(client);
        assertEquals(2, serveur.received("/jeton").size());
    }

    /** Un jeton refusé par les données est oublié : le passage suivant en demande un neuf. */
    @Test
    void unJetonRefuseParLesDonneesEstOublie() {
        serveur.programmer(CHEMIN_DEMANDEURS, Stub.status(401));
        ClientMarcheTravail client = client();

        assertEquals(ErreurMarcheTravail.Motif.REFUSEE,
                assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client)).motif());
        assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client));

        assertEquals(2, serveur.received("/jeton").size());
    }

    @Test
    void unJetonRefuseEstUneErreurDIdentifiants() {
        serveur.programmer("/jeton", Stub.status(401));

        ErreurMarcheTravail erreur = assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client()));

        assertEquals(ErreurMarcheTravail.Motif.JETON_REFUSE, erreur.motif());
        assertEquals(List.of(), serveur.received("/api"));
    }

    @Test
    void unJetonIllisibleOuSansValeurEstRefuse() {
        for (String corps : List.of("", "pas du json", "{}", "{\"access_token\":\"\",\"expires_in\":100}",
                "{\"access_token\":\"x\",\"expires_in\":\"jamais\"}")) {
            serveur.programmer("/jeton", Stub.succes(corps));

            ErreurMarcheTravail erreur = assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client()), corps);

            assertEquals(ErreurMarcheTravail.Motif.JETON_REFUSE, erreur.motif(), corps);
        }
    }

    @Test
    void lesStatutsHttpDesDonneesSontDistingues() {
        assertEquals(ErreurMarcheTravail.Motif.REFUSEE, motifPour(401));
        assertEquals(ErreurMarcheTravail.Motif.REFUSEE, motifPour(403));
        assertEquals(ErreurMarcheTravail.Motif.LIMITEE, motifPour(429));
        assertEquals(ErreurMarcheTravail.Motif.ERREUR_SERVEUR, motifPour(500));
        assertEquals(ErreurMarcheTravail.Motif.ERREUR_SERVEUR, motifPour(503));
        assertEquals(ErreurMarcheTravail.Motif.REPONSE_INVALIDE, motifPour(418));
    }

    private ErreurMarcheTravail.Motif motifPour(int statut) {
        serveur.programmer(CHEMIN_DEMANDEURS, Stub.status(statut));
        return assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client())).motif();
    }

    @Test
    void leDelaiDemandeParLaSourceEstConserve() {
        serveur.programmer(CHEMIN_DEMANDEURS, new Stub(429, "", Map.of("Retry-After", "17")));

        ErreurMarcheTravail erreur = assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client()));

        assertEquals(Duration.ofSeconds(17), erreur.reessayerApres());
    }

    @Test
    void uneRedirectionNEstPasSuivie() {
        serveur.programmer(CHEMIN_DEMANDEURS, new Stub(302, "", Map.of("Location", serveur.base() + "/ailleurs")));

        ErreurMarcheTravail erreur = assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client()));

        assertEquals(ErreurMarcheTravail.Motif.REPONSE_INVALIDE, erreur.motif());
        assertEquals(List.of(), serveur.received("/ailleurs"));
    }

    @Test
    void uneReponseIllisibleOuSansListeEstRefusee() {
        for (String corps : List.of("", "pas du json", "[]", "{}", "{\"periodes\":\"non\"}")) {
            serveur.programmer(CHEMIN_DEMANDEURS, Stub.succes(corps));

            ErreurMarcheTravail erreur = assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client()), corps);

            assertEquals(ErreurMarcheTravail.Motif.REPONSE_INVALIDE, erreur.motif(), corps);
        }
    }

    @Test
    void uneReponseTropVolumineuseEstRefusee() {
        programmer("/marche/demandeurs/" + METIER + "/" + TERRITOIRE, "demandeurs-inscrits.json");

        ErreurMarcheTravail erreur = assertThrows(ErreurMarcheTravail.class,
                () -> demandeurs(client(parametres(Optional.of(SECRET), DELAI, TAILLE_REDUITE, DEBIT))));

        assertEquals(ErreurMarcheTravail.Motif.REPONSE_TROP_VOLUMINEUSE, erreur.motif());
    }

    @Test
    void uneSourceLenteEstAbandonnee() {
        serveur.programmer(CHEMIN_DEMANDEURS, Stub.retenue(200, "{}", Map.of()));

        ErreurMarcheTravail erreur = assertThrows(ErreurMarcheTravail.class,
                () -> demandeurs(client(parametres(Optional.of(SECRET), Duration.ofMillis(300), TAILLE_MAX, DEBIT))));

        assertEquals(ErreurMarcheTravail.Motif.DELAI, erreur.motif());
    }

    @Test
    void uneSourceInjoignableEstSignalee() {
        ParametresMarcheTravail injoignable = new ParametresMarcheTravail(Optional.of("http://localhost:1/jeton"),
                Optional.of("http://localhost:1/api"), Optional.empty(), Optional.of(IDENTIFIANT), Optional.of(SECRET),
                Optional.of(RESSOURCES), DELAI, TAILLE_MAX, DEBIT);

        ErreurMarcheTravail erreur = assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client(injoignable)));

        assertEquals(ErreurMarcheTravail.Motif.INJOIGNABLE, erreur.motif());
    }

    /** Sans identifiants, sans adresse ou sans ressource configurée, aucune requête ne part. */
    @Test
    void sansConfigurationAucuneRequeteNePart() {
        ClientMarcheTravail sansSecret = client(parametres(Optional.empty(), DELAI, TAILLE_MAX, DEBIT));
        ClientMarcheTravail secretBlanc = client(parametres(Optional.of(" "), DELAI, TAILLE_MAX, DEBIT));

        assertFalse(sansSecret.configure());
        assertFalse(secretBlanc.configure());
        assertEquals(ErreurMarcheTravail.Motif.NON_CONFIGUREE,
                assertThrows(ErreurMarcheTravail.class, () -> demandeurs(sansSecret)).motif());
        assertEquals(ErreurMarcheTravail.Motif.NON_CONFIGUREE,
                assertThrows(ErreurMarcheTravail.class, () -> demandeurs(secretBlanc)).motif());
        assertEquals(ErreurMarcheTravail.Motif.NON_CONFIGUREE, assertThrows(ErreurMarcheTravail.class,
                () -> client().publications(IndicateurMarche.EMBAUCHES, METIER, TERRITOIRE)).motif(), "ressource non réglée");
        assertEquals(List.of(), serveur.received("/"));
    }

    /** Le débit local borne les requêtes par seconde, jeton compris : au-delà, rien ne part, et le débit se renouvelle. */
    @Test
    void leDebitLocalEstBorne() {
        programmer("/marche/demandeurs/" + METIER + "/" + TERRITOIRE, "demandeurs-inscrits.json");
        ClientMarcheTravail limite = client(parametres(Optional.of(SECRET), DELAI, TAILLE_MAX, 3));

        demandeurs(limite);
        demandeurs(limite);
        ErreurMarcheTravail erreur = assertThrows(ErreurMarcheTravail.class, () -> demandeurs(limite));

        assertEquals(ErreurMarcheTravail.Motif.DEBIT_LOCAL, erreur.motif());
        assertEquals(2, serveur.received("/api/marche").size());
        horloge.avancer(Duration.ofSeconds(1));
        demandeurs(limite);
        assertEquals(3, serveur.received("/api/marche").size());
    }

    /** Le métier et le territoire sont validés avant de former l'adresse : rien d'autre ne peut s'y glisser. */
    @Test
    void unMetierOuUnTerritoireMalFormeEstRefuseAvantTouteRequete() {
        ClientMarcheTravail client = client();

        for (String metier : new String[] {"m1805", "M180", "M1805/../x", "M1805?a=b", "", null}) {
            assertThrows(IllegalArgumentException.class,
                    () -> client.publications(IndicateurMarche.DEMANDEURS_INSCRITS, metier, TERRITOIRE), String.valueOf(metier));
        }
        for (String territoire : new String[] {"69", "DEP-6", "DEP-69/../x", "CH-VD", "", null}) {
            assertThrows(IllegalArgumentException.class,
                    () -> client.publications(IndicateurMarche.DEMANDEURS_INSCRITS, METIER, territoire),
                    String.valueOf(territoire));
        }
        assertEquals(List.of(), serveur.received("/"));
    }

    @Test
    void lEtatDeLaSourceSuitLesAppels() {
        programmer("/marche/demandeurs/" + METIER + "/" + TERRITOIRE, "demandeurs-inscrits.json");
        demandeurs(client());
        assertEquals(Optional.of(DEPART), etat.derniereReussite());
        assertEquals(0, etat.echecsConsecutifs());

        serveur.programmer(CHEMIN_DEMANDEURS, Stub.status(500));
        horloge.avancer(Duration.ofMinutes(1));
        assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client()));
        assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client()));

        assertEquals(Optional.of(ErreurMarcheTravail.Motif.ERREUR_SERVEUR), etat.derniereErreur());
        assertEquals(2, etat.echecsConsecutifs());
        assertEquals(Optional.of(DEPART), etat.derniereReussite());
    }

    /** Ni les identifiants, ni le jeton, ni le métier, ni le territoire ne figurent dans un message ou le journal (EMP-09). */
    @Test
    void rienDeSecretNiDeBarometreDansLesMessagesNiLeJournal() {
        try (JournalCapture journal = JournalCapture.demarrer()) {
            for (int statut : new int[] {401, 429, 500, 418}) {
                serveur.programmer(CHEMIN_DEMANDEURS, Stub.status(statut));
                ErreurMarcheTravail erreur = assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client()));
                verifierSansSecretNiBarometre(String.valueOf(erreur.getMessage()));
                verifierSansSecretNiBarometre(String.valueOf(erreur.getCause()));
            }
            serveur.programmer("/jeton", Stub.status(401));
            verifierSansSecretNiBarometre(assertThrows(ErreurMarcheTravail.class, () -> demandeurs(client())).getMessage());
            verifierSansSecretNiBarometre(client().toString());
            verifierSansSecretNiBarometre(parametres(Optional.of(SECRET), DELAI, TAILLE_MAX, DEBIT).toString());
            verifierSansSecretNiBarometre(journal.texte());
            assertTrue(journal.contient("Marché du travail"), "l'échec est journalisé, sans barometre : " + journal.texte());
        }
    }

    private static void verifierSansSecretNiBarometre(String texte) {
        for (String interdit : new String[] {SECRET, JETON, IDENTIFIANT, METIER, TERRITOIRE}) {
            assertFalse(texte.contains(interdit), interdit + " dans : " + texte);
        }
    }
}
