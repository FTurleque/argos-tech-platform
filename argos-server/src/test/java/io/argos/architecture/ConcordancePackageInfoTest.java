package io.argos.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Le contrôle de concordance relève chaque écart entre un {@code package-info.java} et la table des frontières. */
class ConcordancePackageInfoTest {

    private static final ConcordancePackageInfo CONCORDANCE = new ConcordancePackageInfo(
            Map.of("metier", Set.of("socle", "voisin"), "voisin", Set.of(), "socle", Set.of(),
                    "technique", Set.of(), "commun", Set.of()),
            Set.of("technique", "commun"));

    @Test
    void accepteLesDependancesDeLaTableLesPrecisionsEtLesModulesTransverses() {
        String texte = packageInfo("{@code socle} ({@link io.argos.socle.Service} pour\n * les lectures), {@code\n * voisin}"
                + " ({@link io.argos.metier.Lecteur}) et les modules techniques transverses ({@code commun} : contexte RLS).");

        assertEquals(List.of(), CONCORDANCE.ecarts("metier", texte));
        assertEquals(List.of(), CONCORDANCE.ecarts("metier", texte.replace("\n", "\r\n")));
        assertEquals(List.of(), CONCORDANCE.ecarts("metier", texte.replace("autorisées :", "autorisées :")));
    }

    @Test
    void releveUnModuleNonCite() {
        String ecart = ecartUnique("metier", packageInfo("{@code socle}, {@code technique} (propriété {@code voisinage})."));

        assertTrue(ecart.startsWith("module metier (argos-server/src/main/java/io/argos/metier/package-info.java)"), ecart);
        assertTrue(ecart.contains("modules cités en trop : [], modules non cités : [voisin]"), ecart);
        assertTrue(ecart.contains("Phrase attendue : « Dépendances autorisées : {@code socle}, {@code voisin}."), ecart);
    }

    /** Le nom d'un module, un de ses sous-paquets ou une de ses classes annoncent une dépendance envers lui. */
    @ParameterizedTest
    @ValueSource(strings = {"{@code socle}", "{@code socle }", "{@code socle.paquet}", "{@code io.argos.socle}",
            "{@link io.argos.socle.Classe}", "{@linkplain io.argos.socle.Classe#methode la classe}"})
    void releveUnModuleCiteEnTrop(String citation) {
        ConcordancePackageInfo concordance = new ConcordancePackageInfo(
                Map.of("metier", Set.of("voisin"), "voisin", Set.of(), "socle", Set.of()), Set.of());

        List<String> ecarts = concordance.ecarts("metier", packageInfo("{@code voisin} et " + citation + "."));

        assertEquals(1, ecarts.size(), citation);
        assertTrue(ecarts.get(0).contains("modules cités en trop : [socle], modules non cités : []"), ecarts.get(0));
    }

    @Test
    void releveUnePhraseAbsenteOuNonTerminee() {
        String sansPhrase = "/**\n * Module sans description.\n */\npackage io.argos.metier;\n";
        String sansFin = "/**\n * <p>Dépendances autorisées : {@code socle}, {@code voisin}.\n */\npackage io.argos.metier;\n";

        assertTrue(ecartUnique("metier", sansPhrase).contains("introuvable"));
        assertTrue(ecartUnique("metier", sansFin).contains("introuvable"));
    }

    @Test
    void exigeAucunePourUnModuleSansDependance() {
        assertEquals(List.of(), CONCORDANCE.ecarts("voisin", packageInfo("aucune.")));
        assertTrue(ecartUnique("voisin", packageInfo("{@code socle}.")).contains("mention « aucune. » attendue"));
        assertTrue(ecartUnique("voisin", packageInfo("aucune restriction : socle.")).contains("mention « aucune. » attendue"));
    }

    @Test
    void exigeLaMentionDesModulesTransverses() {
        assertEquals(List.of(), CONCORDANCE.ecarts("technique", packageInfo("modules techniques transverses seulement.")));
        assertTrue(ecartUnique("technique", packageInfo("aucune.")).contains("modules techniques transverses seulement"));
        assertTrue(ecartUnique("technique", packageInfo("modules techniques transverses seulement et socle."))
                .contains("attendue (phrase lue"));
    }

    @Test
    void exigeQueLeNoyauNeCiteAucunModule() {
        assertEquals(List.of(), CONCORDANCE.ecarts("commun", packageInfo("aucun module.")));
        assertTrue(ecartUnique("commun", packageInfo("modules techniques transverses seulement."))
                .contains("mention « aucun module. » attendue"));
        assertTrue(ecartUnique("commun", packageInfo("aucun module sauf socle.")).contains("mention « aucun module. » attendue"));
    }

    @Test
    void releveUnPackageInfoAbsent(@TempDir Path dossierArgos) throws IOException {
        List<String> ecarts = CONCORDANCE.ecarts("metier", dossierArgos);

        assertEquals(1, ecarts.size());
        assertTrue(ecarts.get(0).contains("fichier absent"), ecarts.get(0));
    }

    private static String ecartUnique(String module, String texte) {
        List<String> ecarts = CONCORDANCE.ecarts(module, texte);
        assertEquals(1, ecarts.size(), () -> "un écart attendu pour « " + module + " » : " + ecarts);
        return ecarts.get(0);
    }

    private static String packageInfo(String dependances) {
        return "/**\n * Module d'essai.\n *\n * <p>Dépendances autorisées : " + dependances
                + "\n * Vérifiées par {@code ModuleBoundariesTest}.\n */\npackage io.argos.essai;\n";
    }
}
