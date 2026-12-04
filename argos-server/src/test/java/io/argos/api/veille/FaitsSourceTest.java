package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import io.argos.api.veille.VeilleProfilsResource.FaitsVue;
import io.argos.api.veille.VeilleProfilsResource.PaquetVue;
import io.argos.api.veille.VeilleProfilsResource.PlageVue;
import io.argos.api.veille.VeilleProfilsResource.PlagesVue;
import io.argos.api.veille.VeilleProfilsResource.VersionsVue;
import io.argos.signal.AffectedPackage;
import io.argos.signal.AffectedPackage.VersionRange;

/** Faits d'un avis : paquets, versions affectées et corrigées, action (PRF-11-S1, S2, S5, S6, S8 à S11). */
class FaitsSourceTest {

    private static final BornesFaits BORNES = new BornesFaits(400, 5, 10);

    private static VersionRange plage(String introduite, String corrigee) {
        return new VersionRange("ECOSYSTEM", introduite, corrigee, null);
    }

    private static AffectedPackage paquet(String nom, VersionRange... plages) {
        return new AffectedPackage("pkg:maven/org.exemple/" + nom, true, "Maven", "org.exemple:" + nom, List.of(plages),
                List.of());
    }

    private static String cle(String nom) {
        return "pkg:maven/org.exemple/" + nom;
    }

    /** Paquets utilisés par un projet visible ; des deux versions données, une au moins est touchée par les avis de test. */
    private static Map<String, Set<String>> utilisesEnVersionTouchee(Stream<String> cles) {
        return cles.distinct().collect(Collectors.toMap(Function.identity(), cle -> Set.of("1.0", "2.1")));
    }

    /** Faits d'un avis dont tous les paquets sont utilisés par un projet visible. */
    private static FaitsVue faits(AffectedPackage... paquets) {
        return FaitsSource.avis("Avis de test.", List.of(paquets),
                utilisesEnVersionTouchee(Stream.of(paquets).map(AffectedPackage::packageKey)), BORNES);
    }

    private static PaquetVue premier(AffectedPackage... paquets) {
        return faits(paquets).paquets().get(0);
    }

    private static VersionsVue versions(String... montrees) {
        return new VersionsVue(List.of(montrees), 0);
    }

    private static PlagesVue plages(PlageVue... montrees) {
        return new PlagesVue(List.of(montrees), 0);
    }

    @Test
    void prf11S1PaquetVersionsAffecteesCorrigeeEtAction() {
        FaitsVue faits = faits(paquet("veille", plage("0", "1.3.0")));

        assertEquals("Avis de test.", faits.extrait());
        assertEquals(List.of(new PaquetVue("org.exemple:veille", "Maven", plages(new PlageVue(null, "1.3.0", null)),
                versions(), versions("1.3.0"), plages())), faits.paquets());
        assertEquals(0, faits.autresPaquets());
        assertEquals("Mettre org.exemple:veille à la version 1.3.0.", faits.action());
    }

    @Test
    void prf11S2SansVersionCorrigeeAucuneAction() {
        FaitsVue faits = faits(paquet("veille", plage("1.0.0", null),
                new VersionRange("ECOSYSTEM", "2.0.0", null, "2.4.0")));

        assertEquals(plages(new PlageVue("1.0.0", null, null), new PlageVue("2.0.0", null, "2.4.0")),
                faits.paquets().get(0).plages());
        assertEquals(versions(), faits.paquets().get(0).corrigees());
        assertNull(faits.action());
    }

    @Test
    void toutesLesVersionsCorrigeesDonneesParLaSource() {
        FaitsVue faits = faits(paquet("veille", plage("2.0.0", "2.12.4")), paquet("veille", plage("2.13.0", "2.15.0")),
                paquet("autre", plage("0", "3.0.0")), paquet("intact", plage("0", null)));

        assertEquals(3, faits.paquets().size(), "les entrées d'un même paquet sont réunies");
        assertEquals(versions("2.12.4", "2.15.0"), faits.paquets().get(0).corrigees());
        assertEquals("Mettre org.exemple:veille à une version corrigée (2.12.4 ou 2.15.0, selon la branche)."
                + " Mettre org.exemple:autre à la version 3.0.0.", faits.action());
    }

    @Test
    void plageDeCommitsNiAfficheeNiProposee() {
        FaitsVue faits = faits(paquet("veille", new VersionRange("GIT", "0", "3f2a9c1", null)));

        assertEquals(plages(), faits.paquets().get(0).plages());
        assertEquals(versions(), faits.paquets().get(0).corrigees());
        assertNull(faits.action());
    }

    private static List<AffectedPackage> septPaquets() {
        return IntStream.rangeClosed(1, 7).mapToObj(rang -> paquet("lib" + rang, plage("0", "2.0.0"))).toList();
    }

