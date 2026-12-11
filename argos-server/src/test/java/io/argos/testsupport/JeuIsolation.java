package io.argos.testsupport;

import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.scm.RepositoryRef;
import io.restassured.http.ContentType;

/**
 * Jeu d'objets réels des preuves d'isolation entre espaces (ACC-04, MCP-04) : un espace E (hugo administrateur,
 * jules et lina lecteurs, ines contributrice et experte), un espace F administré par karim, un objet de chaque sorte
 * dans E et des objets personnels de jules. Les libellés des objets contiennent {@value #MARQUE} : une réponse qui
 * le porte restitue une donnée du jeu. {@link #recreer()} remet les données à neuf et rend les valeurs substituées
 * aux repères {@code ${nom}} des matrices.
 */
@ApplicationScoped
public class JeuIsolation {

    /** Marque présente dans chaque libellé d'objet du jeu. */
    public static final String MARQUE = "confidentiel";

    private static final String PAQUET = "pkg:maven/org.exemple/isolation";
    private static final String AVIS = "GHSA-ISOL";
    private static final String PRODUIT = "produit-isolation";
    private static final String DOMAINE = "carriere";
    private static final String ATOM = "application/atom+xml";
    private static final String SUFFIXE_ESPACES = " de l'isolation";
    private static final String FLUX_ESPACE = "/isolation/flux-espace.atom";
    private static final String FLUX_PERSONNEL = "/isolation/flux-personnel.atom";
    private static final String FLUX_NOUVEAU = "/isolation/flux-nouveau.atom";
    private static final String TICKET = "/github/repos/argos/app/issues/42";
    private static final Pattern REPERE = Pattern.compile("\\$\\{(\\w+)}");

    @Inject
    TestDb baseDeTest;

    @Inject
    ProjectDirectory projets;

    @Inject
    InventoryService inventaires;

    @Inject
    SourceSynchronizer synchronisation;

    @Inject
    PassageCorrelation passageCorrelation;

    @Inject
    ReglementaireFixtures reglementaire;

    @Inject
    Asynchrone asynchrone;

    private Acteurs acteurs;

    /** Espaces du jeu et comptes qui en portent les objets. */
    private record Acteurs(UUID espaceE, UUID espaceF, UUID hugo, UUID jules, UUID ines, UUID lina, UUID frank) {
    }

    /** Remplace chaque repère {@code ${nom}} par sa valeur ; un repère sans valeur est une erreur de la matrice. */
    public static String substituer(String texte, Map<String, String> objets) {
        Matcher reperes = REPERE.matcher(texte);
        StringBuilder resultat = new StringBuilder();
        while (reperes.find()) {
            String valeur = objets.get(reperes.group(1));
            if (valeur == null) {
                throw new IllegalArgumentException("repère inconnu du jeu d'isolation : " + reperes.group());
            }
            reperes.appendReplacement(resultat, Matcher.quoteReplacement(valeur));
        }
        reperes.appendTail(resultat);
        return resultat.toString();
    }

    /** Remet les données et les appartenances à neuf, puis recrée tous les objets. */
    public Map<String, String> recreer() {
        preparerLesActeurs();
        baseDeTest.reset();
        retablirLesAppartenances();
        Map<String, String> objets = new LinkedHashMap<>();
        objets.put("espaceE", acteurs.espaceE().toString());
        objets.put("espaceF", acteurs.espaceF().toString());
        objets.put("compteMembre", acteurs.lina().toString());
        objets.put("compteContributeur", acteurs.ines().toString());
        objets.put("paquet", PAQUET);
        objets.put("domaine", DOMAINE);
        objets.put("dateRevue", LocalDate.now().plusMonths(6).toString());
        creerLeProjetEtSonImpact(objets);
        creerLaVeillePersonnelleEtDEquipe(objets);
        creerLaVeilleWeb(objets);
        creerLeReferentiel(objets);
        creerLesFiches(objets);
        objets.put("invitation", Api.inviter("hugo", acteurs.espaceE().toString(), "frank@argos.test", "LECTEUR"));
        asynchrone.attendre();
        return objets;
    }

