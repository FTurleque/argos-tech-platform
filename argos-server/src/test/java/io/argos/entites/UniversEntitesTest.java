package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Univers tenus par l'exploitant (ENT-04) : un univers se résout par sa fiche, se trouve sans source externe (ENT-02-S2),
 * et son suivi se déplie en ses membres puis en leurs œuvres observées (ENT-04-S1).
 */
@QuarkusTest
class UniversEntitesTest {

    private static final IdentifiantEntite ALIEN = identifiant("univers:alien");
    private static final OptionsSuivi TOUT = new OptionsSuivi(EnumSet.allOf(FamilleEvenement.class), "FR",
            EnumSet.noneOf(FonctionPersonne.class), EnumSet.noneOf(FormatEdition.class));

    @Inject
    TestDb baseDeTest;

    @Inject
    RegistreEntites registre;

    @Inject
    RechercheEntites recherche;

    @Inject
    EvenementsEntites evenements;

    @Inject
    RechercheExterneDeTest externe;

    @Inject
    LiensEntites liens;

    @Inject
    io.argos.catalog.univers.CatalogueUnivers catalogue;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        externe.remettreAZero();
    }

    @AfterEach
    void rendre() {
        externe.remettreAZero();
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte).orElseThrow();
    }

    private void entite(String identifiant, String nom) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES (?, split_part(?, ':', 1), 'FILM', ?, now())
                """, identifiant, identifiant, nom);
    }

    private void lien(String parent, String enfant) {
        baseDeTest.exec("INSERT INTO entite_lien (parent, enfant, fonction, observe_le) VALUES (?, ?, '', now())", parent,
                enfant);
    }

    private UUID sortie(String entite) {
        UUID id = UUID.randomUUID();
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                VALUES (?, ?, 'FR', 'SALLE', '2026-03-12', 'ANNONCE', now())
                """, id, entite);
        return id;
    }

    /** ENT-02-S2 : sans réponse de TMDB, la liste éditoriale est restituée seule, par son nom ou un alias. */
    @Test
    void ent02S2LaListeEditorialeEstRestitueeSansSourceExterne() {
        externe.indisponible(true);

        RechercheEntites.Reponse parNom = recherche.chercher("star wars", null);
        RechercheEntites.Reponse parAlias = recherche.chercher("guerre des étoiles", null);

        assertTrue(parNom.externeIndisponible());
        assertEquals(List.of("univers:star-wars"), parNom.resultats().stream().map(resultat -> resultat.identifiant().texte())
                .toList());
        assertEquals("Star Wars", parNom.resultats().get(0).nom());
        assertEquals("liste éditoriale", parNom.resultats().get(0).indice());
        assertEquals(parNom.resultats(), parAlias.resultats());
    }

    /** Un univers se cherche par type ; les autres types n'en restituent aucun. */
    @Test
    void unUniversNeSeTrouveQueParSonType() {
        assertEquals(1, recherche.chercher("star trek", TypeEntite.UNIVERS).resultats().size());
        assertTrue(recherche.chercher("star trek", TypeEntite.MEDIA).resultats().isEmpty());
    }

    /** ENT-01-S3 : un univers se résout par sa fiche, la copie locale garde son nom et ses alias. */
    @Test
    void unUniversSeResoutParSaFiche() {
        Entite copie = registre.resoudre(ALIEN).orElseThrow();

        assertEquals("Alien", copie.nom());
        assertEquals(List.of("Alien (franchise)"), copie.alias());
        assertTrue(registre.resoudre(identifiant("univers:inconnu")).isEmpty());
    }

    /** Suivre un univers retient l'univers, ses membres puis les œuvres observées des membres. */
    @Test
    void leSuiviDUnUniversSeDepliePourSesMembresEtLeursOeuvres() {
        entite("tmdb-collection:8091", "Alien (saga)");
        entite("tmdb-film:679", "Aliens");
        lien("tmdb-collection:8091", "tmdb-film:679");

        List<String> deplies = registre.deplier(ALIEN, EnumSet.noneOf(FonctionPersonne.class)).stream()
                .map(IdentifiantEntite::texte).toList();

        assertEquals(List.of("univers:alien", "tmdb-collection:8091", "tmdb-film:348", "tmdb-film:679"), deplies);
    }

    /** ENT-04-S1 : un film ajouté à une collection de l'univers est restitué avec le motif de l'univers suivi. */
    @Test
    void ent04S1UnFilmAjouteALUniversEstRestitue() {
        entite("tmdb-collection:8091", "Alien (saga)");
        entite("tmdb-film:679", "Aliens");
        sortie("tmdb-film:679");
        assertTrue(evenements.lire(registre.deplier(ALIEN, EnumSet.noneOf(FonctionPersonne.class)), TOUT).isEmpty());

        lien("tmdb-collection:8091", "tmdb-film:679");

        List<ElementEntite> lus = evenements.lire(registre.deplier(ALIEN, EnumSet.noneOf(FonctionPersonne.class)), TOUT);
        assertEquals(1, lus.size());
        assertEquals("Aliens", lus.get(0).nom());
        assertEquals("tmdb-film:679", lus.get(0).entite().texte());
    }

    /**
     * Les œuvres de plusieurs entités se lisent d'un coup et donnent les mêmes titres que la lecture une à une : titres des
     * liens d'une collection, libellés et œuvres des membres d'un univers, entité sans lien sans titre.
     */
    @Test
    void lesOeuvresDePlusieursEntitesSeLisentEnUneRequete() {
        entite("tmdb-collection:8091", "Alien (saga)");
        entite("tmdb-film:679", "Aliens");
        entite("tmdb-film:680", "Alien 3");
        lien("tmdb-collection:8091", "tmdb-film:679");
        lien("tmdb-collection:8091", "tmdb-film:680");
        OeuvresCollectees referentiel = new OeuvresCollectees();
        referentiel.liens = liens;
        referentiel.catalogue = catalogue;
        List<IdentifiantEntite> entites = List.of(ALIEN, identifiant("tmdb-collection:8091"), identifiant("tmdb-film:348"));

        java.util.Map<IdentifiantEntite, List<String>> groupees = referentiel.oeuvresDe(entites);

        for (IdentifiantEntite entite : entites) {
            assertEquals(referentiel.oeuvres(entite), groupees.get(entite), entite.texte());
        }
        assertEquals(List.of("Alien 3", "Aliens"), groupees.get(identifiant("tmdb-collection:8091")));
        assertEquals(List.of("Alien (saga)", "Alien 3", "Aliens", "Alien"), groupees.get(ALIEN));
        assertEquals(List.of(), groupees.get(identifiant("tmdb-film:348")));
    }

    /** Une entité sans lien se déplie en elle-même ; un média n'a pas d'œuvre. */
    @Test
    void uneEntiteSansLienSeDepliePourElleMeme() {
        assertEquals(List.of(identifiant("tmdb-film:348")),
                registre.deplier(identifiant("tmdb-film:348"), EnumSet.noneOf(FonctionPersonne.class)));
        assertEquals(List.of(identifiant("media:mad-movies")),
                registre.deplier(identifiant("media:mad-movies"), EnumSet.noneOf(FonctionPersonne.class)));
    }
}
