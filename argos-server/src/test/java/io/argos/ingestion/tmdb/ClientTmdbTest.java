package io.argos.ingestion.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.tmdb.DonneesTmdb.Credit;
import io.argos.ingestion.tmdb.DonneesTmdb.Offre;
import io.argos.ingestion.tmdb.DonneesTmdb.Oeuvre;
import io.argos.ingestion.tmdb.DonneesTmdb.OeuvreLiee;
import io.argos.ingestion.tmdb.DonneesTmdb.Resultat;
import io.argos.ingestion.tmdb.DonneesTmdb.Sortie;
import io.argos.ingestion.tmdb.DonneesTmdb.Video;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.ReglagesDeSources;
import io.argos.testsupport.ServeurHttpSimule;
import io.argos.testsupport.ServeurHttpSimule.Stub;

/**
 * Client de l'API TMDB v3 (ENT-02, ENT-05, ENT-06, ENT-07, ENT-10) face à des réponses factices servies par un serveur
 * simulé : aucune API réelle n'est contactée. La clé d'API est un secret : elle ne figure ni dans un message d'erreur ni
 * dans le journal.
 */
class ClientTmdbTest {

    private static final String CLE = "cle-secrete-de-test-0123456789";
    private static final Duration DELAI = Duration.ofSeconds(5);
    private static final long TAILLE_MAX = 1_048_576;
    private static final int DEBIT = 100;
    private static final Instant DEPART = Instant.parse("2026-12-09T10:00:00Z");

    private ServeurHttpSimule serveur;
    private HorlogeReglable horloge;
    private EtatTmdb etat;

    @BeforeEach
    void demarrer() {
        serveur = ServeurHttpSimule.demarrer();
        horloge = new HorlogeReglable(DEPART, ZoneOffset.UTC);
        etat = new EtatTmdb();
    }

    @AfterEach
    void arreter() {
        serveur.close();
    }

    private ClientTmdb client() {
        return client(Optional.of(CLE), DELAI, TAILLE_MAX, DEBIT);
    }

    private ClientTmdb client(Optional<String> cle, Duration delai, long tailleMax, int debit) {
        return new ClientTmdb(ReglagesDeSources.tmdb(serveur.base() + "/3", cle).avec("delai", delai)
                .avec("taille-max-octets", tailleMax).avec("debit-par-seconde", debit).configuration(), horloge, etat);
    }

    private static String fixture(String nom) {
        try {
            return Files.readString(Path.of("src/test/resources/fixtures/tmdb", nom), StandardCharsets.UTF_8);
        } catch (IOException illisible) {
            throw new IllegalStateException("fixture " + nom, illisible);
        }
    }

    private void programmer(String chemin, String fixture) {
        serveur.programmer("/3" + chemin, Stub.succes(fixture(fixture)));
    }

    /** ENT-02 : la recherche multiple rend films, séries et personnes, avec un indice de désambiguïsation. */
    @Test
    void laRechercheMultipleRendFilmsSeriesEtPersonnes() {
        programmer("/search/multi", "recherche-multi.json");

        List<Resultat> resultats = client().chercher("Factice");

        assertEquals(List.of(
                new Resultat(TypeTmdb.FILM, 9101, "Le Film Factice", "2026 · The Fake Film"),
                new Resultat(TypeTmdb.SERIE, 9201, "La Série Factice", "2025 · The Fake Series"),
                new Resultat(TypeTmdb.PERSONNE, 9301, "Alex Factice", "Acting · Le Film Factice"),
                new Resultat(TypeTmdb.FILM, 9103, "Film sans date", "")), resultats);
    }

    /** La clé passe par l'en-tête {@code Authorization}, jamais par l'adresse ; le texte cherché est encodé. */
    @Test
    void laCleSeTransmetParEnTeteEtLeTexteEstEncode() {
        programmer("/search/multi", "recherche-multi.json");
        String texte = "Alien & co ? é";

        client().chercher(texte);

        ServeurHttpSimule.Received recue = serveur.received("/3/search/multi").get(0);
        assertEquals(List.of("Bearer " + CLE), recue.headers().get("Authorization"));
        assertFalse(recue.pathAndQuery().contains(CLE));
        assertTrue(recue.pathAndQuery().contains("query=" + URLEncoder.encode(texte, StandardCharsets.UTF_8)),
                recue.pathAndQuery());
        assertTrue(recue.pathAndQuery().contains("language=fr-FR"));
        assertTrue(recue.pathAndQuery().contains("include_adult=false"));
    }

