package io.argos.catalog.sujet;

import java.util.List;
import java.util.Set;

/**
 * Catalogues de sujets fabriqués pour les tests des autres modules : fiches injectées, sans fichier ni configuration.
 * Le catalogue passe par le même validateur que celui du démarrage ({@link ValidateurSujets}).
 */
public final class CataloguesDeTest {

    private static final Set<String> PROFILS = Set.of("developpeur");
    private static final Set<String> ICONES = Set.of("langage", "framework", "base-de-donnees", "outil", "film", "musique");

    private CataloguesDeTest() {
    }

    /** Catalogue qui publie exactement ces fiches. */
    public static CatalogueSujets avec(FicheSujet... fiches) {
        return new CatalogueSujets(List.of(fiches), Set.of(), PROFILS, ICONES, List.of());
    }

    /** Catalogue qui publie ces fiches, hors sujets retirés, avec ces sources éditoriales. */
    public static CatalogueSujets avecSources(List<FicheSujet> fiches, Set<String> retires, List<SourceEditoriale> sources) {
        return new CatalogueSujets(fiches, retires, PROFILS, ICONES, sources);
    }

    /** Catalogue sans aucun sujet. */
    public static CatalogueSujets vide() {
        return avec();
    }

    /** Fiche de la catégorie {@code developpement}, libellée « Sujet » suivi de son identifiant. */
    public static FicheSujet fiche(String identifiant, CriteresSujet criteres, RegleSelection regle) {
        return new FicheSujet(FicheSujet.FORMAT_COURANT, identifiant, "Sujet " + identifiant, "Description de test.",
                "developpement", "developpeur", "outil", null, criteres, regle);
    }

    /** Critères d'une fiche : technologies, paquets, sources et produits du calendrier, chacun facultatif. */
    public static CriteresSujet criteres(List<String> technologies, List<String> paquets, List<String> sources,
            List<String> produits) {
        return new CriteresSujet(technologies, paquets, sources, produits);
    }
}
