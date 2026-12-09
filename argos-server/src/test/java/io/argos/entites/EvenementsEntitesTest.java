package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Lecture des événements et des articles d'entités selon des options de suivi (ABO-11-S1) : « Sorties » retient les sorties en
 * salle du territoire (ENT-05-S2, S3) et les crédits d'une personne se filtrent par fonction (ENT-07-S1).
 */
@QuarkusTest
class EvenementsEntitesTest {

    private static final IdentifiantEntite FILM = IdentifiantEntite.analyser("tmdb-film:348").orElseThrow();
    private static final IdentifiantEntite SERIE = IdentifiantEntite.analyser("tmdb-serie:1399").orElseThrow();

    @Inject
    TestDb baseDeTest;

    @Inject
    EvenementsEntites evenements;

    @Inject
    RegistreEntites registre;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        for (String[] entite : List.of(new String[] {"tmdb-film:348", "tmdb-film", "FILM", "Alien"},
                new String[] {"tmdb-serie:1399", "tmdb-serie", "SERIE", "Game of Thrones"})) {
            baseDeTest.exec("INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le) VALUES (?, ?, ?, ?, now())",
                    (Object[]) entite);
        }
    }

    private UUID evenement(String entite, String pays, String type, String date, String statut) {
        UUID id = UUID.randomUUID();
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                VALUES (?, ?, ?, ?, ?::date, ?, now())
                """, id, entite, pays, type, date, statut);
        return id;
    }

    private static OptionsSuivi options(Set<FamilleEvenement> familles, String territoire) {
        return new OptionsSuivi(familles, territoire, EnumSet.noneOf(FonctionPersonne.class),
                EnumSet.noneOf(FormatEdition.class));
    }

    /** Une liste d'entités se lit en un appel : les événements du territoire, par date puis identifiant. */
    @Test
    void lesEvenementsDuTerritoireDeToutesLesEntitesSontLusParDate() {
        UUID serie = evenement("tmdb-serie:1399", "FR", "TELEVISION", "2026-01-10", "PASSE");
        UUID salle = evenement("tmdb-film:348", "FR", "SALLE", "2026-03-12", "ANNONCE");
        evenement("tmdb-film:348", "US", "SALLE", "2026-03-12", "ANNONCE");

        List<ElementEntite> lus = evenements.lire(List.of(FILM, SERIE), options(EnumSet.of(FamilleEvenement.SORTIES), "FR"));

        assertEquals(List.of(serie, salle), lus.stream().map(ElementEntite::id).toList());
        assertEquals("Game of Thrones", lus.get(0).nom());
        assertEquals(java.time.LocalDate.of(2026, 3, 12), lus.get(1).date());
    }

    @Test
    void sansLeTypeSortiesAucunEvenementNEstLu() {
        evenement("tmdb-film:348", "FR", "SALLE", "2026-03-12", "ANNONCE");

        assertTrue(evenements.lire(List.of(FILM), options(EnumSet.of(FamilleEvenement.ACTUALITES), "FR")).isEmpty());
    }

    @Test
    void uneListeVideNeLitRien() {
        assertTrue(evenements.lire(List.of(), options(EnumSet.allOf(FamilleEvenement.class), "FR")).isEmpty());
    }

    /** Au plus {@value EvenementsEntites#LIMITE} éléments de chaque nature sont lus. */
    @Test
    void lesLecturesSontBornees() {
        List<IdentifiantEntite> films = new java.util.ArrayList<>();
        for (int rang = 0; rang < EvenementsEntites.LIMITE + 5; rang++) {
            String identifiant = "tmdb-film:" + (1000 + rang);
            baseDeTest.exec("INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le) VALUES (?, 'tmdb-film', 'FILM', ?, now())",
                    identifiant, "Film " + rang);
            evenement(identifiant, "FR", "SALLE", "2026-03-12", "ANNONCE");
            films.add(IdentifiantEntite.analyser(identifiant).orElseThrow());
        }

        assertEquals(EvenementsEntites.LIMITE, evenements.lire(films, options(EnumSet.of(FamilleEvenement.SORTIES), "FR")).size());
    }

    /**
     * La borne ne coupe pas les sorties à venir : une œuvre qui compte plus de sorties passées que la borne garde sa sortie
     * à venir, et les sorties passées gardées sont les plus récentes. Le résultat reste trié par date.
     */
    @Test
    void laBorneGardeLesSortiesAVenirEtLesPlusRecentesDesPassees() {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                SELECT 'tmdb-film:' || (5000 + n), 'tmdb-film', 'FILM', 'Film ' || n, now() FROM generate_series(1, 151) n
                """);
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                SELECT gen_random_uuid(), 'tmdb-film:' || (5000 + n), 'FR', 'SALLE',
                       CASE WHEN n = 151 THEN date '2027-05-01' ELSE date '2000-01-01' + n END,
                       CASE WHEN n = 151 THEN 'ANNONCE' ELSE 'PASSE' END, now()
                FROM generate_series(1, 151) n
                """);
        List<IdentifiantEntite> films = new java.util.ArrayList<>();
        for (int rang = 1; rang <= 151; rang++) {
            films.add(IdentifiantEntite.analyser("tmdb-film:" + (5000 + rang)).orElseThrow());
        }

        List<ElementEntite> lus = evenements.lire(films, options(EnumSet.of(FamilleEvenement.SORTIES), "FR"));

        assertEquals(EvenementsEntites.LIMITE, lus.size());
        assertEquals(java.time.LocalDate.of(2027, 5, 1), lus.get(lus.size() - 1).date());
        assertEquals(java.time.LocalDate.of(2000, 1, 1).plusDays(150), lus.get(lus.size() - 2).date());
        assertEquals(java.time.LocalDate.of(2000, 1, 1).plusDays(52), lus.get(0).date());
        assertEquals(lus.stream().map(ElementEntite::date).sorted().toList(), lus.stream().map(ElementEntite::date).toList());
    }

    /** ENT-05-S2 : seule une sortie numérique en France est collectée, aucune sortie en salle n'est restituée. */
    @Test
    void ent05S2UneSortieNumeriqueNEstPasUneSortieEnSalle() {
        evenement("tmdb-film:348", "FR", "NUMERIQUE", "2026-06-01", "ANNONCE");
        evenement("tmdb-film:348", "FR", "PHYSIQUE", "2026-07-01", "ANNONCE");
        evenement("tmdb-film:348", "FR", "TELEVISION", "2026-09-01", "ANNONCE");
        evenement("tmdb-film:348", "FR", "PREMIERE", "2026-03-01", "ANNONCE");

        assertTrue(evenements.lire(List.of(FILM), options(EnumSet.of(FamilleEvenement.SORTIES), "FR")).isEmpty());
    }

    /** ENT-05-S3 : « Sorties » retient les sorties en salle limitée et en salle du territoire choisi, pas celles des États-Unis. */
    @Test
    void ent05S3LesSortiesEnSalleDuTerritoire() {
        UUID limitee = evenement("tmdb-film:348", "FR", "SALLE_LIMITEE", "2026-03-05", "ANNONCE");
        UUID salle = evenement("tmdb-film:348", "FR", "SALLE", "2026-03-12", "ANNONCE");
        evenement("tmdb-film:348", "US", "SALLE", "2026-03-12", "ANNONCE");

        List<ElementEntite> lus = evenements.lire(List.of(FILM), options(EnumSet.of(FamilleEvenement.SORTIES), "FR"));

        assertEquals(List.of(limitee, salle), lus.stream().map(ElementEntite::id).toList());
    }

    private void personneAvecDeuxCredits() {
        baseDeTest.exec("INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le) VALUES "
                + "('tmdb-personne:303', 'tmdb-personne', 'PERSONNE', 'Une actrice-réalisatrice', now()), "
                + "('tmdb-film:11', 'tmdb-film', 'FILM', 'Le nouveau rôle', now()), "
                + "('tmdb-film:12', 'tmdb-film', 'FILM', 'La nouvelle réalisation', now())");
        baseDeTest.exec("INSERT INTO entite_lien (parent, enfant, fonction, observe_le) VALUES "
                + "('tmdb-personne:303', 'tmdb-film:11', 'INTERPRETATION', now()), "
                + "('tmdb-personne:303', 'tmdb-film:12', 'REALISATION', now())");
        evenement("tmdb-film:11", "FR", "SALLE", "2026-05-01", "ANNONCE");
        evenement("tmdb-film:12", "FR", "SALLE", "2026-06-01", "ANNONCE");
    }

    private List<String> sortiesDeLaPersonne(Set<FonctionPersonne> fonctions) {
        OptionsSuivi options = new OptionsSuivi(EnumSet.of(FamilleEvenement.SORTIES), "FR", fonctions,
                EnumSet.noneOf(FormatEdition.class));
        IdentifiantEntite personne = IdentifiantEntite.analyser("tmdb-personne:303").orElseThrow();
        return evenements.lire(registre.deplier(personne, fonctions), options).stream().map(ElementEntite::nom).toList();
    }

    /** ENT-07-S1 : avec la seule fonction « réalisation », seule la réalisation est restituée. */
    @Test
    void ent07S1RealisationsSeules() {
        personneAvecDeuxCredits();

        assertEquals(List.of("La nouvelle réalisation"), sortiesDeLaPersonne(EnumSet.of(FonctionPersonne.REALISATION)));
    }

    /** ENT-07 : toutes les fonctions cochées par défaut restituent le rôle et la réalisation ; aucune autre fonction, rien. */
    @Test
    void toutesLesFonctionsRestituentToutesLesOeuvres() {
        personneAvecDeuxCredits();

        assertEquals(List.of("Le nouveau rôle", "La nouvelle réalisation"),
                sortiesDeLaPersonne(EnumSet.allOf(FonctionPersonne.class)));
        assertEquals(List.of(), sortiesDeLaPersonne(EnumSet.of(FonctionPersonne.COMPOSITION)));
    }

    private void disponibilite(String entite, String pays, int fournisseur, String offre, String plateforme, String repere) {
        baseDeTest.exec("""
                INSERT INTO entite_disponibilite (id, entite, pays, fournisseur, offre, plateforme, lien, repere_le, vu_le)
                VALUES (?, ?, ?, ?, ?, ?, 'https://www.themoviedb.org/movie/348/watch?locale=FR', ?::timestamptz, now())
                """, UUID.randomUUID(), entite, pays, fournisseur, offre, plateforme, repere);
    }

    /** ENT-06 : les disponibilités du territoire se lisent avec les sorties, avec la plateforme, l'offre et la date repérée. */
    @Test
    void ent06LesDisponibilitesDuTerritoireSeLisentAvecLesSorties() {
        disponibilite("tmdb-film:348", "FR", 8, "FLATRATE", "Plateforme Factice", "2026-12-03T09:00:00Z");
        disponibilite("tmdb-film:348", "US", 8, "FLATRATE", "Plateforme Factice", "2026-12-03T09:00:00Z");

        List<ElementEntite> lus = evenements.lire(List.of(FILM), options(EnumSet.of(FamilleEvenement.SORTIES), "FR"));

        assertEquals(1, lus.size());
        ElementEntite disponibilite = lus.get(0);
        assertEquals(ElementEntite.Type.DISPONIBILITE, disponibilite.type());
        assertEquals("Alien", disponibilite.nom());
        assertEquals("FR", disponibilite.pays());
        assertEquals("FLATRATE", disponibilite.statut());
        assertEquals(java.time.LocalDate.of(2026, 12, 3), disponibilite.date());
        assertEquals(new ElementEntite.Complement("Plateforme Factice", "https://www.themoviedb.org/movie/348/watch?locale=FR"),
                disponibilite.complement());
        assertTrue(evenements.lire(List.of(FILM), options(EnumSet.of(FamilleEvenement.ACTUALITES), "FR")).isEmpty());
    }

    /** Tâche 3.5 : une bande-annonce se lit avec la famille « bandes-annonces », en lien externe, quel que soit le territoire. */
    @Test
    void lesBandesAnnoncesSeLisentAvecLeurFamille() {
        baseDeTest.exec("""
                INSERT INTO entite_video (id, entite, site, cle, nom, lien, publie_le, observe_le)
                VALUES (?, 'tmdb-film:348', 'YouTube', 'AbC_123-xyz', 'Bande-annonce officielle',
                        'https://www.youtube.com/watch?v=AbC_123-xyz', '2026-01-10T15:00:03Z', now())
                """, UUID.randomUUID());

        List<ElementEntite> lues = evenements.lire(List.of(FILM), options(EnumSet.of(FamilleEvenement.BANDES_ANNONCES), "US"));

        assertEquals(1, lues.size());
        assertEquals(ElementEntite.Type.BANDE_ANNONCE, lues.get(0).type());
        assertEquals(new ElementEntite.Complement("Bande-annonce officielle", "https://www.youtube.com/watch?v=AbC_123-xyz"),
                lues.get(0).complement());
        assertEquals(java.time.Instant.parse("2026-01-10T15:00:03Z"), lues.get(0).instant());
        assertTrue(evenements.lire(List.of(FILM), options(EnumSet.of(FamilleEvenement.SORTIES), "US")).isEmpty());
    }

    // --- Parutions musicales (ENT-13 à ENT-15) ---

    private static final IdentifiantEntite ARTISTE = IdentifiantEntite.analyser(
            "mb-artiste:11111111-1111-4111-8111-111111111111").orElseThrow();
    private static final String MBID_PARUTION = "a0000000-0000-4000-8000-0000000000";

    private int numero;

    private UUID parution(String nature, String pays, String genre, String format, String role, boolean restituee) {
        UUID id = UUID.randomUUID();
        numero++;
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES (?, 'mb-artiste', 'ARTISTE', 'Nirvana', now()) ON CONFLICT (identifiant) DO NOTHING
                """, ARTISTE.texte());
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le, type_evenement,
                                              reference, titre, format, role, restitue)
                VALUES (?, ?, ?, ?, '2026-05-01', 'PASSE', now(), ?, ?, ?, ?, ?, ?)
                """, id, ARTISTE.texte(), pays, genre, nature, MBID_PARUTION + String.format("%02d", numero),
                "Titre " + numero, format, role, restituee);
        return id;
    }

    private List<UUID> lues(Set<FamilleEvenement> familles, Set<FormatEdition> formats, String territoire) {
        OptionsSuivi options = new OptionsSuivi(familles, territoire, EnumSet.noneOf(FonctionPersonne.class), formats);
        return evenements.lire(List.of(ARTISTE), options).stream()
                .filter(element -> element.type() == ElementEntite.Type.PARUTION).map(ElementEntite::id).toList();
    }

    private static Set<FormatEdition> aucunFormat() {
        return EnumSet.noneOf(FormatEdition.class);
    }

    /** Chaque nature de parution se lit avec son option ; une parution non restituée (première collecte) n'est jamais lue. */
    @Test
    void chaqueNatureDeParutionSeLitAvecSonOption() {
        UUID album = parution("PARUTION", "XW", "ALBUM", null, "", true);
        UUID invite = parution("PARTICIPATION", "XW", "ALBUM", null, "INVITE", true);
        UUID reedition = parution("EDITION", "FR", "EDITION", "CD", "", true);
        parution("PARUTION", "XW", "SINGLE", null, "", false);

        assertEquals(List.of(), lues(EnumSet.of(FamilleEvenement.ACTUALITES), aucunFormat(), "FR"));
        assertEquals(List.of(album), lues(EnumSet.of(FamilleEvenement.PARUTIONS), aucunFormat(), "FR"));
        assertEquals(List.of(invite), lues(EnumSet.of(FamilleEvenement.PARTICIPATIONS), aucunFormat(), "FR"));
        assertEquals(List.of(reedition), lues(EnumSet.of(FamilleEvenement.REEDITIONS), aucunFormat(), "FR"));
    }

    /** ENT-14 : un format coché restitue les nouvelles éditions de ce format seulement, sans cocher « Rééditions ». */
    @Test
    void unFormatChoisiNeRestitueQueLesEditionsDeCeFormat() {
        UUID vinyle = parution("EDITION", "FR", "EDITION", "VINYLE", "", true);
        parution("EDITION", "FR", "EDITION", "CD", "", true);

        assertEquals(List.of(vinyle), lues(EnumSet.of(FamilleEvenement.ACTUALITES), EnumSet.of(FormatEdition.VINYLE), "FR"));
    }

    /** Une édition se restitue pour le territoire choisi ou pour le monde ; une parution ne dépend pas du territoire. */
    @Test
    void leTerritoireBorneLesEditionsSeulement() {
        UUID francaise = parution("EDITION", "FR", "EDITION", "CD", "", true);
        UUID mondiale = parution("EDITION", "XW", "EDITION", "CD", "", true);
        parution("EDITION", "US", "EDITION", "CD", "", true);
        parution("EDITION", "XE", "EDITION", "CD", "", true);
        UUID album = parution("PARUTION", "XW", "ALBUM", null, "", true);

        List<UUID> editions = lues(EnumSet.of(FamilleEvenement.REEDITIONS), aucunFormat(), "FR");

        assertEquals(2, editions.size());
        assertTrue(editions.containsAll(List.of(francaise, mondiale)));
        assertEquals(List.of(album), lues(EnumSet.of(FamilleEvenement.PARUTIONS), aucunFormat(), "BE"));
    }

    /** Une parution se lit avec son détail ; un rôle absent est lu comme absent. */
    @Test
    void uneParutionEstRestitueeAvecSonDetail() {
        parution("PARUTION", "XW", "EP", null, "", true);

        ElementEntite lue = evenements.lire(List.of(ARTISTE), options(EnumSet.of(FamilleEvenement.PARUTIONS), "FR")).get(0);

        assertEquals(ElementEntite.Type.PARUTION, lue.type());
        assertEquals("Nirvana", lue.nom());
        assertEquals(new ElementEntite.Parution(ElementEntite.Parution.Nature.PARUTION, "Titre 1", "EP", null, null, null,
                "JOUR"), lue.parution());
        assertEquals(java.time.LocalDate.of(2026, 5, 1), lue.date());
    }

    /** Les sorties du cinéma ne lisent jamais une parution musicale, ni l'inverse. */
    @Test
    void lesSortiesDuCinemaEtLesParutionsNeSeMelentPas() {
        parution("PARUTION", "FR", "ALBUM", null, "", true);
        evenement("tmdb-film:348", "FR", "SALLE", "2026-03-12", "ANNONCE");

        assertEquals(1, evenements.lire(List.of(FILM, ARTISTE), options(EnumSet.of(FamilleEvenement.SORTIES), "FR")).size());
        assertEquals(1, evenements.lire(List.of(FILM, ARTISTE), options(EnumSet.of(FamilleEvenement.PARUTIONS), "FR")).size());
    }
}