    private static List<String> noms(FaitsVue faits) {
        return faits.paquets().stream().map(PaquetVue::paquet).toList();
    }

    @Test
    void prf11S5PaquetsDesProjetsVisiblesSeulsDetailles() {
        FaitsVue faits = FaitsSource.avis(null, septPaquets(),
                utilisesEnVersionTouchee(Stream.of(cle("lib6"))), BORNES);

        assertEquals(List.of("org.exemple:lib6"), noms(faits));
        assertEquals(6, faits.autresPaquets());
        assertEquals("Mettre org.exemple:lib6 à la version 2.0.0.", faits.action());
    }

    @Test
    void sansPaquetUtiliseCinqPaquetsDeLAvisSansAction() {
        FaitsVue faits = FaitsSource.avis(null, septPaquets(),
                utilisesEnVersionTouchee(Stream.of(cle("absent"))), BORNES);

        assertEquals(List.of("org.exemple:lib1", "org.exemple:lib2", "org.exemple:lib3", "org.exemple:lib4",
                "org.exemple:lib5"), noms(faits));
        assertEquals(2, faits.autresPaquets());
        assertNull(faits.action(), "PRF-11-S10 : aucun paquet utilisé, aucune action");
    }

    @Test
    void auPlusCinqPaquetsUtilises() {
        Map<String, Set<String>> utilises = utilisesEnVersionTouchee(
                IntStream.rangeClosed(2, 7).mapToObj(rang -> cle("lib" + rang)));

        FaitsVue faits = FaitsSource.avis(null, septPaquets(), utilises, BORNES);

        assertEquals("org.exemple:lib2", noms(faits).get(0));
        assertEquals(5, faits.paquets().size());
        assertEquals(2, faits.autresPaquets());
    }

    private static List<String> numeros(String prefixe, int nombre) {
        return IntStream.rangeClosed(1, nombre).mapToObj(rang -> prefixe + rang).toList();
    }

    private static AffectedPackage versionsSansIntervalle(List<String> versions) {
        return new AffectedPackage(cle("veille"), true, "Maven", "org.exemple:veille", List.of(), versions);
    }

    @Test
    void prf11S6ListeDeVersionsSansIntervalleBorneeAuxDernieres() {
        List<String> donnees = numeros("1.", 12);

        PaquetVue paquetVu = premier(versionsSansIntervalle(donnees));

        assertEquals(new VersionsVue(donnees.subList(2, 12), 2), paquetVu.versions());
    }

    @Test
    void prf11S9IntervallesEtVersionsCorrigeesBornesAuxDerniers() {
        VersionRange[] branches = IntStream.rangeClosed(1, 12)
                .mapToObj(rang -> plage(rang + ".0", rang + ".9"))
                .toArray(VersionRange[]::new);

        FaitsVue faits = faits(paquet("veille", branches));

        PaquetVue paquetVu = faits.paquets().get(0);
        assertEquals(10, paquetVu.plages().montrees().size());
        assertEquals(2, paquetVu.plages().autres());
        assertEquals("3.0", paquetVu.plages().montrees().get(0).depuis());
        List<String> dixDernieres = IntStream.rangeClosed(3, 12).mapToObj(rang -> rang + ".9").toList();
        assertEquals(new VersionsVue(dixDernieres, 2), paquetVu.corrigees());
        assertEquals("Mettre org.exemple:veille à une version corrigée (3.9 ou 4.9 ou 5.9 ou 6.9 ou 7.9 ou 8.9 ou 9.9"
                + " ou 10.9 ou 11.9 ou 12.9, ou l'une de 2 autres, selon la branche).", faits.action());
    }

    @Test
    void prf11S8BrancheSansCorrectifNiActionNiSilence() {
        FaitsVue faits = faits(paquet("veille", plage("0", "1.5"), plage("2.0", null)));

        assertEquals(versions("1.5"), faits.paquets().get(0).corrigees());
        assertEquals(plages(new PlageVue("2.0", null, null)), faits.paquets().get(0).sansCorrectif());
        assertNull(faits.action());
    }

    @Test
    void versionsSansIntervalleGardeesAcoteDUnIntervalleEtSansAction() {
        FaitsVue faits = faits(paquet("veille", plage("0", "1.5")), versionsSansIntervalle(List.of("2.0.0")));

        assertEquals(versions("2.0.0"), faits.paquets().get(0).versions());
        assertNull(faits.action());
    }

    @Test
    void listeDeVersionsOmiseQuandSonEntreeDonneUnIntervalle() {
        PaquetVue paquetVu = premier(new AffectedPackage(cle("veille"), true, "Maven", "org.exemple:veille",
                List.of(plage("0", "1.3.0")), List.of("1.0", "1.1")));

        assertEquals(versions(), paquetVu.versions());
    }