    /** Les détails d'un film arrivent en une requête : sorties par pays et type, collection, sociétés. */
    @Test
    void lesDetailsDUnFilmDonnentLesSortiesParPaysEtParType() {
        programmer("/movie/9101", "film-9101.json");

        Oeuvre film = client().oeuvre(TypeTmdb.FILM, 9101);

        assertEquals("Le Film Factice", film.titre());
        assertEquals(new DonneesTmdb.Lien(9401, "Saga factice"), film.collection());
        assertEquals(List.of(new DonneesTmdb.Lien(9501, "Studio Factice"), new DonneesTmdb.Lien(9502, "Autre Studio Factice")),
                film.societes());
        assertEquals(List.of(
                new Sortie("FR", 2, LocalDate.of(2026, 3, 5)),
                new Sortie("FR", 3, LocalDate.of(2026, 3, 12)),
                new Sortie("FR", 4, LocalDate.of(2026, 6, 1)),
                new Sortie("US", 3, LocalDate.of(2026, 3, 12))), film.sorties());
        assertEquals(1, serveur.received("/3/movie/9101").size());
        String requete = serveur.received("/3/movie/9101").get(0).pathAndQuery();
        assertTrue(requete.contains("append_to_response=" + URLEncoder.encode("release_dates,videos,watch/providers",
                StandardCharsets.UTF_8)), requete);
    }

    /** ENT-06 : les offres de visionnage par pays, avec le lien de TMDB seulement s'il est de son domaine. */
    @Test
    void lesOffresDeVisionnageSontLuesParPays() {
        programmer("/movie/9101", "film-9101.json");

        List<Offre> offres = client().oeuvre(TypeTmdb.FILM, 9101).offres();

        String page = "https://www.themoviedb.org/movie/9101/watch?locale=FR";
        assertEquals(List.of(
                new Offre("FR", 8, "Plateforme Factice", "FLATRATE", page),
                new Offre("FR", 4, "Avec publicité Factice", "ADS", page),
                new Offre("FR", 2, "Location Factice", "RENT", page),
                new Offre("FR", 2, "Location Factice", "BUY", page),
                new Offre("US", 8, "Plateforme Factice", "FLATRATE", null)), offres);
    }

    /** Tâche 3.5 : seules les bandes-annonces et teasers de YouTube et Vimeo, au lien construit par Argos. */
    @Test
    void lesBandesAnnoncesSontDesLiensConstruitsParArgos() {
        programmer("/movie/9101", "film-9101.json");

        List<Video> videos = client().oeuvre(TypeTmdb.FILM, 9101).videos();

        assertEquals(2, videos.size());
        assertEquals("https://www.youtube.com/watch?v=AbC_123-xyz", videos.get(0).lien());
        assertEquals("Bande-annonce officielle", videos.get(0).nom());
        assertEquals(Instant.parse("2026-01-10T15:00:03Z"), videos.get(0).publieLe());
        assertEquals("https://vimeo.com/123456789", videos.get(1).lien());
        assertEquals("Vimeo", videos.get(1).site());
    }

    /** Une série est datée par sa première diffusion, dans chacun de ses pays d'origine. */
    @Test
    void uneSerieEstDateeParSaPremiereDiffusionDansSesPaysDOrigine() {
        programmer("/tv/9201", "serie-9201.json");

        Oeuvre serie = client().oeuvre(TypeTmdb.SERIE, 9201);

        assertEquals("La Série Factice", serie.titre());
        assertEquals(List.of(new Sortie("FR", 6, LocalDate.of(2025, 9, 1)), new Sortie("US", 6, LocalDate.of(2025, 9, 1))),
                serie.sorties());
        assertEquals(1, serie.videos().size());
        assertEquals(1, serie.offres().size());
        assertNull(serie.collection());
    }

    /** ENT-07 : les crédits combinés portent la fonction de la personne dans l'œuvre. */
    @Test
    void lesCreditsCombinesPortentLaFonction() {
        programmer("/person/9301/combined_credits", "credits-9301.json");

        List<Credit> credits = client().credits(9301);

        assertEquals(List.of(
                new Credit(TypeTmdb.FILM, 9101, "Le Film Factice", FonctionTmdb.INTERPRETATION),
                new Credit(TypeTmdb.SERIE, 9201, "La Série Factice", FonctionTmdb.INTERPRETATION),
                new Credit(TypeTmdb.FILM, 9101, "Le Film Factice", FonctionTmdb.DOUBLAGE),
                new Credit(TypeTmdb.FILM, 9102, "Autre Film Factice", FonctionTmdb.REALISATION),
                new Credit(TypeTmdb.FILM, 9102, "Autre Film Factice", FonctionTmdb.SCENARIO),
                new Credit(TypeTmdb.FILM, 9103, "Film Musical Factice", FonctionTmdb.COMPOSITION)), credits);
    }

