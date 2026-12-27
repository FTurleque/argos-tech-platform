package io.argos.projectintel;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.literal.NamedLiteral;
import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.inventory.ProjectDirectory;
import io.argos.scm.ActiviteDepot;
import io.argos.scm.ParametresForges;
import io.argos.scm.RepositoryActivity;
import io.argos.scm.RepositoryRef;
import io.argos.testsupport.Api;
import io.argos.testsupport.Pannes;
import io.argos.testsupport.SimulatedSyntheseIa;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.argos.commun.ContexteBase;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Activité des projets (tâches 1.1, 1.2, 2.2) : lecture GitHub et GitLab simulée par le serveur HTTP
 * local, agrégation sans identité, consultation sous RLS, quotas, synthèse marquée, purge à 13 mois.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class ActiviteProjetsTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    @Inject
    TestDb baseDeTest;

    @Inject
    ProjectDirectory projets;

    @Inject
    CollecteActivite collecte;

    @Inject
    PurgeActivite purge;

    @Inject
    ActiviteQueries queries;

    @Inject
    ContexteBase base;

    @Inject
    SimulatedSyntheseIa syntheseIa;

    @Inject
    SyntheseActivite syntheses;

    @Inject
    @Any
    Instance<SyntheseIa> modeles;

    @Inject
    RepositoryActivity forges;

    private UUID espace;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("alice", "Équipe activité");
    }

    private static String ilYa(int jours) {
        return Instant.now().minus(jours, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString();
    }

    /**
     * Dépôt GitHub simulé : 3 tickets ouverts et 2 fermés sur 30 jours (dont un créé il y a 40 jours),
     * 2 pull requests ouvertes dont 1 fusionnée, 3 exécutions d'Actions, 1 version publiée, 1 jalon
     * « v1.0 » à 27 tickets fermés sur 30. Chaque élément porte des champs d'identité (bob, carol).
     */
    static void depotGithub(String depot) {
        String base = "/github/repos/" + depot;
        StubServer.programmer(base + "/issues", Stub.succes("""
                [
                 {"number":1,"title":"Bug","user":{"login":"bob"},"assignee":{"login":"carol"},"created_at":"%s","closed_at":null},
                 {"number":2,"title":"Doc","user":{"login":"bob"},"created_at":"%s","closed_at":"%s"},
                 {"number":3,"title":"Vieux","user":{"login":"carol"},"created_at":"%s","closed_at":"%s"},
                 {"number":4,"title":"Neuf","user":{"login":"bob"},"created_at":"%s","closed_at":null},
                 {"number":5,"title":"PR","user":{"login":"bob"},"created_at":"%s","closed_at":"%s",
                  "pull_request":{"url":"x","merged_at":"%s"}},
                 {"number":6,"title":"PR2","user":{"login":"carol"},"created_at":"%s","closed_at":null,
                  "pull_request":{"url":"y","merged_at":null}}
                ]""".formatted(ilYa(5), ilYa(10), ilYa(8), ilYa(40), ilYa(3), ilYa(1), ilYa(6), ilYa(4), ilYa(4), ilYa(2))));
        StubServer.programmer(base + "/actions/runs", Stub.succes("""
                {"total_count":3,"workflow_runs":[
                  {"created_at":"%s","status":"completed","conclusion":"success","actor":{"login":"bob"}},
                  {"created_at":"%s","status":"completed","conclusion":"failure","actor":{"login":"carol"}},
                  {"created_at":"%s","status":"in_progress","conclusion":null}]}""".formatted(ilYa(2), ilYa(3), ilYa(0))));
        StubServer.programmer(base + "/releases", Stub.succes("""
                [{"tag_name":"v0.9","published_at":"%s","draft":false,"author":{"login":"bob"}},
                 {"tag_name":"brouillon","published_at":null,"draft":true},
                 {"tag_name":"v0.1","published_at":"%s","draft":false}]""".formatted(ilYa(6), ilYa(200))));
        StubServer.programmer(base + "/milestones", Stub.succes("""
                [{"number":7,"title":"v1.0","state":"open","due_on":"2026-12-01T08:00:00Z","open_issues":3,
                  "closed_issues":27,"creator":{"login":"bob"}},
                 {"number":2,"title":"v0.5","state":"closed","closed_at":"%s","open_issues":0,"closed_issues":4}]
                """.formatted(ilYa(300))));
    }

    /** Projet relié à un dépôt simulé, dont l'activité vient d'être collectée. */
    private UUID projetCollecte() {
        depotGithub("org/app");
        UUID projet = projetGithub("org/app");
        assertEquals(CollecteActivite.Issue.A_JOUR, collecte.collecterProjet(projet, Instant.now()));
        return projet;
    }

    private static String synthese(UUID projet) {
        return "/api/v1/projects/" + projet + "/activite/synthese";
    }

    private UUID projetGithub(String depot) {
        return projets.create(espace, "app", new RepositoryRef("GITHUB", depot, "main", null, null), List.of());
    }

    /** Doublure des forges : la lecture du dépôt « demo/fautif » lève l'erreur donnée, les autres dépôts sont lus. */
    private RepositoryActivity forgesFautives(RuntimeException erreur, AtomicInteger lecturesFautives) {
        RepositoryActivity reel = Substitution.reel(forges);
        ParametresForges forgesFactices = new ParametresForges(Duration.ofSeconds(1), "http://localhost", "http://localhost",
                Optional.empty(), Optional.empty(), List.of(), List.of());
        return new RepositoryActivity(forgesFactices, 1, 0, 1, Clock.systemUTC()) {
            @Override
            public ActiviteDepot lire(RepositoryRef ref, Instant depuis) {
                if ("demo/fautif".equals(ref.repository())) {
                    lecturesFautives.incrementAndGet();
                    throw erreur;
                }
                return reel.lire(ref, depuis);
            }
        };
    }

    /**
     * Projet « demo/fautif » dont la collecte, reportée hier, est échue depuis une heure. L'état REPORTEE_QUOTA se
     * distingue de ECHEC, qu'un échec enregistré écrirait, et de A_JOUR, qu'une collecte réussie écrit.
     */
    private UUID projetFautifEchu(Instant maintenant) {
        UUID fautif = projetGithub("demo/fautif");
        baseDeTest.exec("""
                INSERT INTO activite_collecte(project_id, etat, derniere_mise_a_jour, prochaine_collecte, motif, tentee_le)
                VALUES (?, 'REPORTEE_QUOTA', ?::timestamptz, ?::timestamptz, 'quota de la veille', ?::timestamptz)""",
                fautif, maintenant.minus(2, ChronoUnit.DAYS).toString(), maintenant.minus(1, ChronoUnit.HOURS).toString(),
                maintenant.minus(1, ChronoUnit.DAYS).toString());
        return fautif;
    }

    /** Ligne entière de l'état de collecte du projet : état, dates, motif et échéance. */
    private String ligneCollecte(UUID projet) {
        return baseDeTest.string("SELECT collecte::text FROM activite_collecte collecte WHERE project_id = ?", projet);
    }

    private String etatCollecte(UUID projet) {
        return baseDeTest.string("SELECT etat FROM activite_collecte WHERE project_id = ?", projet);
    }

    /**
     * PIN-11-S1, frontière d'erreur du passage (arc42 §8.5) : une erreur imprévue pour un projet compte un échec, le projet
     * suivant est collecté, le passage planifié relance l'erreur et la ligne de collecte du projet fautif ne change pas.
     */
    @Test
    void pin11S1ErreurImprevuePourUnProjet() {
        Instant maintenant = Instant.now();
        depotGithub("demo/argos");
        UUID fautif = projetFautifEchu(maintenant);
        UUID sain = projets.create(espace, "sain", new RepositoryRef("GITHUB", "demo/argos", "main", null, null), List.of());
        String ligneAvant = ligneCollecte(fautif);
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");
        AtomicInteger lecturesFautives = new AtomicInteger();

        CollecteActivite.Bilan bilan;
        try (Substitution substitution = Substitution.remplacer(collecte, "forges", forgesFautives(imprevue, lecturesFautives))) {
            bilan = collecte.collecter(maintenant);
        }

        assertEquals(1, bilan.aJour(), "le projet sain est collecté");
        assertEquals("A_JOUR", etatCollecte(sain));
        assertEquals(1, bilan.echecs());
        assertEquals(List.of(imprevue), bilan.erreursImprevues());
        assertThrows(IllegalArgumentException.class, bilan::relancerErreurImprevue);
        assertEquals(1, lecturesFautives.get(), "la collecte du projet échu est tentée");
        assertEquals(ligneAvant, ligneCollecte(fautif), "état et échéance inchangés");
    }

    /** PIN-11-S2 : l'erreur passée, le passage suivant, une heure plus tard, collecte le projet resté échu. */
    @Test
    void pin11S2RepriseAuPassageSuivant() {
        Instant maintenant = Instant.now();
        depotGithub("demo/fautif");
        UUID fautif = projetFautifEchu(maintenant);
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");
        try (Substitution substitution = Substitution.remplacer(collecte, "forges", forgesFautives(imprevue, new AtomicInteger()))) {
            assertEquals(1, collecte.collecter(maintenant).echecs());
        }
        assertEquals("REPORTEE_QUOTA", etatCollecte(fautif), "état d'avant le passage en erreur");

        CollecteActivite.Bilan suivant = collecte.collecter(maintenant.plus(1, ChronoUnit.HOURS));

        assertEquals(new CollecteActivite.Bilan(1, 0, 0, List.of()), suivant);
        assertEquals("A_JOUR", etatCollecte(fautif));
    }

    /**
     * PIN-11-S3 : une panne d'accès aux données compte un échec sans erreur à relancer et n'écrit rien pour le projet ;
     * chaque passage suivant le reprend tant que la panne dure. Le projet sain du premier passage est collecté.
     */
    @Test
    void pin11S3PanneDAccesAuxDonnees() {
        Instant maintenant = Instant.now();
        depotGithub("demo/argos");
        UUID fautif = projetFautifEchu(maintenant);
        UUID sain = projets.create(espace, "sain", new RepositoryRef("GITHUB", "demo/argos", "main", null, null), List.of());
        String ligneAvant = ligneCollecte(fautif);
        AtomicInteger lecturesFautives = new AtomicInteger();

        try (Substitution substitution = Substitution.remplacer(collecte, "forges",
                forgesFautives(Pannes.baseInjoignable(), lecturesFautives))) {
            assertEquals(new CollecteActivite.Bilan(1, 0, 1, List.of()), collecte.collecter(maintenant));
            assertEquals("A_JOUR", etatCollecte(sain));
            assertEquals(ligneAvant, ligneCollecte(fautif), "ni état ECHEC ni échéance reportée");
            for (int passage = 1; passage <= 2; passage++) {
                assertEquals(new CollecteActivite.Bilan(0, 0, 1, List.of()),
                        collecte.collecter(maintenant.plus(passage, ChronoUnit.HOURS)), "passage suivant " + passage);
                assertEquals(1 + passage, lecturesFautives.get(), "projet repris au passage suivant " + passage);
                assertEquals(ligneAvant, ligneCollecte(fautif));
            }
        }
    }

    /**
     * AUD-PER-13 : les forges sont collectées chacune sur sa tâche, les projets échus seulement ; au passage suivant,
     * aucun projet n'est échu et aucune forge n'est appelée.
     */
    @Test
    void lesForgesSontCollecteesEnParalleleEtLesProjetsNonEchusSautes() {
        projets.create(espace, "app github", new RepositoryRef("GITHUB", "demo/github", "main", null, null), List.of());
        projets.create(espace, "app gitlab", new RepositoryRef("GITLAB", "groupe/gitlab", "main", null, null), List.of());
        Map<String, String> filsParForge = new ConcurrentHashMap<>();
        ParametresForges forgesFactices = new ParametresForges(Duration.ofSeconds(1), "http://localhost", "http://localhost",
                Optional.empty(), Optional.empty(), List.of(), List.of());
        RepositoryActivity doublure = new RepositoryActivity(forgesFactices, 1, 0, 1, Clock.systemUTC()) {
            @Override
            public ActiviteDepot lire(RepositoryRef ref, Instant depuis) {
                filsParForge.put(ref.provider(), Thread.currentThread().getName());
                return new ActiviteDepot(List.of(), List.of(), List.of(), List.of(), List.of(), true);
            }
        };

        CollecteActivite.Bilan premier;
        CollecteActivite.Bilan second;
        Map<String, String> filsDuPremierPassage;
        try (Substitution substitution = Substitution.remplacer(collecte, "forges", doublure)) {
            premier = collecte.collecter(Instant.now());
            filsDuPremierPassage = Map.copyOf(filsParForge);
            filsParForge.clear();
            second = collecte.collecter(Instant.now());
        }

        assertEquals(2, premier.aJour());
        assertEquals(Set.of("GITHUB", "GITLAB"), filsDuPremierPassage.keySet());
        assertTrue(filsDuPremierPassage.values().stream().allMatch(fil -> fil.equals("argos-collecte-activite")),
                filsDuPremierPassage.toString());
        assertEquals(0, second.aJour(), "aucun projet échu au passage suivant");
        assertTrue(filsParForge.isEmpty(), "aucune forge appelée pour un projet non échu");
    }

    @Test
    void pin01S1ProjetReliéGithubIndicateursSur30Jours() {
        depotGithub("org/app");
        UUID projet = projetGithub("org/app");

        assertEquals(CollecteActivite.Issue.A_JOUR, collecte.collecterProjet(projet, Instant.now()));

        LocalDate aujourdhui = LocalDate.now(PARIS);
        Api.enTantQue("alice").queryParam("jours", 30).when().get("/api/v1/projects/" + projet + "/activite")
                .then().statusCode(200)
                .body("periode.jours", equalTo(30))
                .body("periode.fin", equalTo(aujourdhui.toString()))
                .body("periode.debut", equalTo(aujourdhui.minusDays(29).toString()))
                .body("compteurs.ticketsOuverts", equalTo(3))
                .body("compteurs.ticketsFermes", equalTo(2))
                .body("compteurs.fusionsOuvertes", equalTo(2))
                .body("compteurs.fusionsFusionnees", equalTo(1))
                .body("compteurs.pipelinesReussis", equalTo(1))
                .body("compteurs.pipelinesEchoues", equalTo(1))
                .body("compteurs.pipelinesAutres", equalTo(1))
                .body("compteurs.versionsPubliees", equalTo(1))
                .body("jalons", hasSize(1))
                .body("jalons[0].titre", equalTo("v1.0"))
                .body("jalons[0].etat", equalTo("OUVERT"))
                .body("jalons[0].echeance", equalTo("2026-12-01"))
                .body("fraicheur.etat", equalTo("A_JOUR"))
                .body("fraicheur.complet", equalTo(true))
                .body("fraicheur.derniereMiseAJour", not(nullValue()));
        // Sur 7 jours, seuls les événements de la semaine comptent.
        Api.enTantQue("alice").queryParam("jours", 7).when().get("/api/v1/projects/" + projet + "/activite")
                .then().statusCode(200).body("compteurs.ticketsOuverts", equalTo(2)).body("compteurs.ticketsFermes", equalTo(1))
                .body("compteurs.versionsPubliees", equalTo(1));
        Api.enTantQue("alice").queryParam("jours", 400).when().get("/api/v1/projects/" + projet + "/activite")
                .then().statusCode(400).body("code", equalTo("PERIODE_INVALIDE"));
    }

    /** PIN-01-S2 : un membre d'un autre espace reçoit 404 sans indicateur, refus journalisé ; un membre lit les compteurs. */
    @Test
    void pin01S2AppelantDUnAutreEspace() {
        UUID projet = projetCollecte();
        Api.nouvelEspace("jules", "Équipe voisine");
        UUID jules = Api.compte("jules");

        Api.enTantQue("jules").when().get("/api/v1/projects/" + projet + "/activite").then().statusCode(404)
                .body("$", not(hasKey("compteurs"))).body("$", not(hasKey("jalons")));

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = '" + jules
                + "' AND ressource = 'GET /api/v1/projects/" + projet + "/activite' AND motif = 'NON_MEMBRE'"));
        Api.enTantQue("alice").when().get("/api/v1/projects/" + projet + "/activite").then().statusCode(200)
                .body("compteurs.ticketsOuverts", equalTo(3)).body("jalons", hasSize(1));
    }

    /** PIN-01-S3 : les périodes de 1 et de 397 jours sont acceptées. */
    @Test
    void pin01S3PeriodeAuxBornes() {
        UUID projet = projetCollecte();

        for (int jours : new int[] {1, 397}) {
            Api.enTantQue("alice").queryParam("jours", jours).when().get("/api/v1/projects/" + projet + "/activite")
                    .then().statusCode(200).body("periode.jours", equalTo(jours)).body("$", hasKey("compteurs"));
        }
    }

    /** PIN-01-S4 : les périodes de 0 et de 398 jours sont refusées, sans indicateur. */
    @Test
    void pin01S4PeriodeHorsBornes() {
        UUID projet = projetCollecte();

        for (int jours : new int[] {0, 398}) {
            Api.enTantQue("alice").queryParam("jours", jours).when().get("/api/v1/projects/" + projet + "/activite")
                    .then().statusCode(400).body("code", equalTo("PERIODE_INVALIDE")).body("$", not(hasKey("compteurs")));
        }
    }

    @Test
    void pin02S1EtS2AvancementAvecDenominateurSeulement() {
        depotGithub("org/app");
        UUID avecJalon = projetGithub("org/app");
        collecte.collecterProjet(avecJalon, Instant.now());
        Api.enTantQue("alice").when().get("/api/v1/projects/" + avecJalon + "/activite")
                .then().statusCode(200)
                .body("jalons[0].ticketsFermes", equalTo(27))
                .body("jalons[0].ticketsTotal", equalTo(30))
                .body("jalons[0].avancement.libelle", equalTo("27 sur 30 (90 %)"))
                .body("jalons[0].avancement.pourcentage", equalTo(90));

        StubServer.programmer("/github/repos/org/sans-jalon/issues", Stub.succes("[]"));
        StubServer.programmer("/github/repos/org/sans-jalon/actions/runs", Stub.succes("{\"workflow_runs\":[]}"));
        StubServer.programmer("/github/repos/org/sans-jalon/releases", Stub.succes("[]"));
        StubServer.programmer("/github/repos/org/sans-jalon/milestones", Stub.succes("[]"));
        UUID sansJalon = projetGithub("org/sans-jalon");
        collecte.collecterProjet(sansJalon, Instant.now());
        String corps = Api.enTantQue("alice").when().get("/api/v1/projects/" + sansJalon + "/activite")
                .then().statusCode(200).body("jalons", empty()).extract().asString();
        assertFalse(corps.contains("%") || corps.contains("pourcentage") || corps.contains("avancement"),
                "aucun pourcentage d'avancement sans jalon : " + corps);
    }

    @Test
    void pin03S1AucunIndicateurParPersonne() throws Exception {
        depotGithub("org/app");
        UUID projet = projetGithub("org/app");
        collecte.collecterProjet(projet, Instant.now());

        String corps = Api.enTantQue("alice").queryParam("contributeur", "bob").when().get("/api/v1/projects/" + projet + "/activite")
                .then().statusCode(200).body("compteurs.ticketsOuverts", equalTo(3)).extract().asString();
        assertFalse(corps.contains("bob") || corps.contains("carol"), "aucune identité restituée : " + corps);
        Api.enTantQue("alice").when().get("/api/v1/projects/" + projet + "/activite/contributeurs/bob").then().statusCode(404);

        // Aucune identité enregistrée, et aucune colonne qui pourrait en porter (revue du schéma outillée).
        assertEquals(0, baseDeTest.count("""
                SELECT (SELECT count(*) FROM activite_compteur c WHERE c::text ~* '(bob|carol)')
                     + (SELECT count(*) FROM activite_jalon j WHERE j::text ~* '(bob|carol)')
                     + (SELECT count(*) FROM activite_collecte a WHERE a::text ~* '(bob|carol)')"""));
        assertEquals(0, baseDeTest.count("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_name IN ('activite_compteur', 'activite_jalon', 'activite_collecte')
                  AND column_name ~* ('(auteur|author|user|login|assign|review|contribut|personne|person|mail|compte|account|membre'
                       || '|owner|par$|_by$)')"""));
        assertEquals(20, baseDeTest.count("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_name IN ('activite_compteur', 'activite_jalon', 'activite_collecte')"""),
                "colonnes revues : toute nouvelle colonne impose de revoir ce test");
        Api.enTantQue("alice").queryParam("format", "json").when().get("/q/openapi").then().statusCode(200)
                .body("paths.keySet().findAll { it.contains('/activite') }", hasSize(3))
                .body("paths.'/api/v1/projects/{projectId}/activite/collecte'.keySet()", contains("post"))
                .body("paths.'/api/v1/projects/{projectId}/activite'.get.parameters.name", hasItems("jours"))
                .body("paths.'/api/v1/projects/{projectId}/activite'.get.parameters.name", not(hasItems("contributeur")));
    }

    @Test
    void pin04S1SyntheseMarqueeEtFondeeSurLesIndicateurs() {
        UUID projet = projetCollecte();

        Api.enTantQue("alice").when().get(synthese(projet)).then().statusCode(200)
                .body("etat", equalTo("DISPONIBLE"))
                .body("mention", equalTo("produite par l'IA"))
                .body("texte", containsString("27 sur 30 (90 %)"))
                .body("periode.jours", equalTo(30))
                .body("indicateurs", hasItems("compteurs.ticketsOuverts", "compteurs.ticketsFermes", "jalons"));
        assertEquals(1, syntheseIa.recues().size());
        assertEquals(3, syntheseIa.recues().get(0).compteurs().ticketsOuverts(), "la synthèse reçoit les indicateurs affichés");
    }

    /** Synthèse demandée par alice : 200, état attendu, mention de l'IA et aucun texte. */
    private static void syntheseSansTexte(UUID projet, String etat) {
        Api.enTantQue("alice").when().get(synthese(projet)).then().statusCode(200).body("etat", equalTo(etat))
                .body("mention", equalTo("produite par l'IA")).body("texte", nullValue());
    }

    /** Les indicateurs restent consultables quel que soit l'état de la synthèse. */
    private static void indicateursConsultables(UUID projet) {
        Api.enTantQue("alice").when().get("/api/v1/projects/" + projet + "/activite").then().statusCode(200)
                .body("compteurs.ticketsOuverts", equalTo(3));
    }

    /** PIN-04-S2 : sans collecte réussie, état SANS_DONNEES et aucun appel au modèle. */
    @Test
    void pin04S2AucuneCollecteReussie() {
        UUID projet = projetGithub("org/app");

        syntheseSansTexte(projet, "SANS_DONNEES");

        assertTrue(syntheseIa.recues().isEmpty(), "aucun appel sans donnée collectée");
    }

    /** PIN-04-S3 : un texte qui cite un nombre absent des indicateurs est refusé. */
    @Test
    void pin04S3TexteFondeSurUnChiffreAbsent() {
        UUID projet = projetCollecte();
        syntheseIa.configure(SimulatedSyntheseIa.Mode.CHIFFRE_INVENTE);

        syntheseSansTexte(projet, "REFUSEE");

        assertEquals(1, syntheseIa.recues().size(), "le modèle a rendu le texte refusé");
        indicateursConsultables(projet);
    }

    /** Un texte vide rendu par le modèle vaut refus. */
    @Test
    void syntheseVideRefusee() {
        UUID projet = projetCollecte();
        syntheseIa.configure(SimulatedSyntheseIa.Mode.REFUSED);

        syntheseSansTexte(projet, "REFUSEE");

        indicateursConsultables(projet);
    }

    /** PIN-04-S4 : modèle en erreur, plus lent que le délai, puis absent ; les indicateurs restent consultables. */
    @Test
    void pin04S4ModeleIndisponible() {
        UUID projet = projetCollecte();
        for (SimulatedSyntheseIa.Mode mode : List.of(SimulatedSyntheseIa.Mode.UNAVAILABLE, SimulatedSyntheseIa.Mode.SLOW)) {
            syntheseIa.configure(mode);
            syntheseSansTexte(projet, "INDISPONIBLE");
            assertEquals(1, syntheseIa.recues().size(), "le modèle est appelé : " + mode);
        }

        syntheseIa.configure(SimulatedSyntheseIa.Mode.FIDELE);
        try (Substitution substitution = Substitution.remplacer(syntheses, "syntheseIa",
                modeles.select(NamedLiteral.of("modele-absent")))) {
            syntheseSansTexte(projet, "INDISPONIBLE");
        }
        assertTrue(syntheseIa.recues().isEmpty(), "aucun modèle appelé");
        indicateursConsultables(projet);
    }

    /** PIN-04-S5 : plafond d'appels atteint, aucun appel au modèle. */
    @Test
    void pin04S5PlafondAtteint() {
        UUID projet = projetCollecte();
        syntheseIa.configure(SimulatedSyntheseIa.Mode.BUDGET_EXHAUSTED);

        syntheseSansTexte(projet, "PLAFOND_ATTEINT");

        assertTrue(syntheseIa.recues().isEmpty(), "plafond atteint : aucun appel");
        indicateursConsultables(projet);
    }

    /** PIN-04-S6 : un membre d'un autre espace reçoit 404 sans appel au modèle ; la demande d'un membre l'appelle. */
    @Test
    void pin04S6SyntheseVueDUnAutreEspace() {
        UUID projet = projetCollecte();
        Api.nouvelEspace("jules", "Équipe voisine");

        Api.enTantQue("jules").when().get(synthese(projet)).then().statusCode(404)
                .body("$", not(hasKey("texte"))).body("$", not(hasKey("indicateurs")));

        assertTrue(syntheseIa.recues().isEmpty(), "aucun appel pour un appelant d'un autre espace");
        Api.enTantQue("alice").when().get(synthese(projet)).then().statusCode(200).body("etat", equalTo("DISPONIBLE"));
        assertEquals(1, syntheseIa.recues().size());
    }

    @Test
    void pin05S1QuotaEpuiseCollecteReporteeEtAgeAffiche() {
        depotGithub("org/app");
        UUID projet = projetGithub("org/app");
        UUID autre = projetGithub("org/autre");
        Instant premiere = Instant.now().minus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        assertEquals(CollecteActivite.Issue.A_JOUR, collecte.collecterProjet(projet, premiere));

        Instant reinitialisation = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
        StubServer.reset();
        StubServer.programmer("/github/repos/org/app/issues", new Stub(403, "{\"message\":\"API rate limit exceeded\"}",
                Map.of("x-ratelimit-remaining", "0", "x-ratelimit-reset", String.valueOf(reinitialisation.getEpochSecond()))));

        CollecteActivite.Bilan bilan = collecte.collecter(Instant.now());

        assertEquals(new CollecteActivite.Bilan(0, 2, 0, List.of()), bilan, "le second projet GitHub est reporté sans appel");
        assertEquals(1, StubServer.received("/github/").size(), "aucun appel après le quota épuisé");
        Api.enTantQue("alice").when().get("/api/v1/projects/" + projet + "/activite")
                .then().statusCode(200)
                .body("fraicheur.etat", equalTo("REPORTEE_QUOTA"))
                .body("fraicheur.derniereMiseAJour", equalTo(premiere.toString()))
                .body("fraicheur.prochaineCollecte", equalTo(reinitialisation.toString()))
                .body("fraicheur.motif", containsString("quota"))
                .body("compteurs.ticketsOuverts", equalTo(2));
        Api.enTantQue("alice").when().get("/api/v1/projects/" + autre + "/activite")
                .then().statusCode(200).body("fraicheur.etat", equalTo("REPORTEE_QUOTA"))
                .body("fraicheur.derniereMiseAJour", nullValue());

        // Avant la réinitialisation, rien n'est tenté ; après, la collecte reprend.
        assertEquals(new CollecteActivite.Bilan(0, 0, 0, List.of()), collecte.collecter(reinitialisation.minusSeconds(60)));
        assertEquals(1, StubServer.received("/github/").size());
        depotGithub("org/app");
        StubServer.programmer("/github/repos/org/autre/issues", Stub.succes("[]"));
        StubServer.programmer("/github/repos/org/autre/actions/runs", Stub.succes("{\"workflow_runs\":[]}"));
        StubServer.programmer("/github/repos/org/autre/releases", Stub.succes("[]"));
        StubServer.programmer("/github/repos/org/autre/milestones", Stub.succes("[]"));
        assertEquals(new CollecteActivite.Bilan(2, 0, 0, List.of()), collecte.collecter(reinitialisation.plusSeconds(1)));
        Api.enTantQue("alice").when().get("/api/v1/projects/" + projet + "/activite")
                .then().statusCode(200).body("fraicheur.etat", equalTo("A_JOUR"))
                .body("fraicheur.derniereMiseAJour", equalTo(reinitialisation.plusSeconds(1).toString()));
    }

    @Test
    void echecDeForgeSansJetonDansLeMotifEtCollecteIdempotente() {
        depotGithub("org/app");
        UUID projet = projetGithub("org/app");
        collecte.collecterProjet(projet, Instant.now());
        long lignes = baseDeTest.count("SELECT count(*) FROM activite_compteur WHERE project_id = '" + projet + "'");
        collecte.collecterProjet(projet, Instant.now());
        assertEquals(lignes, baseDeTest.count("SELECT count(*) FROM activite_compteur WHERE project_id = '" + projet + "'"));
        Api.enTantQue("alice").when().get("/api/v1/projects/" + projet + "/activite").then().body("compteurs.ticketsOuverts", equalTo(3));

        StubServer.programmer("/github/repos/org/app/issues", Stub.status(500));
        assertEquals(CollecteActivite.Issue.ECHEC, collecte.collecterProjet(projet, Instant.now()));
        Api.enTantQue("alice").when().get("/api/v1/projects/" + projet + "/activite").then().statusCode(200)
                .body("fraicheur.etat", equalTo("ECHEC")).body("fraicheur.motif", equalTo("HTTP 500 de localhost"))
                .body("compteurs.ticketsOuverts", equalTo(3));
        // Redirection non suivie : le jeton ne part jamais vers un autre hôte.
        StubServer.programmer("/github/repos/org/app/issues", new Stub(302, "", Map.of("Location", "http://ailleurs.example/")));
        assertEquals(CollecteActivite.Issue.ECHEC, collecte.collecterProjet(projet, Instant.now()));
    }

    @Test
    void cloisonnementSousArgosApp() throws Exception {
        depotGithub("org/app");
        UUID projet = projetGithub("org/app");
        collecte.collecterProjet(projet, Instant.now());
        UUID alice = Api.compte("alice");
        UUID jules = Api.compte("jules");

        // Garde-fou en base : sous argos_app, un non-membre ne lit aucune ligne d'activité.
        List<Long> vuParAlice = compterSousArgosApp(alice, projet);
        assertTrue(vuParAlice.get(0) > 0 && vuParAlice.get(1) == 1 && vuParAlice.get(2) == 1, "membre : " + vuParAlice);
        assertEquals(List.of(0L, 0L, 0L), compterSousArgosApp(jules, projet), "non-membre : aucune ligne");
        VueActivite vueJules = queries.activite(projet, jules, 30);
        assertEquals(0, vueJules.compteurs().ticketsOuverts());
        assertTrue(vueJules.jalons().isEmpty());
        assertEquals("JAMAIS_COLLECTE", vueJules.fraicheur().etat());
        assertNull(vueJules.fraicheur().derniereMiseAJour());

        // Par l'API : projet inexistant et appelant sans jeton ; l'appelant d'un autre espace est vu par PIN-01-S2 et PIN-04-S6.
        Api.enTantQue("alice").when().get("/api/v1/projects/" + UUID.randomUUID() + "/activite").then().statusCode(404);
        io.restassured.RestAssured.given().when().get("/api/v1/projects/" + projet + "/activite").then().statusCode(401);
    }

    private List<Long> compterSousArgosApp(UUID compte, UUID projet) {
        return base.executer(new ContexteBase.Contexte(compte, null, null), connexion -> {
            try (Statement instruction = connexion.createStatement(); ResultSet resultat = instruction.executeQuery("""
                    SELECT (SELECT count(*) FROM activite_compteur WHERE project_id = '%1$s'),
                           (SELECT count(*) FROM activite_jalon WHERE project_id = '%1$s'),
                           (SELECT count(*) FROM activite_collecte WHERE project_id = '%1$s'),
                           current_user""".formatted(projet))) {
                resultat.next();
                assertEquals("argos_app", resultat.getString(4), "lecture sous argos_app, jamais sous le super-utilisateur");
                return List.of(resultat.getLong(1), resultat.getLong(2), resultat.getLong(3));
            }
        });
    }

    /** PIN-09-S1 à S4 : borne des 13 mois exactement, jalons, premier jour couvert et purge rejouée. */
    @Test
    void pin09S1AS4HistoriqueConserveTreizeMois() {
        UUID projet = projetGithub("org/app");
        LocalDate aujourdhui = LocalDate.of(2026, 11, 16);
        baseDeTest.exec("""
                INSERT INTO activite_compteur(project_id, jour, type, valeur) VALUES
                  ('%1$s', '2025-10-15', 'TICKET_OUVERT', 4),
                  ('%1$s', '2025-10-16', 'TICKET_OUVERT', 5),
                  ('%1$s', '2026-11-10', 'TICKET_FERME', 2)""".formatted(projet));
        baseDeTest.exec("""
                INSERT INTO activite_jalon(project_id, reference, titre, etat, tickets_fermes, tickets_total, releve_le) VALUES
                  ('%1$s', '1', 'ancien', 'FERME', 1, 1, '2025-09-01T00:00:00Z'),
                  ('%1$s', '2', 'récent', 'OUVERT', 1, 2, '2026-11-15T00:00:00Z')""".formatted(projet));
        baseDeTest.exec("""
                INSERT INTO activite_collecte(project_id, etat, derniere_mise_a_jour, prochaine_collecte, donnees_depuis, tentee_le)
                VALUES ('%s', 'A_JOUR', now(), now(), '2025-09-01', now())""".formatted(projet));

        int supprimees = purge.purger(aujourdhui);

        assertEquals(2, supprimees, "un compteur du 15 octobre 2025 et un jalon relevé en septembre 2025");
        assertEquals("2025-10-16,2026-11-10", baseDeTest.string(
                "SELECT string_agg(jour::text, ',' ORDER BY jour) FROM activite_compteur WHERE project_id = '" + projet + "'"),
                "le 16 octobre 2025 est à 13 mois exactement : conservé");
        assertEquals("récent", baseDeTest.string("SELECT string_agg(titre, ',') FROM activite_jalon WHERE project_id = '" + projet + "'"));
        assertEquals("2025-10-16", baseDeTest.string(
                "SELECT donnees_depuis::text FROM activite_collecte WHERE project_id = '" + projet + "'"));
        assertEquals(0, purge.purger(aujourdhui), "rejouée, la purge ne supprime rien de plus");
    }
}