    /**
     * Retire les données, les espaces et les appartenances du jeu : les comptes de test sont partagés par toutes les
     * classes de test, dont certaines supposent un compte sans espace.
     */
    public void retirer() {
        baseDeTest.reset();
        String espacesDuJeu = " WHERE espace_id = ANY (SELECT id FROM espace WHERE nom LIKE ?)";
        String motif = "%" + SUFFIXE_ESPACES;
        baseDeTest.exec("DELETE FROM invitation" + espacesDuJeu, motif);
        baseDeTest.exec("DELETE FROM appartenance" + espacesDuJeu, motif);
        baseDeTest.exec("DELETE FROM espace WHERE nom LIKE ?", motif);
        acteurs = null;
    }

    private void preparerLesActeurs() {
        if (acteurs != null) {
            return;
        }
        Api.compte("alice");
        UUID espaceE = Api.nouvelEspace("hugo", "Espace E " + MARQUE + SUFFIXE_ESPACES);
        UUID espaceF = Api.nouvelEspace("karim", "Espace F" + SUFFIXE_ESPACES);
        for (String membre : List.of("jules", "ines", "lina")) {
            Api.ajouterMembre("hugo", espaceE.toString(), membre, "LECTEUR");
        }
        acteurs = new Acteurs(espaceE, espaceF, Api.compte("hugo"), Api.compte("jules"), Api.compte("ines"),
                Api.compte("lina"), Api.compte("frank"));
    }

    /** Les appels témoins changent ou retirent des appartenances : elles sont rétablies avant chaque recréation. */
    private void retablirLesAppartenances() {
        UUID espace = acteurs.espaceE();
        baseDeTest.exec("DELETE FROM invitation WHERE espace_id = ?", espace);
        baseDeTest.exec("DELETE FROM appartenance WHERE espace_id = ? AND compte_id = ?", espace, acteurs.frank());
        Map<UUID, String> roles = Map.of(acteurs.hugo(), "ADMINISTRATEUR", acteurs.jules(), "LECTEUR",
                acteurs.ines(), "CONTRIBUTEUR", acteurs.lina(), "LECTEUR");
        roles.forEach((compte, role) -> baseDeTest.exec("""
                INSERT INTO appartenance (espace_id, compte_id, role) VALUES (?, ?, ?)
                ON CONFLICT (espace_id, compte_id) DO UPDATE SET role = EXCLUDED.role
                """, espace, compte, role));
    }

    private void creerLeProjetEtSonImpact(Map<String, String> objets) {
        UUID projet = projets.create(acteurs.espaceE(), "Pluton " + MARQUE, null, null);
        UUID projetF = projets.create(acteurs.espaceF(), "Projet de F", null, null);
        UUID depot = projets.ajouterDepot(projet,
                new RepositoryRef("GITHUB", "argos/depot-" + MARQUE, "main", null, null), null).id();
        String sbom = Fixtures.cyclonedx("1.6", Instant.now().minus(1, ChronoUnit.DAYS).toString(),
                List.<String[]>of(new String[] {"c0", PAQUET + "@1.2.0"}), List.of("c0"));
        inventaires.importSbom(projet, sbom.getBytes(StandardCharsets.UTF_8), "ci");
        String modifie = "2026-11-10T00:00:00Z";
        Fixtures.stubOsv(AVIS, modifie,
                Fixtures.osv(AVIS, modifie, "Maven", "org.exemple:isolation", PAQUET, "0", "1.3.0"));
        synchronisation.synchronize("OSV");
        passageCorrelation.executer();
        asynchrone.attendre();
        UUID signal = baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", AVIS);
        objets.put("projet", projet.toString());
        objets.put("projetF", projetF.toString());
        objets.put("depot", depot.toString());
        objets.put("signal", signal.toString());
        objets.put("version", baseDeTest.uuid("SELECT id FROM signal_version WHERE signal_id = ?", signal).toString());
        objets.put("impact", baseDeTest.uuid("SELECT id FROM project_impact WHERE project_id = ?", projet).toString());
    }