    /** Les œuvres d'une collection se lisent par sa fiche, celles d'une société par la découverte. */
    @Test
    void lesOeuvresDUneCollectionOuDUneSocieteSontLues() {
        programmer("/collection/9401", "collection-9401.json");
        programmer("/discover/movie", "decouverte-societe-9501.json");

        assertEquals(List.of(new OeuvreLiee(TypeTmdb.FILM, 9101, "Le Film Factice"),
                new OeuvreLiee(TypeTmdb.FILM, 9105, "Le Film Factice 2")),
                client().oeuvresLiees(TypeTmdb.COLLECTION, 9401));
        assertEquals(List.of(new OeuvreLiee(TypeTmdb.FILM, 9101, "Le Film Factice"),
                new OeuvreLiee(TypeTmdb.FILM, 9106, "Film du studio factice")),
                client().oeuvresLiees(TypeTmdb.SOCIETE, 9501));
        assertTrue(serveur.received("/3/discover/movie").get(0).pathAndQuery().contains("with_companies=9501"));
    }

    /** Le nom et les autres noms d'une entité servent à la copie locale (ENT-01). */
    @Test
    void leNomEtLesAutresNomsSontLus() {
        programmer("/person/9301", "personne-9301.json");
        programmer("/company/9501", "societe-9501.json");

        DonneesTmdb.Nom personne = client().nom(TypeTmdb.PERSONNE, 9301);

        assertEquals("Alex Factice", personne.nom());
        assertEquals(List.of("Alexandre Factice", "A. Factice"), personne.alias());
        assertEquals(new DonneesTmdb.Nom("Studio Factice", List.of()), client().nom(TypeTmdb.SOCIETE, 9501));
    }

    /** Un champ mal formé est ignoré, jamais toute la réponse ; les textes sont bornés et nettoyés. */
    @Test
    void lesTextesSontNettoyesEtBornes() {
        String longNom = "N".repeat(500);
        serveur.programmer("/3/search/multi", Stub.succes("{\"results\":[{\"media_type\":\"person\",\"id\":1,\"name\":\"A\\u0007"
                + "lex\\n<script>x</script>\",\"known_for_department\":\"" + longNom + "\"}]}"));

        List<Resultat> resultats = client().chercher("alex");

        assertEquals(1, resultats.size());
        assertEquals("Alex <script>x</script>", resultats.get(0).nom());
        assertTrue(resultats.get(0).indice().length() <= DonneesTmdb.TEXTE_MAX);
    }

    /** Les caractères de format Unicode (inversion du sens d'écriture, espace de largeur nulle) sont retirés des textes. */
    @Test
    void lesCaracteresDeFormatUnicodeSontRetires() {
        serveur.programmer("/3/search/multi", Stub.succes("{\"results\":[{\"media_type\":\"person\",\"id\":1,"
                + "\"name\":\"Al\\u202Eex\\u200B Fac\\u2066tice\"}]}"));

        assertEquals("Alex Factice", client().chercher("alex").get(0).nom());
    }

