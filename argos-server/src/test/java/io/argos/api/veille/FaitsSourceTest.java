package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import io.argos.api.veille.VeilleProfilsResource.FaitsVue;
import io.argos.api.veille.VeilleProfilsResource.PaquetVue;
import io.argos.api.veille.VeilleProfilsResource.PlageVue;
import io.argos.signal.AffectedPackage;
import io.argos.signal.AffectedPackage.VersionRange;

/** Faits d'un avis : paquets, versions affectées et corrigées, action (PRF-11-S1, S2, S5, S6). */
class FaitsSourceTest {

    private static final BornesFaits BORNES = new BornesFaits(400, 5, 10);

    private static VersionRange plage(String introduite, String corrigee) {
        return new VersionRange("ECOSYSTEM", introduite, corrigee, null);
    }

    private static AffectedPackage paquet(String nom, VersionRange... plages) {
        return new AffectedPackage("pkg:maven/org.exemple/" + nom, true, "Maven", "org.exemple:" + nom, List.of(plages),
                List.of());
    }

    private static FaitsVue faits(AffectedPackage... paquets) {
        return FaitsSource.avis("Avis de test.", List.of(paquets), Set.of(), BORNES);
    }

    @Test
    void prf11S1PaquetVersionsAffecteesCorrigeeEtAction() {
        FaitsVue faits = faits(paquet("veille", plage("0", "1.3.0")));

        assertEquals("Avis de test.", faits.extrait());
        assertEquals(List.of(new PaquetVue("org.exemple:veille", "Maven", List.of(new PlageVue(null, "1.3.0", null)),
                List.of(), 0, List.of("1.3.0"))), faits.paquets());
        assertEquals(0, faits.autresPaquets());
        assertEquals("Mettre org.exemple:veille à la version 1.3.0.", faits.action());
    }

    @Test
    void prf11S2SansVersionCorrigeeAucuneAction() {
        FaitsVue faits = faits(paquet("veille", plage("1.0.0", null),
                new VersionRange("ECOSYSTEM", "2.0.0", null, "2.4.0")));

        assertEquals(List.of(new PlageVue("1.0.0", null, null), new PlageVue("2.0.0", null, "2.4.0")),
                faits.paquets().get(0).plages());
        assertEquals(List.of(), faits.paquets().get(0).corrigees());
        assertNull(faits.action());
    }

    @Test
    void toutesLesVersionsCorrigeesDonneesParLaSource() {
        FaitsVue faits = faits(paquet("veille", plage("2.0.0", "2.12.4")), paquet("veille", plage("2.13.0", "2.15.0")),
                paquet("autre", plage("0", "3.0.0")), paquet("intact", plage("0", null)));

        assertEquals(3, faits.paquets().size(), "les entrées d'un même paquet sont réunies");
        assertEquals(List.of("2.12.4", "2.15.0"), faits.paquets().get(0).corrigees());
        assertEquals("Mettre org.exemple:veille à une version corrigée (2.12.4 ou 2.15.0, selon la branche)."
                + " Mettre org.exemple:autre à la version 3.0.0.", faits.action());
    }

    @Test
    void plageDeCommitsNiAfficheeNiProposee() {
        FaitsVue faits = faits(paquet("veille", new VersionRange("GIT", "0", "3f2a9c1", null)));

        assertEquals(List.of(), faits.paquets().get(0).plages());
        assertEquals(List.of(), faits.paquets().get(0).corrigees());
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
        FaitsVue faits = FaitsSource.avis(null, septPaquets(), Set.of("pkg:maven/org.exemple/lib6"), BORNES);

        assertEquals(List.of("org.exemple:lib6"), noms(faits));
        assertEquals(6, faits.autresPaquets());
        assertEquals("Mettre org.exemple:lib6 à la version 2.0.0.", faits.action());
    }

    @Test
    void sansPaquetUtiliseCinqPaquetsDeLAvisEtLeResteCompte() {
        FaitsVue faits = FaitsSource.avis(null, septPaquets(), Set.of("pkg:maven/org.exemple/absent"), BORNES);

        assertEquals(List.of("org.exemple:lib1", "org.exemple:lib2", "org.exemple:lib3", "org.exemple:lib4",
                "org.exemple:lib5"), noms(faits));
        assertEquals(2, faits.autresPaquets());
    }

    @Test
    void auPlusCinqPaquetsUtilises() {
        Set<String> utilises = Set.copyOf(IntStream.rangeClosed(2, 7).mapToObj(rang -> "pkg:maven/org.exemple/lib" + rang)
                .toList());

        FaitsVue faits = FaitsSource.avis(null, septPaquets(), utilises, BORNES);

        assertEquals("org.exemple:lib2", noms(faits).get(0));
        assertEquals(5, faits.paquets().size());
        assertEquals(2, faits.autresPaquets());
    }

    @Test
    void prf11S6ListeDeVersionsSansIntervalleBorneeAuxDernieres() {
        List<String> versions = new ArrayList<>();
        IntStream.rangeClosed(1, 12).forEach(rang -> versions.add("1." + rang));

        PaquetVue vu = faits(new AffectedPackage("pkg:maven/org.exemple/veille", true, "Maven", "org.exemple:veille",
                List.of(), versions)).paquets().get(0);

        assertEquals(versions.subList(2, 12), vu.versions());
        assertEquals(2, vu.autresVersions());
    }

    @Test
    void listeDeVersionsOmiseQuandUnIntervalleEstDonne() {
        PaquetVue vu = faits(new AffectedPackage("pkg:maven/org.exemple/veille", true, "Maven", "org.exemple:veille",
                List.of(plage("0", "1.3.0")), List.of("1.0", "1.1"))).paquets().get(0);

        assertEquals(List.of(), vu.versions());
        assertEquals(0, vu.autresVersions());
    }

    @Test
    void paquetSansNomDesigneParSaCle() {
        PaquetVue vu = faits(new AffectedPackage("pkg:npm/exemple", true, null, null, List.of(), List.of())).paquets().get(0);

        assertEquals("pkg:npm/exemple", vu.paquet());
    }

    @Test
    void avisSansPaquetNiTexte() {
        assertEquals(new FaitsVue(null, List.of(), 0, null), FaitsSource.avis(null, List.of(), Set.of(), BORNES));
    }

    @Test
    void texteOfficielReduitASonExtrait() {
        assertEquals(new FaitsVue("Notice : le décret fixe le taux.", List.of(), 0, null),
                FaitsSource.texte("Notice : <b>le décret</b> fixe le taux.", BORNES));
    }
}