    private void creerLaVeillePersonnelleEtDEquipe(Map<String, String> objets) {
        objets.put("vue", creer("jules", "/api/v1/vues", Map.of("nom", "Vue " + MARQUE,
                "criteres", Map.of("projets", List.of(objets.get("projet"))))));
        List<Map<String, String>> filtres = List.of(Map.of("type", "PACKAGE", "value", PAQUET));
        objets.put("abonnementPerso", creer("jules", "/api/v1/subscriptions", Map.of("scope", "PERSONAL",
                "filters", filtres, "channel", "DESKTOP", "frequency", "IMMEDIATE", "mandatory", false)));
        objets.put("abonnementEquipe", creer("hugo", "/api/v1/subscriptions", Map.of("scope", "TEAM",
                "teamWorkspaceId", objets.get("espaceE"), "filters", filtres, "channel", "EMAIL", "frequency", "DAILY",
                "mandatory", false)));
        objets.put("alerte", alerte(objets));
    }

    /** Alerte DESKTOP en attente de jules, qui cite le projet de E. */
    private String alerte(Map<String, String> objets) {
        UUID alerte = UUID.randomUUID();
        String contenu = """
                {"elements":[{"signalId":"%s","titre":"Faille %s","gravite":"HIGH","sources":[],
                 "projets":[{"id":"%s","nom":"Pluton %s","niveau":"EXACT"}]}],
                 "resumeIa":null,"etatResumeIa":"SANS_OBJET"}
                """.formatted(objets.get("signal"), MARQUE, objets.get("projet"), MARQUE);
        baseDeTest.exec("""
                INSERT INTO alerte (id, nature, compte_id, canal, signal_id, titre, contenu, etat_resume_ia, etat, cree_le)
                VALUES (?, 'IMMEDIATE', ?, 'DESKTOP', ?, ?, ?::jsonb, 'SANS_OBJET', 'EN_ATTENTE', now())
                """, alerte, acteurs.jules(), UUID.fromString(objets.get("signal")), "Alerte " + MARQUE, contenu);
        return alerte.toString();
    }

    private void creerLaVeilleWeb(Map<String, String> objets) {
        servirFlux(FLUX_ESPACE, "Actualité " + MARQUE + " d'espace");
        servirFlux(FLUX_PERSONNEL, "Actualité " + MARQUE + " personnelle");
        servirFlux(FLUX_NOUVEAU, "Actualité d'un flux ajouté");
        objets.put("adresseFluxNouveau", StubServer.base() + FLUX_NOUVEAU);
        objets.put("sourceEspace", creer("hugo", "/api/v1/veille-web/sources", Map.of("portee", "ESPACE",
                "espaceId", objets.get("espaceE"), "type", "FLUX", "adresse", StubServer.base() + FLUX_ESPACE,
                "libelle", "Source " + MARQUE + " d'espace")));
        objets.put("sourcePerso", creer("jules", "/api/v1/veille-web/sources", Map.of("portee", "PERSONNELLE",
                "type", "FLUX", "adresse", StubServer.base() + FLUX_PERSONNEL, "libelle", "Source " + MARQUE)));
        objets.put("actualiteEspace",
                baseDeTest.uuid("SELECT id FROM actualite WHERE espace_id = ?", acteurs.espaceE()).toString());
        objets.put("actualitePerso",
                baseDeTest.uuid("SELECT id FROM actualite WHERE proprietaire_id = ?", acteurs.jules()).toString());
        creerLaSourceDuCatalogue(objets);
    }

    /**
     * Source éditoriale du sujet {@code quarkus} (portée CATALOGUE, SUJ-12), gérée par aucun compte, et son actualité,
     * lisible du seul compte qui suit ce sujet : jules.
     */
    private void creerLaSourceDuCatalogue(Map<String, String> objets) {
        UUID source = UUID.randomUUID();
        UUID actualite = UUID.randomUUID();
        baseDeTest.exec("""
                INSERT INTO source_web (id, portee, type, adresse, libelle, cle_catalogue, sujets, prochaine_collecte_le)
                VALUES (?, 'CATALOGUE', 'FLUX', 'https://flux-catalogue.test/feed.xml', ?, 'flux-isolation', '{quarkus}',
                        now() + interval '1 day')
                """, source, "Source " + MARQUE + " du catalogue");
        baseDeTest.exec("""
                INSERT INTO actualite (id, empreinte, type, titre, texte, publie_le, recu_le)
                VALUES (?, md5(?::text), 'ARTICLE', ?, 'Texte', now(), now())
                """, actualite, actualite.toString(), "Actualité " + MARQUE + " du catalogue");
        baseDeTest.exec("INSERT INTO actualite_source (actualite_id, source_id, recu_le) VALUES (?, ?, now())",
                actualite, source);
        Api.enTantQue("jules").when().post("/api/v1/sujets/quarkus/suivi").then().statusCode(201);
        objets.put("sourceCatalogue", source.toString());
        objets.put("actualiteCatalogue", actualite.toString());
    }