    /** Un film à large diffusion garde tous ses pays : aucun plafond global ne retire les derniers de la réponse. */
    @Test
    void lesPaysDUnFilmALargeDiffusionSontTousGardes() {
        List<String> sorties = new java.util.ArrayList<>();
        StringBuilder offres = new StringBuilder();
        for (char premiere = 'A'; premiere <= 'Z'; premiere++) {
            for (char seconde = 'A'; seconde <= 'J'; seconde++) {
                String pays = "" + premiere + seconde;
                sorties.add("{\"iso_3166_1\":\"" + pays + "\",\"release_dates\":[{\"type\":3,\"release_date\":"
                        + "\"2026-03-12T00:00:00.000Z\"},{\"type\":4,\"release_date\":\"2026-06-01T00:00:00.000Z\"}]}");
                offres.append(offres.length() == 0 ? "" : ",").append("\"").append(pays).append("\":{\"flatrate\":[");
                for (int fournisseur = 1; fournisseur <= 12; fournisseur++) {
                    offres.append(fournisseur == 1 ? "" : ",").append("{\"provider_id\":").append(fournisseur)
                            .append(",\"provider_name\":\"P").append(fournisseur).append("\"}");
                }
                offres.append("]}");
            }
        }
        serveur.programmer("/3/movie/9101", Stub.succes("{\"title\":\"Le Film Factice\",\"release_dates\":{\"results\":["
                + String.join(",", sorties) + "]},\"watch/providers\":{\"results\":{" + offres + "}}}"));

        Oeuvre film = client().oeuvre(TypeTmdb.FILM, 9101);

        assertEquals(520, film.sorties().size());
        assertEquals(3120, film.offres().size());
        assertTrue(film.sorties().stream().anyMatch(sortie -> sortie.pays().equals("ZJ")));
        assertTrue(film.offres().stream().anyMatch(offre -> offre.pays().equals("ZJ")));
    }

    /** Deux dates pour un même pays et type : la plus ancienne est retenue, quel que soit l'ordre de la réponse. */
    @Test
    void uneSortieDeMemeClePrendLaDatePlusAncienneQuelQueSoitLOrdre() {
        String tot = "{\"type\":3,\"release_date\":\"2026-03-12T00:00:00.000Z\"}";
        String tard = "{\"type\":3,\"release_date\":\"2026-09-30T00:00:00.000Z\"}";
        for (String ordre : List.of(tot + "," + tard, tard + "," + tot)) {
            serveur.programmer("/3/movie/9101", Stub.succes("{\"title\":\"Le Film Factice\",\"release_dates\":{\"results\":"
                    + "[{\"iso_3166_1\":\"FR\",\"release_dates\":[" + ordre + "]}]}}"));

            assertEquals(List.of(new Sortie("FR", 3, LocalDate.of(2026, 3, 12))),
                    client().oeuvre(TypeTmdb.FILM, 9101).sorties(), ordre);
        }
    }

    /** Un bloc absent de la réponse n'est pas un bloc vide : l'œuvre n'annonce alors rien sur ce bloc (valeur nulle). */
    @Test
    void unBlocAbsentNEstPasUnBlocVide() {
        serveur.programmer("/3/movie/9101", Stub.succes("{\"title\":\"Le Film Factice\"}"));
        Oeuvre sansBloc = client().oeuvre(TypeTmdb.FILM, 9101);
        assertNull(sansBloc.sorties());
        assertNull(sansBloc.offres());
        assertNull(sansBloc.videos());

        serveur.programmer("/3/movie/9101", Stub.succes("{\"title\":\"Le Film Factice\",\"release_dates\":{\"results\":[]},"
                + "\"videos\":{\"results\":[]},\"watch/providers\":{\"results\":{}}}"));
        Oeuvre videsExplicites = client().oeuvre(TypeTmdb.FILM, 9101);
        assertEquals(List.of(), videsExplicites.sorties());
        assertEquals(List.of(), videsExplicites.offres());
        assertEquals(List.of(), videsExplicites.videos());
    }

    /** Des crédits sans liste d'acteurs ni d'équipe ne sont pas une réponse exploitable : ils n'effaceraient que des liens. */
    @Test
    void desCreditsSansListeSontRefuses() {
        serveur.programmer("/3/person/9301/combined_credits", Stub.succes("{\"id\":9301}"));

        assertEquals(ErreurTmdb.Motif.REPONSE_INVALIDE,
                assertThrows(ErreurTmdb.class, () -> client().credits(9301)).motif());
    }

    /** L'équipe n'est pas écartée par une longue liste d'acteurs : chaque liste a son propre plafond. */
    @Test
    void lEquipeEstLueMemeAvecBeaucoupDActeurs() {
        StringBuilder acteurs = new StringBuilder();
        for (int rang = 1; rang <= 1100; rang++) {
            acteurs.append(rang == 1 ? "" : ",").append("{\"media_type\":\"movie\",\"id\":").append(rang)
                    .append(",\"title\":\"F").append(rang).append("\",\"character\":\"X\"}");
        }
        serveur.programmer("/3/person/9301/combined_credits", Stub.succes("{\"cast\":[" + acteurs + "],\"crew\":["
                + "{\"media_type\":\"movie\",\"id\":5000,\"title\":\"Réalisé\",\"job\":\"Director\"}]}"));

        List<DonneesTmdb.Credit> credits = client().credits(9301);

        assertTrue(credits.stream().anyMatch(credit -> credit.fonction() == FonctionTmdb.REALISATION));
    }

