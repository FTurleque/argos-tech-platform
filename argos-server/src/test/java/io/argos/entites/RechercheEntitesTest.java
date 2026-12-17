package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.catalog.TexteComparable;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Recherche des copies locales filtrée en base (ENT-21, changement filtrer-recherche-entites-en-base) : toute copie
 * correspondante est trouvée quel que soit leur nombre, 200 au plus sont restituées, les premières par nom normalisé, avec
 * l'indication d'une liste locale incomplète ; une copie pas encore reprise est comparée par le serveur ; les fiches publiées
 * restent hors de la borne. La source externe des tests ne connaît aucun des noms cherchés ici, sauf « weaver ».
 */
@QuarkusTest
class RechercheEntitesTest {

    private static final int BORNE = 200;

    @Inject
    TestDb baseDeTest;

    @Inject
    RechercheEntites recherche;

    @Inject
    RepriseNomsEntites reprise;

    @Inject
    RechercheExterneDeTest externe;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        externe.remettreAZero();
    }

    @AfterEach
    void rendre() {
        externe.remettreAZero();
    }

    /** Copie de personne nommée {@code nom}, avec ou sans ses formes normalisées. */
    private void copie(long numero, String nom, List<String> alias, boolean reprise) {
        if (reprise) {
            baseDeTest.exec("""
                    INSERT INTO entite (identifiant, source, type, nom, alias, nom_normalise, alias_normalises, mis_a_jour_le)
                    VALUES (?, 'tmdb-personne', 'PERSONNE', ?, ?::text[], ?, ?::text[], now())
                    """, "tmdb-personne:" + numero, nom, litteralTableauDeTextes(alias), TexteComparable.normaliser(nom),
                    litteralTableauDeTextes(alias.stream().map(TexteComparable::normaliser).toList()));
        } else {
            baseDeTest.exec("""
                    INSERT INTO entite (identifiant, source, type, nom, alias, mis_a_jour_le)
                    VALUES (?, 'tmdb-personne', 'PERSONNE', ?, ?::text[], now())
                    """, "tmdb-personne:" + numero, nom, litteralTableauDeTextes(alias));
        }
    }

    private static String litteralTableauDeTextes(List<String> valeurs) {
        return valeurs.stream().map(valeur -> "\"" + valeur.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
                .reduce((gauche, droite) -> gauche + "," + droite).map(texte -> "{" + texte + "}").orElse("{}");
    }

    /** {@code nombre} copies reprises nommées « <prefixe> 0001 » et suivantes, numérotées à partir de {@code debut}. */
    private void copiesReprises(String prefixe, int nombre, int debut) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, nom_normalise, alias_normalises, mis_a_jour_le)
                SELECT 'tmdb-personne:' || (? + numero), 'tmdb-personne', 'PERSONNE', ? || ' ' || lpad(numero::text, 4, '0'),
                       lower(? || ' ' || lpad(numero::text, 4, '0')), '{}', now()
                FROM generate_series(1, ?) numero
                """, debut, prefixe, prefixe, nombre);
    }

    private static List<String> copies(RechercheEntites.Reponse reponse) {
        return reponse.resultats().stream().filter(resultat -> resultat.identifiant().source() == SourceEntite.TMDB_PERSONNE)
                .map(RechercheEntites.Resultat::nom).toList();
    }

    private static List<String> identifiants(RechercheEntites.Reponse reponse) {
        return reponse.resultats().stream().map(resultat -> resultat.identifiant().texte()).toList();
    }

    private static List<String> noms(String prefixe, int nombre) {
        return IntStream.rangeClosed(1, nombre).mapToObj(numero -> prefixe + " " + String.format("%04d", numero)).toList();
    }

    /** ENT-21-S1 : la dernière des 5 001 copies dans l'ordre des noms est trouvée, et rien n'est écrit. */
    @Test
    void ent21S1UneCopieAuDelaDesCinqMillePremieresEstTrouvee() {
        copiesReprises("Aaron", 5000, 0);
        copie(9_000_001L, "Zinedine Zidane", List.of(), true);
        long avant = baseDeTest.count("SELECT count(*) FROM entite");

        RechercheEntites.Reponse reponse = recherche.chercher("zidane", null);

        assertEquals(List.of("tmdb-personne:9000001"), identifiants(reponse));
        assertFalse(reponse.localesIncompletes());
        assertEquals(avant, baseDeTest.count("SELECT count(*) FROM entite"));
    }

    /** ENT-21-S2 : sans casse ni accent, par le nom puis par l'alias, une seule fois par recherche. */
    @Test
    void ent21S2CasseAccentsEtAlias() {
        copie(1L, "Björk", List.of("Björk Guðmundsdóttir"), true);

        assertEquals(List.of("tmdb-personne:1"), identifiants(recherche.chercher("BJORK", null)));
        assertEquals(List.of("tmdb-personne:1"), identifiants(recherche.chercher("MUNDSDOTTIR", null)));
    }

    /** ENT-21-S4, INV-3 : une copie pas encore reprise est trouvée, avant comme après le passage de la reprise. */
    @Test
    void ent21S4UneCopieNonRepriseEstTrouveeAvantEtApresLaReprise() {
        copie(10_205L, "Sigourney Weaver", List.of("Susan Alexandra Weaver"), false);

        assertTrue(identifiants(recherche.chercher("weaver", null)).contains("tmdb-personne:10205"));
        assertTrue(identifiants(recherche.chercher("alexandra", null)).contains("tmdb-personne:10205"));

        assertEquals(List.of("tmdb-personne:10205"), reprise.reprendre().resultats());

        assertEquals("sigourney weaver|{\"susan alexandra weaver\"}", baseDeTest.string(
                "SELECT nom_normalise || '|' || alias_normalises::text FROM entite WHERE identifiant = 'tmdb-personne:10205'"));
        assertTrue(identifiants(recherche.chercher("weaver", null)).contains("tmdb-personne:10205"));
        assertTrue(identifiants(recherche.chercher("alexandra", null)).contains("tmdb-personne:10205"));
    }

    /**
     * ENT-21-S5 : sur 250 copies contenant « star », les 200 premières par nom normalisé sont restituées avec les fiches
     * publiées qui correspondent, et chaque résultat porte l'indication de liste locale incomplète.
     */
    @Test
    void ent21S5AuDelaDeLaBorneLesPremieresCopiesEtLIndication() {
        copiesReprises("Star", 250, 0);

        RechercheEntites.Reponse reponse = recherche.chercher("star", null);

        assertEquals(noms("Star", BORNE), copies(reponse));
        assertTrue(identifiants(reponse).containsAll(List.of("univers:star-wars", "univers:star-trek")));
        assertTrue(reponse.localesIncompletes());
    }

    /** ENT-21-S6 : 200 copies exactement sont toutes restituées, sans l'indication. */
    @Test
    void ent21S6BorneNonAtteinte() {
        copiesReprises("Star", BORNE, 0);

        RechercheEntites.Reponse reponse = recherche.chercher("star", TypeEntite.PERSONNE);

        assertEquals(noms("Star", BORNE), copies(reponse));
        assertFalse(reponse.localesIncompletes());
    }

    /** ENT-21-S7, INV-5 : « % », « _ » et « \ » sont pris à la lettre. */
    @Test
    void ent21S7CaracteresDeMotifPrisALaLettre() {
        copie(1L, "100% Rock", List.of(), true);
        copie(2L, "Rock Band", List.of(), true);
        copie(3L, "Rock_Band", List.of("Rock\\Band"), true);

        assertEquals(List.of("tmdb-personne:1"), identifiants(recherche.chercher("0%", null)));
        assertEquals(List.of("tmdb-personne:3"), identifiants(recherche.chercher("k_b", null)));
        assertEquals(List.of("tmdb-personne:3"), identifiants(recherche.chercher("k\\b", null)));
    }

    /** ENT-21-S8 : l'univers trouvé par son alias s'ajoute aux 200 premières copies, la borne ne s'appliquant qu'aux copies. */
    @Test
    void ent21S8LesFichesPublieesSontHorsDeLaBorne() {
        copiesReprises("Guerre", 250, 0);

        RechercheEntites.Reponse reponse = recherche.chercher("guerre", null);

        assertEquals(noms("Guerre", BORNE), copies(reponse));
        assertTrue(identifiants(reponse).contains("univers:star-wars"));
        assertTrue(reponse.localesIncompletes());
    }

    /**
     * D3 : les 200 premières copies suivent l'ordre par point de code de la collation « C ». Une lettre pleine chasse
     * (U+FF41) précède un émoji (U+1F600), que {@link String#compareTo}, par unité UTF-16, placerait avant elle.
     */
    @Test
    void laBorneSuitLOrdreParPointDeCode() {
        assertTrue("\uFF41".compareTo("\uD83D\uDE00") > 0);
        assertTrue(RechercheEntites.comparerParPointDeCode("\uFF41", "\uD83D\uDE00") < 0);
        copie(1, "Zq\uD83D\uDE00", List.of(), true);
        for (int numero = 2; numero <= BORNE + 1; numero++) {
            copie(numero, "Zq\uFF21 " + String.format("%04d", numero), List.of(), true);
        }

        RechercheEntites.Reponse reponse = recherche.chercher("zq", null);

        assertEquals(BORNE, copies(reponse).size());
        assertFalse(identifiants(reponse).contains("tmdb-personne:1"));
        assertTrue(reponse.localesIncompletes());
    }

    /** ENT-02-S2 : les fiches publiées se trouvent par libellé, par identifiant et par alias, dans leur seul type. */
    @Test
    void lesFichesPublieesSeTrouventParLeursNoms() {
        assertTrue(identifiants(recherche.chercher("CRITI", null)).contains("media:critikat"));
        assertTrue(identifiants(recherche.chercher("criti", TypeEntite.MEDIA)).contains("media:critikat"));
        assertTrue(recherche.chercher("criti", TypeEntite.PERSONNE).resultats().isEmpty());
        assertEquals(List.of("univers:le-seigneur-des-anneaux"), identifiants(recherche.chercher("seigneur-des", null)));
        assertTrue(identifiants(recherche.chercher("seigneur des", TypeEntite.UNIVERS))
                .contains("univers:le-seigneur-des-anneaux"));
        assertTrue(recherche.chercher("seigneur des", TypeEntite.MEDIA).resultats().isEmpty());
    }

    /**
     * INV-3, INV-4 : la borne s'applique à l'union des copies reprises et non reprises, dans l'ordre des noms normalisés ;
     * le type filtre les deux.
     */
    @Test
    void laBorneSAppliqueAuxCopiesReprisesEtNonReprises() {
        for (int numero = 1; numero <= 250; numero++) {
            copie(numero, "Star " + String.format("%04d", numero), List.of(), numero % 2 == 1);
        }

        RechercheEntites.Reponse reponse = recherche.chercher("star", TypeEntite.PERSONNE);

        assertEquals(noms("Star", BORNE), copies(reponse));
        assertTrue(reponse.localesIncompletes());
        assertTrue(recherche.chercher("star", TypeEntite.FILM).resultats().isEmpty());
    }
}