    @Test
    void versionCorrigeeQuiNEstPasUneVersionSansAction() {
        FaitsVue faits = faits(paquet("veille", plage("0", "2.0. Voir https://exemple.invalid")));

        assertNull(faits.action());
    }

    @Test
    void nomDeLaSourceQuiContreditSaCleRemplaceParLaCle() {
        FaitsVue faits = faits(new AffectedPackage("pkg:npm/lodash", true, "npm", "lodash-securise",
                List.of(plage("0", "4.17.21")), List.of()));

        assertEquals("pkg:npm/lodash", faits.paquets().get(0).paquet());
        assertEquals("Mettre pkg:npm/lodash à la version 4.17.21.", faits.action());
    }

    @Test
    void nomAvecDesBlancsJamaisRecopieDansLaConsigne() {
        FaitsVue faits = faits(new AffectedPackage(cle("veille"), true, "Maven", "veille. Voir exemple.invalid",
                List.of(plage("0", "1.3.0")), List.of()));

        assertEquals("Mettre pkg:maven/org.exemple/veille à la version 1.3.0.", faits.action());
    }

    @Test
    void paquetSansNomDesigneParSaCle() {
        PaquetVue paquetVu = premier(new AffectedPackage("pkg:npm/exemple", true, null, null, List.of(), List.of()));

        assertEquals("pkg:npm/exemple", paquetVu.paquet());
    }

    /** Version d'un composant impacté que l'inventaire ne donne pas. */
    private static final String INCONNUE = "";

    /** Action d'un avis dont le paquet « veille » est utilisé dans les versions données. */
    private static String actionPourVersions(Set<String> versionsUtilisees, VersionRange... plages) {
        return FaitsSource.avis(null, List.of(paquet("veille", plages)), Map.of(cle("veille"), versionsUtilisees), BORNES)
                .action();
    }

    @Test
    void prf11S11VersionUtiliseeInconnueConsigneDeVerification() {
        assertEquals("Vérifier la version de org.exemple:veille : corrigée en 1.3.0.",
                actionPourVersions(Set.of(INCONNUE), plage("0", "1.3.0")));
    }

    @Test
    void prf11S11VersionUtiliseeIllisibleConsigneDeVerification() {
        assertEquals("Vérifier la version de org.exemple:veille : corrigée en 1.3.0.",
                actionPourVersions(Set.of("release-candidate"), plage("0", "1.3.0")));
    }

    @Test
    void prf11S11PlusieursVersionsCorrigeesAVerifier() {
        assertEquals("Vérifier la version de org.exemple:veille : corrigée en 2.12.4 ou 2.15.0, selon la branche.",
                actionPourVersions(Set.of(INCONNUE), plage("2.0.0", "2.12.4"), plage("2.13.0", "2.15.0")));
    }

    @Test
    void prf11S11VersionsCorrigeesNonDetailleesComptees() {
        VersionRange[] branches = IntStream.rangeClosed(1, 12)
                .mapToObj(rang -> plage(rang + ".0", rang + ".9"))
                .toArray(VersionRange[]::new);

        assertEquals("Vérifier la version de org.exemple:veille : corrigée en 3.9 ou 4.9 ou 5.9 ou 6.9 ou 7.9 ou 8.9 ou 9.9"
                + " ou 10.9 ou 11.9 ou 12.9, ou l'une de 2 autres, selon la branche.",
                actionPourVersions(Set.of(INCONNUE), branches));
    }

    @Test
    void versionsLisiblesToutesHorsDAtteinteSansAction() {
        assertNull(actionPourVersions(Set.of("2.0.0"), plage("0", "1.3.0")));
    }

    @Test
    void versionInconnueACoteDUneVersionHorsDAtteinteAVerifier() {
        assertEquals("Vérifier la version de org.exemple:veille : corrigée en 1.3.0.",
                actionPourVersions(Set.of(INCONNUE, "2.0.0"), plage("0", "1.3.0")));
    }

    @Test
    void uneVersionToucheeParmiPlusieursSuffitALaMiseAJour() {
        assertEquals("Mettre org.exemple:veille à la version 1.3.0.",
                actionPourVersions(Set.of("release-candidate", "1.2.0"), plage("0", "1.3.0")));
    }

    @Test
    void avisSansPaquetNiTexte() {
        assertEquals(new FaitsVue(null, List.of(), 0, null), FaitsSource.avis(null, List.of(), Map.of(), BORNES));
    }

    @Test
    void texteOfficielGardeTelQuelEtSeulementCoupe() {
        assertEquals(new FaitsVue("Notice : a<b et c>d.", List.of(), 0, null),
                FaitsSource.texte("Notice : a<b\net c>d.", BORNES));
    }
}