    /** Une réponse illisible compte comme un échec pour la santé, pas comme une réussite. */
    @Test
    void uneReponseIllisibleNEstPasUneReussite() {
        serveur.programmer("/3/movie/9101", Stub.succes("{\"id\":9101}"));

        assertThrows(ErreurTmdb.class, () -> client().oeuvre(TypeTmdb.FILM, 9101));

        assertEquals(1, etat.echecsConsecutifs());
        assertEquals(Optional.empty(), etat.derniereReussite());
    }

    @Test
    void uneReponseIllisibleOuSansListeEstRefusee() {
        for (String corps : List.of("{illisible", "[]", "\"texte\"", "{\"results\":\"pas une liste\"}", "{}")) {
            serveur.programmer("/3/search/multi", Stub.succes(corps));
            ErreurTmdb erreur = assertThrows(ErreurTmdb.class, () -> client().chercher("alex"), corps);
            assertEquals(ErreurTmdb.Motif.REPONSE_INVALIDE, erreur.motif(), corps);
        }
    }

    @Test
    void lesStatutsHttpSontDistingues() {
        assertEquals(ErreurTmdb.Motif.INTROUVABLE, motifPour(404));
        assertEquals(ErreurTmdb.Motif.REFUSEE, motifPour(401));
        assertEquals(ErreurTmdb.Motif.REFUSEE, motifPour(403));
        assertEquals(ErreurTmdb.Motif.LIMITEE, motifPour(429));
        assertEquals(ErreurTmdb.Motif.ERREUR_SERVEUR, motifPour(500));
        assertEquals(ErreurTmdb.Motif.ERREUR_SERVEUR, motifPour(503));
        assertEquals(ErreurTmdb.Motif.REPONSE_INVALIDE, motifPour(418));
    }

    private ErreurTmdb.Motif motifPour(int statut) {
        serveur.programmer("/3/movie/1", Stub.status(statut));
        return assertThrows(ErreurTmdb.class, () -> client().oeuvre(TypeTmdb.FILM, 1)).motif();
    }

    /** Le délai demandé par TMDB (en-tête Retry-After) est conservé pour reporter la collecte. */
    @Test
    void leDelaiDemandeParLaSourceEstConserve() {
        serveur.programmer("/3/movie/1", new Stub(429, "", java.util.Map.of("Retry-After", "17")));

        ErreurTmdb erreur = assertThrows(ErreurTmdb.class, () -> client().oeuvre(TypeTmdb.FILM, 1));

        assertEquals(Duration.ofSeconds(17), erreur.reessayerApres());
    }

    @Test
    void uneRedirectionNEstPasSuivie() {
        serveur.programmer("/3/movie/1", new Stub(302, "", java.util.Map.of("Location", serveur.base() + "/ailleurs")));

        ErreurTmdb erreur = assertThrows(ErreurTmdb.class, () -> client().oeuvre(TypeTmdb.FILM, 1));

        assertEquals(ErreurTmdb.Motif.REPONSE_INVALIDE, erreur.motif());
        assertEquals(List.of(), serveur.received("/ailleurs"));
    }

    @Test
    void uneReponseTropVolumineuseEstRefusee() {
        programmer("/movie/9101", "film-9101.json");

        ErreurTmdb erreur = assertThrows(ErreurTmdb.class,
                () -> client(Optional.of(CLE), DELAI, 100, DEBIT).oeuvre(TypeTmdb.FILM, 9101));

        assertEquals(ErreurTmdb.Motif.REPONSE_TROP_VOLUMINEUSE, erreur.motif());
    }

    @Test
    void uneSourceLenteEstAbandonnee() {
        serveur.programmer("/3/movie/1", Stub.retenue(200, "{}", java.util.Map.of()));

        ErreurTmdb erreur = assertThrows(ErreurTmdb.class,
                () -> client(Optional.of(CLE), Duration.ofMillis(300), TAILLE_MAX, DEBIT).oeuvre(TypeTmdb.FILM, 1));

        assertEquals(ErreurTmdb.Motif.DELAI, erreur.motif());
    }

    @Test
    void uneSourceInjoignableEstSignalee() {
        ClientTmdb injoignable = new ClientTmdb(ReglagesDeSources.tmdb("http://localhost:1/3", Optional.of(CLE))
                .avec("delai", DELAI).configuration(), horloge, etat);

        assertEquals(ErreurTmdb.Motif.INJOIGNABLE, assertThrows(ErreurTmdb.class, () -> injoignable.credits(1)).motif());
    }

