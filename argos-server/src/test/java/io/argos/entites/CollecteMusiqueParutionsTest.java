package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.StubServer;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Collecte planifiée des artistes suivis auprès de MusicBrainz, groupes de parutions et éditions (ENT-13, ENT-14) : nouveaux
 * groupes restitués, première collecte enregistrée sans restitution, nouvelles éditions d'un groupe connu restituées selon
 * les options, territoire, rejeu sans doublon et dates corrigées ou absentes. Les réponses sont composées par
 * {@link AppuiCollecteMusique}, servies par le serveur simulé : aucun appel au service réel.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CollecteMusiqueParutionsTest extends AppuiCollecteMusique {

    /**
     * ENT-13 : la première collecte d'un artiste enregistre tout son catalogue sans rien restituer ; un groupe de parutions
     * que MusicBrainz ajoute ensuite est restitué avec son type et sa date. Une date incomplète est complétée au premier jour
     * avec sa précision, une date absente est celle du jour d'observation.
     */
    @Test
    void ent13S1UnNouvelAlbumEstRestitueApresLaPremiereCollecteSansRestitution() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();

        CollecteMusique.Rapport premiere = collecte.collecter();

        assertEquals(1, premiere.entites());
        assertEquals(0, premiere.echecs());
        assertEquals(null, premiere.interruption());
        String artiste = "mb-artiste:" + ARTISTE;
        assertEquals(List.of(
                artiste + " EDITION EDITION " + EDITION_CD + "  US 1991-09-24 JOUR PASSE false",
                artiste + " EDITION EDITION " + EDITION_VINYLE + "  XW 2026-06-01 JOUR ANNONCE false",
                artiste + " EDITION EDITION " + EDITION_CASSETTE + "  FR 1992-11-01 MOIS PASSE false",
                artiste + " PARTICIPATION ALBUM " + ALBUM_INVITE + " INVITE XW 2026-03-20 JOUR ANNONCE false",
                artiste + " PARUTION ALBUM " + ALBUM + "  XW 1991-09-24 JOUR PASSE false",
                artiste + " PARUTION EP " + MINI_ALBUM + "  XW 1992-11-01 MOIS PASSE false",
                artiste + " PARUTION SINGLE " + SINGLE + "  XW 2026-03-01 JOUR ANNONCE false"), lignes());
        OptionsSuivi tout = options(TypeEntite.ARTISTE, List.of("ACTUALITES", "PARUTIONS", "REEDITIONS", "PARTICIPATIONS"),
                List.of("VINYLE"), "FR");
        assertEquals(List.of(), parutionsRestituees(artiste, tout));

        programmerArtisteAvecNouveautes();
        passerAuLendemain();
        collecte.collecter();

        List<ElementEntite> nouveaux = parutionsRestituees(artiste, parDefaut());
        assertEquals(List.of("PARUTION Nouvel Album Factice 2026-04-17 null null null"), resume(nouveaux));
        assertEquals("ALBUM", nouveaux.get(0).parution().genre());
        assertEquals("XW", nouveaux.get(0).pays());
        assertEquals("ANNONCE", nouveaux.get(0).statut());
    }

    /** ENT-13-S2 : seule une édition d'un groupe connu apparaît ; avec les options par défaut, rien n'est restitué. */
    @Test
    void ent13S2UneNouvelleEditionSeuleNeRestitueRien() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerEditions("artist", ARTISTE, avec(editionsConnues(),
                edition(NOUVELLE_EDITION_VINYLE, ALBUM, "2026-05-22", "FR", "12\" Vinyl", "Disques Factices")));
        passerAuLendemain();

        collecte.collecter();

        assertEquals(List.of(), parutionsRestituees("mb-artiste:" + ARTISTE, parDefaut()));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE restitue AND type_evenement = 'EDITION'"));
    }

    /** ENT-14-S1 : avec le format vinyle, la nouvelle édition vinyle d'un album connu est restituée avec son format et son label. */
    @Test
    void ent14S1LeFormatChoisiFaitRestituerLaNouvelleEdition() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        passerAuLendemain();

        collecte.collecter();

        OptionsSuivi vinyle = options(TypeEntite.ARTISTE, null, List.of("VINYLE"), "FR");
        assertEquals(List.of("EDITION Édition 2026-05-22 VINYLE Disques Factices null",
                "PARUTION Nouvel Album Factice 2026-04-17 null null null"),
                resume(parutionsRestituees("mb-artiste:" + ARTISTE, vinyle)));
        OptionsSuivi cassette = options(TypeEntite.ARTISTE, null, List.of("CASSETTE"), "FR");
        assertEquals(List.of("PARUTION Nouvel Album Factice 2026-04-17 null null null"),
                resume(parutionsRestituees("mb-artiste:" + ARTISTE, cassette)));
    }

    /** ENT-14 : « Rééditions » restitue toute nouvelle édition d'un groupe connu, quel que soit son format. */
    @Test
    void ent14LesReeditionsRestituentToutesLesNouvellesEditionsDUnGroupeConnu() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        passerAuLendemain();
        collecte.collecter();

        OptionsSuivi reeditions = options(TypeEntite.ARTISTE, List.of("PARUTIONS", "REEDITIONS"), null, "FR");

        assertEquals(List.of("EDITION Édition 2026-05-22 VINYLE Disques Factices null",
                "PARUTION Nouvel Album Factice 2026-04-17 null null null"),
                resume(parutionsRestituees("mb-artiste:" + ARTISTE, reeditions)),
                "l'édition du nouvel album n'est pas une réédition : le groupe était inconnu au passage qui l'a vue");
    }

    /** Un groupe et ses éditions vus pour la première fois au même passage : seul le groupe est une nouvelle parution. */
    @Test
    void lesEditionsDUnNouveauGroupeNeSontPasDesReeditions() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        passerAuLendemain();

        collecte.collecter();

        assertEquals("false", baseDeTest.string("SELECT restitue::text FROM entite_evenement WHERE reference = ?",
                EDITION_DU_NOUVEL_ALBUM));
        assertEquals("true", baseDeTest.string("SELECT restitue::text FROM entite_evenement WHERE reference = ?",
                NOUVELLE_EDITION_VINYLE));
    }

    /** Le territoire borne les éditions : une édition d'un autre pays n'est pas restituée, une édition mondiale l'est. */
    @Test
    void leTerritoireBorneLesEditionsRestituees() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerEditions("artist", ARTISTE, avec(editionsConnues(),
                edition(NOUVELLE_EDITION_VINYLE, ALBUM, "2026-05-22", "FR", "12\" Vinyl", "Disques Factices"),
                edition(EDITION_BELGE, ALBUM, "2026-05-23", "BE", "12\" Vinyl", "Disques Factices"),
                edition(EDITION_MONDIALE, ALBUM, "2026-05-24", "XW", "Digital Media", null)));
        passerAuLendemain();
        collecte.collecter();

        List<String> pays = parutionsRestituees("mb-artiste:" + ARTISTE,
                options(TypeEntite.ARTISTE, List.of("REEDITIONS"), null, "BE")).stream().map(ElementEntite::pays).sorted()
                .toList();

        assertEquals(List.of("BE", "XW"), pays);
    }

    /** INV-5, INV-6 : rejouer la collecte sans changement n'écrit aucun doublon et ne restitue rien de plus. */
    @Test
    void uneCollecteRejoueeNEcritAucunDoublon() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        collecte.collecter();
        List<String> apres = lignes();

        collecte.collecter();
        collecte.collecter();

        assertEquals(apres, lignes());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE restitue"
                + " AND type_evenement = 'PARUTION'"));
    }

    /** Une date corrigée met à jour l'événement sans nouvelle alerte : la date change, rien n'est restitué en plus. */
    @Test
    void uneDateCorrigeeMetAJourLEvenementSansNouvelleAlerte() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        collecte.collecter();
        programmerGroupes(ARTISTE, avec(groupesConnus(),
                groupe(NOUVEL_ALBUM, "Nouvel Album Factice", "Album", "2026-05-08", ARTISTE)));

        collecte.collecter();

        assertEquals("2026-05-08", baseDeTest.string("SELECT date_sortie::text FROM entite_evenement WHERE reference = ?"
                + " AND type_evenement = 'PARUTION'", NOUVEL_ALBUM));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_evenement_historique"));
        assertEquals(1, parutionsRestituees("mb-artiste:" + ARTISTE, parDefaut()).size());
    }

    /** Une date absente de MusicBrainz reste celle du jour d'observation : les passages suivants ne la déplacent pas. */
    @Test
    void uneDateAbsenteResteCelleDuJourDObservation() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        passerAuLendemain();
        horloge.avancer(Duration.ofDays(30));

        collecte.collecter();

        assertEquals("2026-03-01", baseDeTest.string("SELECT date_sortie::text FROM entite_evenement WHERE reference = ?",
                SINGLE));
    }
}