    private void creerLeReferentiel(Map<String, String> objets) {
        LocalDate finSupport = LocalDate.now().plusDays(60);
        baseDeTest.exec("INSERT INTO cycle_vie_produit (produit, etat, derniere_synchro_le) VALUES (?, 'A_JOUR', now())",
                PRODUIT);
        baseDeTest.exec("INSERT INTO cycle_vie (produit, cycle, fin_support_le, en_fin_support) VALUES (?, '1.2', ?, false)",
                PRODUIT, Date.valueOf(finSupport));
        objets.put("finSupport", finSupport.toString());
        Api.enTantQue("hugo").contentType(ContentType.JSON)
                .body(Map.of("cle", PAQUET, "statut", "ADOPT", "versionRecommandee", "1.3.0", "responsable",
                        "Équipe " + MARQUE, "justification", "Justification " + MARQUE, "dateRevue",
                        objets.get("dateRevue"), "produitCycleVie", PRODUIT))
                .when().put("/api/v1/radar/espaces/" + objets.get("espaceE") + "/standards")
                .then().statusCode(200);
        UUID suggestion = UUID.randomUUID();
        baseDeTest.exec("""
                INSERT INTO standard_suggestion (id, espace_id, cle, statut, version_recommandee, justification, origine,
                    cree_le)
                VALUES (?, ?, ?, 'ADOPT', '1.4.0', ?, 'IA', now())
                """, suggestion, acteurs.espaceE(), PAQUET, "Suggestion " + MARQUE);
        objets.put("suggestion", suggestion.toString());
    }

    private void creerLesFiches(Map<String, String> objets) {
        reglementaire.domaine(acteurs.espaceE(), DOMAINE, "Domaine " + MARQUE, acteurs.hugo());
        reglementaire.expert(acteurs.espaceE(), DOMAINE, acteurs.ines());
        objets.put("ficheEnAttente", fiche("JORFTEXT000099500001", "EN_ATTENTE_VALIDATION").toString());
        objets.put("ficheValidee", fiche("JORFTEXT000099500002", "VALIDEE").toString());
        UUID ficheImpact = fiche("JORFTEXT000099500003", "VALIDEE");
        baseDeTest.exec("UPDATE fiche_reglementaire SET etat_suivi = 'IMPACT_PRODUIT' WHERE id = ?", ficheImpact);
        objets.put("ficheImpact", ficheImpact.toString());
        StubServer.programmer(TICKET, StubServer.Stub.succes("{\"number\": 42, \"state\": \"open\"}"));
    }

    private UUID fiche(String identifiant, String etatValidation) {
        UUID texte = reglementaire.texte(identifiant, "Décret " + MARQUE, LocalDate.now(), LocalDate.now().plusDays(30));
        return reglementaire.fiche(texte, acteurs.espaceE(), DOMAINE, etatValidation, "Résumé " + MARQUE, acteurs.ines());
    }

    private static void servirFlux(String chemin, String titre) {
        String flux = """
                <?xml version="1.0" encoding="utf-8"?>
                <feed xmlns="http://www.w3.org/2005/Atom"><title>%s</title><id>urn:%s</id>
                <updated>2026-11-15T10:00:00Z</updated>
                <entry><title>%s</title><id>urn:entree:%s</id><link href="https://blog.exemple.test%s"/>
                <updated>2026-11-15T09:00:00Z</updated><content type="text">%s</content></entry></feed>
                """.formatted(titre, chemin, titre, chemin, chemin, titre);
        StubServer.programmer(chemin, new StubServer.Stub(200, flux, Map.of("Content-Type", ATOM)));
    }

    private static String creer(String utilisateur, String chemin, Map<String, Object> corps) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(corps).when().post(chemin)
                .then().statusCode(201).extract().path("id");
    }
}