    /** Sans clé, aucune requête ne part. */
    @Test
    void sansCleAucuneRequeteNePart() {
        ClientTmdb sansCle = client(Optional.empty(), DELAI, TAILLE_MAX, DEBIT);

        assertFalse(sansCle.configure());
        assertEquals(ErreurTmdb.Motif.CLE_ABSENTE, assertThrows(ErreurTmdb.class, () -> sansCle.chercher("alex")).motif());
        assertEquals(ErreurTmdb.Motif.CLE_ABSENTE, assertThrows(ErreurTmdb.class, () -> client(Optional.of(" "), DELAI,
                TAILLE_MAX, DEBIT).chercher("alex")).motif());
        assertEquals(List.of(), serveur.received("/"));
    }

    /** Le débit local borne les requêtes par seconde : au-delà, aucune requête ne part, et le jeton se renouvelle. */
    @Test
    void leDebitLocalEstBorne() {
        programmer("/movie/9101", "film-9101.json");
        ClientTmdb limite = client(Optional.of(CLE), DELAI, TAILLE_MAX, 2);

        limite.oeuvre(TypeTmdb.FILM, 9101);
        limite.oeuvre(TypeTmdb.FILM, 9101);
        ErreurTmdb erreur = assertThrows(ErreurTmdb.class, () -> limite.oeuvre(TypeTmdb.FILM, 9101));

        assertEquals(ErreurTmdb.Motif.DEBIT_LOCAL, erreur.motif());
        assertEquals(2, serveur.received("/3/movie/9101").size());
        horloge.avancer(Duration.ofSeconds(1));
        limite.oeuvre(TypeTmdb.FILM, 9101);
        assertEquals(3, serveur.received("/3/movie/9101").size());
    }

    /** La santé de la source garde la dernière réussite, la dernière erreur et le nombre d'échecs consécutifs. */
    @Test
    void lEtatDeLaSourceSuitLesAppels() {
        programmer("/movie/9101", "film-9101.json");
        client().oeuvre(TypeTmdb.FILM, 9101);
        assertEquals(Optional.of(DEPART), etat.derniereReussite());
        assertEquals(0, etat.echecsConsecutifs());

        serveur.programmer("/3/movie/2", Stub.status(500));
        horloge.avancer(Duration.ofMinutes(1));
        assertThrows(ErreurTmdb.class, () -> client().oeuvre(TypeTmdb.FILM, 2));
        assertThrows(ErreurTmdb.class, () -> client().oeuvre(TypeTmdb.FILM, 2));

        assertEquals(Optional.of(ErreurTmdb.Motif.ERREUR_SERVEUR), etat.derniereErreur());
        assertEquals(2, etat.echecsConsecutifs());
        assertEquals(Optional.of(DEPART), etat.derniereReussite());
        client().oeuvre(TypeTmdb.FILM, 9101);
        assertEquals(0, etat.echecsConsecutifs());
    }

    /** Une absence (404) n'est pas une panne de la source : elle ne compte pas parmi les échecs consécutifs. */
    @Test
    void uneEntiteIntrouvableNEstPasUnEchecDeLaSource() {
        assertThrows(ErreurTmdb.class, () -> client().oeuvre(TypeTmdb.FILM, 404));

        assertEquals(0, etat.echecsConsecutifs());
        assertTrue(etat.derniereReussite().isPresent());
    }

    /** La clé ne figure ni dans un message d'erreur, ni dans le journal, ni dans la représentation du client. */
    @Test
    void laCleNeFuiteNiDansLesMessagesNiDansLeJournal() {
        try (JournalCapture journal = JournalCapture.demarrer()) {
            for (int statut : new int[] {401, 404, 429, 500, 418}) {
                serveur.programmer("/3/movie/1", Stub.status(statut));
                ErreurTmdb erreur = assertThrows(ErreurTmdb.class, () -> client().oeuvre(TypeTmdb.FILM, 1));
                assertFalse(String.valueOf(erreur.getMessage()).contains(CLE));
                assertFalse(String.valueOf(erreur.getCause()).contains(CLE));
            }
            ClientTmdb client = client();
            assertFalse(client.toString().contains(CLE));
            assertFalse(journal.texte().contains(CLE));
        }
    }
}
