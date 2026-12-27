package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import io.argos.ingestion.RetryPolicy;
import io.argos.ingestion.musicbrainz.ClientMusicBrainz;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz;
import io.argos.ingestion.musicbrainz.EtatMusicBrainz;
import io.argos.ingestion.musicbrainz.ParametresMusicBrainz;
import io.argos.observabilite.BilanPassage;
import io.argos.testsupport.ReglagesDeSources;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.Substitution;
import io.quarkus.test.common.QuarkusTestResource;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Collecte planifiée des artistes et des labels suivis auprès de MusicBrainz, crédits, labels et passages (ENT-15 à ENT-17,
 * ENT-20) : participations et crédits avec leur rôle, parutions d'un label sans déduction par un sous-label non daté, une
 * seule lecture par entité quel que soit le nombre d'abonnés, reprise sans perte après un 503, passage borné à une heure et
 * jauge des entités non commencées. Les réponses sont composées par {@link AppuiCollecteMusique}, servies par le serveur
 * simulé : aucun appel au service réel.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CollecteMusiqueCreditsEtPassagesTest extends AppuiCollecteMusique {

    // --- ENT-15 : participations et crédits ---------------------------------------------------------------------------

    /**
     * ENT-15-S1 : un album d'un autre artiste qui crédite le producteur lui est restitué avec le rôle « production », à
     * condition d'avoir coché « Participations et crédits » ; la première collecte n'a rien restitué.
     */
    @Test
    void ent15S1UnCreditDeProductionEstRestituAvecSonRole() {
        suivre("paul", "mb-artiste:" + PRODUCTEUR, "ARTISTE", "Producteur Factice");
        programmerArtisteVide(PRODUCTEUR, "Producteur Factice");
        collecte.collecter();
        OptionsSuivi credits = options(TypeEntite.ARTISTE, List.of("PARTICIPATIONS"), null, "FR");
        assertEquals(List.of(), parutionsRestituees("mb-artiste:" + PRODUCTEUR, credits));

        String production = "e0000000-0000-4000-8000-000000000001";
        String arrangement = "e0000000-0000-4000-8000-000000000002";
        String composition = "e0000000-0000-4000-8000-000000000003";
        String photographie = "e0000000-0000-4000-8000-000000000004";
        programmerCredits(PRODUCTEUR, relation("producer", production), relation("arranger", arrangement),
                relation("composer", composition), relation("photographer", photographie));
        programmerGroupeDeLEdition(production, "f0000000-0000-4000-8000-000000000001");
        programmerGroupeDeLEdition(arrangement, "f0000000-0000-4000-8000-000000000002");
        programmerGroupeDeLEdition(composition, "f0000000-0000-4000-8000-000000000003");
        passerAuLendemain();

        collecte.collecter();

        assertEquals(List.of(
                "PARTICIPATION Album d'un autre 2026-04-10 null null ARRANGEMENT",
                "PARTICIPATION Album d'un autre 2026-04-10 null null COMPOSITION",
                "PARTICIPATION Album d'un autre 2026-04-10 null null PRODUCTION"),
                resume(parutionsRestituees("mb-artiste:" + PRODUCTEUR, credits)));
        assertEquals(List.of(), parutionsRestituees("mb-artiste:" + PRODUCTEUR, parDefaut()),
                "décochées par défaut : rien sans l'option");
        assertEquals(0, StubServer.received(RACINE + "/release/" + photographie).size(),
                "une relation autre que production, composition ou arrangement n'est pas suivie");
    }

    /** Des crédits illisibles ne privent pas l'artiste de ses parutions : elles sont écrites, les crédits sont ignorés. */
    @Test
    void desCreditsIllisiblesNEmpechentPasLEcritureDesParutions() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        StubServer.programmer(adresse("/artist/" + ARTISTE, "inc=release-rels"), Stub.succes("[]"));
        passerAuLendemain();

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals(1, rapport.entites());
        assertEquals(0, rapport.echecs());
        assertEquals(List.of("PARUTION Nouvel Album Factice 2026-04-17 null null null"),
                resume(parutionsRestituees("mb-artiste:" + ARTISTE, parDefaut())));
    }

    /** Un groupe sans titre est écarté de la page : le parcours n'attend pas pour autant une page que la source n'a pas. */
    @Test
    void unePageDontUnElementEstEcarteNeDecalePasLeParcours() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerIdentite("artist", ARTISTE, "Nirvana");
        StubServer.programmer(adresse("/release-group", "artist=" + ARTISTE + "&inc=artist-credits&limit=100&offset=0"),
                Stub.succes("{\"release-group-count\":2,\"release-group-offset\":0,\"release-groups\":["
                        + groupe(ALBUM, "Premier Album Factice", "Album", "1991-09-24", ARTISTE)
                        + ",{\"id\":\"" + SINGLE + "\",\"primary-type\":\"Single\"}]}"));
        programmerEditions("artist", ARTISTE);
        programmerCredits(ARTISTE);

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals(1, rapport.entites());
        assertEquals(0, rapport.echecs());
        assertEquals(1, StubServer.received(RACINE + "/release-group").size(), "une seule page lue");
    }

    /** Une participation en tant qu'invité d'un album qu'un autre artiste signe : restituée avec le rôle « invité ». */
    @Test
    void unAlbumOuLArtisteEstInviteEstUneParticipation() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteVide(ARTISTE, "Nirvana");
        collecte.collecter();
        programmerGroupes(ARTISTE, groupe(ALBUM_INVITE, "Album Invité Factice", "Album", "2026-03-20", AUTRE_ARTISTE, ARTISTE));
        passerAuLendemain();

        collecte.collecter();

        assertEquals(List.of("PARTICIPATION Album Invité Factice 2026-03-20 null null INVITE"), resume(parutionsRestituees(
                "mb-artiste:" + ARTISTE, options(TypeEntite.ARTISTE, List.of("PARTICIPATIONS"), null, "FR"))));
        assertEquals(List.of(), parutionsRestituees("mb-artiste:" + ARTISTE, parDefaut()));
    }

    // --- ENT-16 : labels ----------------------------------------------------------------------------------------------

    private static void programmerSousLabels(String... relations) {
        StubServer.programmer(adresse("/label/" + LABEL, "inc=label-rels"), Stub.succes("{\"id\":\"" + LABEL
                + "\",\"name\":\"Disques Factices\",\"relations\":[" + String.join(",", relations) + "]}"));
    }

    private static String sousLabel(String mbid, String debut, String fin) {
        return "{\"type\":\"label ownership\",\"direction\":\"forward\",\"target-type\":\"label\",\"begin\":"
                + (debut == null ? "null" : "\"" + debut + "\"") + ",\"end\":" + (fin == null ? "null" : "\"" + fin + "\"")
                + ",\"label\":{\"id\":\"" + mbid + "\",\"name\":\"Sous-label\"}}";
    }

    /** Premier passage d'un label dont MusicBrainz ne connaît encore aucune édition, puis lendemain. */
    private void suivreLabelVide() {
        suivre(COMPTE, "mb-label:" + LABEL, "LABEL", "Disques Factices");
        programmerIdentite("label", LABEL, "Disques Factices");
        programmerEditions("label", LABEL);
        programmerSousLabels();
        collecte.collecter();
        passerAuLendemain();
    }

    /**
     * ENT-16 : une parution dont une édition porte le MBID du label suivi est restituée, avec la date de sa première
     * édition ; les éditions d'un groupe vu pour la première fois ne sont pas des rééditions.
     */
    @Test
    void ent16LesParutionsDUnLabelSontCellesDeSesEditions() {
        suivreLabelVide();
        String groupe = "d0000000-0000-4000-8000-000000000001";
        programmerEditions("label", LABEL,
                edition("c0000000-0000-4000-8000-000000000002", groupe, "2026-07-01", "FR", "CD", "Disques Factices"),
                edition("c0000000-0000-4000-8000-000000000001", groupe, "2026-05-15", "FR", "Digital Media",
                        "Disques Factices"));

        collecte.collecter();

        OptionsSuivi avecReeditions = options(TypeEntite.LABEL, List.of("PARUTIONS", "REEDITIONS"), null, "FR");
        assertEquals(List.of("PARUTION Groupe 2026-05-15 null null null"),
                resume(parutionsRestituees("mb-label:" + LABEL, options(TypeEntite.LABEL, null, null, "FR"))));
        assertEquals(List.of("PARUTION Groupe 2026-05-15 null null null"),
                resume(parutionsRestituees("mb-label:" + LABEL, avecReeditions)));
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE type_evenement = 'EDITION'"));
    }

    /**
     * ENT-16-S1 : un sous-label que le label ne possède par aucune relation datée, ou hors de la période de la relation, ne
     * donne aucune parution au label suivi ; une édition datée dans la période est retenue.
     */
    @Test
    void ent16S1UnSousLabelSansRelationDateeNeDonneRien() {
        suivreLabelVide();
        String horsPeriode = "d0000000-0000-4000-8000-000000000002";
        String dansLaPeriode = "d0000000-0000-4000-8000-000000000003";
        String sansDate = "88888888-8888-4888-8888-888888888888";
        programmerSousLabels(sousLabel(SOUS_LABEL, "2005", "2012"), sousLabel(sansDate, null, null));
        programmerEditions("label", SOUS_LABEL,
                edition("c0000000-0000-4000-8000-000000000011", horsPeriode, "2026-06-01", "FR", "CD", "Sous-label"),
                edition("c0000000-0000-4000-8000-000000000012", dansLaPeriode, "2010-06-01", "FR", "CD", "Sous-label"));
        programmerEditions("label", sansDate,
                edition("c0000000-0000-4000-8000-000000000013", "d0000000-0000-4000-8000-000000000004", "2026-06-02", "FR", "CD",
                        "Sous-label"));

        collecte.collecter();

        assertEquals(List.of(dansLaPeriode), baseDeTest.strings(
                "SELECT reference FROM entite_evenement WHERE type_evenement = 'PARUTION' AND entite = ?", "mb-label:" + LABEL));
        assertEquals(0, StubServer.received(RACINE + "/release?label=" + sansDate).size(),
                "un sous-label sans date de relation n'est pas interrogé");
    }

    // --- ENT-26, ENT-17 : une lecture par entité, reprise sans perte ------------------------------------------------------------

    /** ENT-26-S1 : deux abonnés au même artiste, une seule lecture de ses groupes de parutions par passage. */
    @Test
    void ent26S1ArtisteSuiviParDeuxComptesLuUneFois() {
        suivreArtiste(ARTISTE, "Nirvana");
        suivre("paul", "mb-artiste:" + ARTISTE, "ARTISTE", "Nirvana");
        programmerArtisteConnu();

        collecte.collecter();

        assertEquals(1, StubServer.received(RACINE + "/release-group").size());
        assertEquals(1, StubServer.received(RACINE + "/release?").size());
    }

    /** ENT-26-S2 : une entité qu'aucun abonnement ne désigne n'est pas collectée ; une entité du cinéma ne l'est pas non plus. */
    @Test
    void ent26S2EntiteSansAbonnementNonCollectee() {
        entite("mb-artiste:" + ARTISTE, "ARTISTE", "Nirvana");
        suivre(COMPTE, "tmdb-film:348", "FILM", "Alien");
        programmerArtisteConnu();

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals(0, rapport.entites());
        assertEquals(List.of(), StubServer.received(RACINE));
    }

    /**
     * ENT-17-S2 : un 503 passager fait attendre puis reprendre la même requête, sans sauter l'entité ; un 503 qui dure arrête
     * le passage, et le passage suivant collecte d'abord les entités qui n'ont pas été lues.
     */
    @Test
    void ent17S2UneReponse503NeFaitSauterAucuneEntite() {
        for (String artiste : List.of(ARTISTE, AUTRE_ARTISTE, TROISIEME_ARTISTE)) {
            suivreArtiste(artiste, "Artiste " + artiste.charAt(0));
            programmerArtisteVide(artiste, "Artiste " + artiste.charAt(0));
        }
        String groupesDuSecond = adresse("/release-group", "artist=" + AUTRE_ARTISTE + "&inc=artist-credits&limit=100&offset=0");
        StubServer.programmer(groupesDuSecond, SERVICE_LIMITE, AUCUN_GROUPE);

        CollecteMusique.Rapport passager = collecte.collecter();

        assertEquals(3, passager.entites());
        assertEquals(null, passager.interruption());
        assertEquals(3, baseDeTest.count("SELECT count(*) FROM entite WHERE parutions_collectees_le IS NOT NULL"));
        assertEquals(2, StubServer.received(RACINE + "/release-group?artist=" + AUTRE_ARTISTE).size());

        baseDeTest.exec("UPDATE entite SET parutions_collectees_le = NULL WHERE identifiant <> ?", "mb-artiste:" + ARTISTE);
        StubServer.programmer(groupesDuSecond, SERVICE_LIMITE);
        CollecteMusique.Rapport durable = collecte.collecter();

        assertEquals("LIMITEE", durable.interruption());
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM entite WHERE parutions_collectees_le IS NULL"),
                "le passage s'arrête à l'entité limitée : ni elle ni la suivante ne sont collectées");
        StubServer.programmer(groupesDuSecond, AUCUN_GROUPE);

        CollecteMusique.Rapport reprise = collecte.collecter();

        assertEquals(null, reprise.interruption());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite WHERE parutions_collectees_le IS NULL"));
        assertTrue(etat.reponses503() >= 4, "chaque 503 est compté");
    }

    /** Un artiste que MusicBrainz ne connaît pas (404) est un échec isolé : les entités suivantes sont collectées. */
    @Test
    void unArtisteIntrouvableNArretePasLePassage() {
        suivreArtiste(ARTISTE, "Nirvana");
        suivreArtiste(AUTRE_ARTISTE, "Disparu");
        programmerArtisteVide(ARTISTE, "Nirvana");

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals(1, rapport.entites());
        assertEquals(1, rapport.echecs());
        assertEquals(null, rapport.interruption());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite WHERE parutions_collectees_le IS NOT NULL"));
    }

    /** Sans contact configuré pour le User-Agent, aucune requête ne part et le passage le dit. */
    @Test
    void sansContactAucuneRequeteNePart() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        ClientMusicBrainz sansContact = new ClientMusicBrainz(new ParametresMusicBrainz(ReglagesDeSources
                .musicBrainz(StubServer.base() + RACINE, Optional.empty()).avec("intervalle", "PT0.001S").configuration()),
                horloge, sommeil, new RetryPolicy(1, Duration.ofMillis(1), Duration.ofMillis(5), 3), new EtatMusicBrainz(),
                cache, new SimpleMeterRegistry());

        try (Substitution client = Substitution.remplacer(collecte, "client", sansContact)) {
            CollecteMusique.Rapport rapport = collecte.collecter();

            assertEquals(0, rapport.entites());
            assertEquals("CONTACT_ABSENT", rapport.interruption());
        }
        assertEquals(List.of(), StubServer.received(RACINE));
    }

    /** Un identifiant fusionné redirige vers l'artiste courant : la copie locale garde l'identifiant courant et est lue. */
    @Test
    void unIdentifiantFusionneEstRemplaceParLIdentifiantCourant() {
        suivreArtiste(AUTRE_ARTISTE, "Ancien nom");
        StubServer.programmer(adresse("/artist/" + AUTRE_ARTISTE, "inc=aliases"), new Stub(301, "",
                Map.of("Location", StubServer.base() + RACINE + "/artist/" + ARTISTE + "?inc=aliases&fmt=json")));
        programmerArtisteConnu();

        collecte.collecter();

        String ancien = "mb-artiste:" + AUTRE_ARTISTE;
        assertEquals(ARTISTE, baseDeTest.string("SELECT identifiants_externes ->> 'musicbrainz' FROM entite WHERE identifiant = ?",
                ancien));
        assertEquals("Nirvana", baseDeTest.string("SELECT nom FROM entite WHERE identifiant = ?", ancien));
        assertEquals(7, baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE entite = ?", ancien));
    }

    /**
     * Une erreur imprévue sur une entité (ici une défaillance du stock) est comptée en échec et relancée en fin de passage ;
     * les entités suivantes sont collectées (arc42 §8.5, règle 2).
     */
    @Test
    void uneErreurImprevueSurUneEntiteNArretePasLesSuivantes() {
        suivreArtiste(ARTISTE, "Nirvana");
        suivreArtiste(AUTRE_ARTISTE, "Artiste en défaut");
        programmerArtisteConnu();
        programmerArtisteVide(AUTRE_ARTISTE, "Artiste en défaut");
        StockMusique defaillant = new StockMusique() {
            @Override
            void enregistrer(IdentifiantEntite entite, DonneesMusicBrainz.Identite identite, List<Ligne> lignes,
                    Instant instant) {
                if (entite.texte().equals("mb-artiste:" + AUTRE_ARTISTE)) {
                    throw new IllegalStateException("défaillance de test");
                }
                reel.enregistrer(entite, identite, lignes, instant);
            }
        };

        try (Substitution stock = Substitution.remplacer(collecte, "stock", defaillant)) {
            BilanPassage<CollecteMusique.Rapport> bilan = collecte.collecterAvecBilan();

            assertEquals(1, bilan.resultats().get(0).echecs());
            assertEquals(1, bilan.resultats().get(0).entites());
            assertEquals(1, bilan.erreursImprevues().size());
            assertTrue(baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE entite = ?", "mb-artiste:" + ARTISTE) > 0);
            assertThrows(IllegalStateException.class, collecte::collecter);
        }
    }

    /** ENT-17-S1 côté collecte : un passage de 120 artistes lit chacun une fois, à la file. */
    @Test
    void ent17S1CentVingtArtistesSontLusUneFoisChacun() {
        List<String> artistes = IntStream.rangeClosed(1, 120)
                .mapToObj(numero -> String.format("%08d-1111-4111-8111-111111111111", numero)).toList();
        for (String artiste : artistes) {
            suivreArtiste(artiste, "Artiste");
            programmerArtisteVide(artiste, "Artiste");
        }

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals(120, rapport.entites());
        assertEquals(120, StubServer.received(RACINE + "/release-group").size());
        assertEquals(120, StubServer.received(RACINE + "/release?").size());
    }

    // --- ENT-20 : durée maximale d'un passage -------------------------------------------------------------------------

    /** Jauge du retard de collecte : entités suivies que le dernier passage n'a pas commencées. */
    private double restantes() {
        return registre.get("argos.musicbrainz.collecte.restantes").gauge().value();
    }

    /**
     * Stock réel qui note l'ordre des entités enregistrées et avance l'horloge, pour chacune, de la durée donnée : la collecte
     * simulée d'une entité « dure » ce temps.
     */
    private StockMusique stockQuiDure(List<String> ordre, Map<String, Duration> durees) {
        return new StockMusique() {
            @Override
            void enregistrer(IdentifiantEntite entite, DonneesMusicBrainz.Identite identite, List<Ligne> lignes,
                    Instant instant) {
                horloge.avancer(durees.getOrDefault(entite.texte(), Duration.ZERO));
                ordre.add(entite.texte());
                reel.enregistrer(entite, identite, lignes, instant);
            }
        };
    }

    private void suivreTroisArtistesVides() {
        for (String artiste : List.of(ARTISTE, AUTRE_ARTISTE, TROISIEME_ARTISTE)) {
            suivreArtiste(artiste, "Artiste " + artiste.charAt(0));
            programmerArtisteVide(artiste, "Artiste " + artiste.charAt(0));
        }
    }

    /**
     * ENT-20-S1 : une heure s'est écoulée à la fin de la collecte du premier artiste ; les deux autres ne sont pas commencés,
     * aucune requête ne les concerne, le rapport dit l'arrêt pour durée maximale et la jauge vaut 2. ENT-20-S2 : le passage
     * suivant, sans atteindre son échéance, les collecte avant le premier, et la jauge revient à 0.
     */
    @Test
    void ent20S1S2UnPassageArreteALEcheanceEstReprisAuPassageSuivant() {
        suivreTroisArtistesVides();
        List<String> ordre = new ArrayList<>();

        CollecteMusique.Rapport arrete;
        try (Substitution stock = Substitution.remplacer(collecte, "stock",
                stockQuiDure(ordre, Map.of("mb-artiste:" + ARTISTE, Duration.ofHours(1))))) {
            arrete = collecte.collecter();
        }

        assertEquals(1, arrete.entites());
        assertEquals("DUREE_MAX_PASSAGE", arrete.interruption());
        assertEquals(2, arrete.restantes());
        assertEquals(2.0, restantes());
        assertEquals(List.of("mb-artiste:" + ARTISTE), ordre);
        for (String restant : List.of(AUTRE_ARTISTE, TROISIEME_ARTISTE)) {
            assertEquals(List.of(), StubServer.received(RACINE + "/artist/" + restant), "aucune requête pour " + restant);
            assertEquals(List.of(), StubServer.received(RACINE + "/release-group?artist=" + restant));
        }

        ordre.clear();
        passerAuLendemain();
        CollecteMusique.Rapport reprise;
        try (Substitution stock = Substitution.remplacer(collecte, "stock", stockQuiDure(ordre, Map.of()))) {
            reprise = collecte.collecter();
        }

        assertEquals(List.of("mb-artiste:" + AUTRE_ARTISTE, "mb-artiste:" + TROISIEME_ARTISTE, "mb-artiste:" + ARTISTE), ordre,
                "les entités restantes passent avant celle lue au passage précédent");
        assertEquals(null, reprise.interruption());
        assertEquals(0, reprise.restantes());
        assertEquals(0.0, restantes());
    }

    /**
     * ENT-20-S3 : un label commencé 59 minutes après le début du passage, dont la collecte dure 3 minutes, va au bout et est
     * enregistré ; le label suivant n'est pas commencé.
     */
    @Test
    void ent20S3UneEntiteCommenceeAvantLEcheanceVaAuBout() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteVide(ARTISTE, "Nirvana");
        suivre(COMPTE, "mb-label:" + LABEL, "LABEL", "Disques Factices");
        programmerIdentite("label", LABEL, "Disques Factices");
        programmerEditions("label", LABEL);
        programmerSousLabels();
        suivre(COMPTE, "mb-label:" + SECOND_LABEL, "LABEL", "Second Label");
        List<String> ordre = new ArrayList<>();

        CollecteMusique.Rapport rapport;
        try (Substitution stock = Substitution.remplacer(collecte, "stock", stockQuiDure(ordre,
                Map.of("mb-artiste:" + ARTISTE, Duration.ofMinutes(59), "mb-label:" + LABEL, Duration.ofMinutes(3))))) {
            rapport = collecte.collecter();
        }

        assertEquals(List.of("mb-artiste:" + ARTISTE, "mb-label:" + LABEL), ordre);
        assertEquals(2, rapport.entites());
        assertEquals("DUREE_MAX_PASSAGE", rapport.interruption());
        assertEquals(1, rapport.restantes());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite WHERE identifiant = ? AND parutions_collectees_le IS NOT NULL",
                "mb-label:" + LABEL));
        assertEquals(List.of(), StubServer.received(RACINE + "/label/" + SECOND_LABEL));
        assertEquals(List.of(), StubServer.received(RACINE + "/release?label=" + SECOND_LABEL));
    }

    /** ENT-20-S4 : un passage qui se termine avant son échéance collecte tout, sans interruption, et la jauge vaut 0. */
    @Test
    void ent20S4UnPassageSansEcheanceAtteinteVaAuBout() {
        for (String artiste : List.of(ARTISTE, AUTRE_ARTISTE)) {
            suivreArtiste(artiste, "Artiste " + artiste.charAt(0));
            programmerArtisteVide(artiste, "Artiste " + artiste.charAt(0));
        }
        List<String> ordre = new ArrayList<>();

        CollecteMusique.Rapport rapport;
        try (Substitution stock = Substitution.remplacer(collecte, "stock",
                stockQuiDure(ordre, Map.of("mb-artiste:" + ARTISTE, Duration.ofMinutes(59))))) {
            rapport = collecte.collecter();
        }

        assertEquals(2, rapport.entites());
        assertEquals(null, rapport.interruption());
        assertEquals(0, rapport.restantes());
        assertEquals(0.0, restantes());
    }

    /** RS-6 : après un arrêt sur limite de débit, la jauge compte les entités que le passage n'a pas commencées. */
    @Test
    void laJaugeCompteLesEntitesNonCommenceesApresUneLimiteDeDebit() {
        suivreTroisArtistesVides();
        StubServer.programmer(adresse("/release-group", "artist=" + AUTRE_ARTISTE + "&inc=artist-credits&limit=100&offset=0"),
                SERVICE_LIMITE);

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals("LIMITEE", rapport.interruption());
        assertEquals(1, rapport.entites());
        assertEquals(1, rapport.restantes(), "l'artiste limité est commencé, seul le troisième ne l'est pas");
        assertEquals(1.0, restantes());
    }
}
