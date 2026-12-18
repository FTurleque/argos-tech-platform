package io.argos.catalog.territoire;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.catalog.TexteCherche;
import io.argos.catalog.TexteComparable;
import io.argos.commun.DonneeInvalide;

/**
 * Catalogue des territoires de France d'un baromètre (EMP-03, ABO-12) : la France entière, les régions et les départements,
 * lus de la ressource {@value #RESSOURCE} (transcription du code officiel géographique de l'INSEE). Validé au démarrage :
 * un code déclaré deux fois, un libellé absent ou un département d'une région inconnue font échouer le démarrage.
 *
 * <p>Le catalogue ne connaît que les territoires de France : un territoire étranger n'y figure pas (EMP-03-S2).
 */
@ApplicationScoped
public class CatalogueTerritoires {

    static final String RESSOURCE = "catalog/territoires.json";

    private static final String PREFIXE_REGION = "REG-";
    private static final String PREFIXE_DEPARTEMENT = "DEP-";
    private static final String LIBELLE_FRANCE = "France entière";

    /** Contenu de la ressource. */
    record Fichier(String version, String source, List<Element> regions, List<Element> departements) {
    }

    /** Région ou département de la ressource ; {@code region} ne sert qu'à un département. */
    record Element(String code, String libelle, String region) {
    }

    private final Map<String, Territoire> parCode;

    @Inject
    public CatalogueTerritoires(ObjectMapper mapper) {
        this(lireRessource(mapper));
    }

    private CatalogueTerritoires(Map<String, Territoire> parCode) {
        this.parCode = parCode;
    }

    /** Catalogue lu d'un flux de même forme que la ressource, validé comme elle. */
    static CatalogueTerritoires depuis(ObjectMapper mapper, InputStream flux) throws IOException {
        Fichier fichier = mapper.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).readValue(flux, Fichier.class);
        return new CatalogueTerritoires(construire(fichier));
    }

    /** Vrai si le code est celui de la France entière, d'une région ou d'un département du catalogue. */
    public boolean connu(String code) {
        return code != null && parCode.containsKey(code);
    }

    /** Territoire de ce code, vide s'il n'est pas du catalogue. */
    public Optional<Territoire> trouver(String code) {
        return Optional.ofNullable(code == null ? null : parCode.get(code));
    }

    /**
     * Territoires dont le libellé ou le code contient le texte, sans tenir compte de la casse ni des accents : la France
     * d'abord, puis les régions et les départements dans l'ordre du catalogue. Sans texte, tous les territoires.
     *
     * @throws DonneeInvalide si le texte, non vide, ne compte aucun caractère une fois sans accents : il serait contenu dans tout
     */
    public List<Territoire> chercher(String texte) {
        if (texte == null || texte.isBlank()) {
            return List.copyOf(parCode.values());
        }
        String cherche = TexteCherche.normaliser(texte, 1);
        return parCode.values().stream().filter(territoire -> TexteComparable.normaliser(territoire.libelle()).contains(cherche)
                || TexteComparable.normaliser(territoire.code()).contains(cherche)).toList();
    }

    private static Map<String, Territoire> lireRessource(ObjectMapper mapper) {
        try (InputStream flux = Thread.currentThread().getContextClassLoader().getResourceAsStream(RESSOURCE)) {
            if (flux == null) {
                throw new IllegalStateException("Ressource absente : " + RESSOURCE);
            }
            return depuis(mapper, flux).parCode;
        } catch (IOException erreur) {
            throw new UncheckedIOException("Catalogue des territoires illisible : " + RESSOURCE, erreur);
        }
    }

    private static Map<String, Territoire> construire(Fichier fichier) {
        Construction construction = new Construction();
        construction.parCode.put(Territoire.FRANCE, new Territoire(Territoire.FRANCE, LIBELLE_FRANCE, Territoire.Type.FRANCE,
                null));
        Set<String> regions = new HashSet<>();
        for (Element region : elementsOuAucun(fichier.regions())) {
            if (construction.ajouter(PREFIXE_REGION + region.code(), region, Territoire.Type.REGION, null)) {
                regions.add(region.code());
            }
        }
        for (Element departement : elementsOuAucun(fichier.departements())) {
            if (!regions.contains(departement.region())) {
                construction.erreurs.add("département d'une région inconnue : " + departement.code());
                continue;
            }
            construction.ajouter(PREFIXE_DEPARTEMENT + departement.code(), departement, Territoire.Type.DEPARTEMENT,
                    departement.region());
        }
        if (!construction.erreurs.isEmpty()) {
            throw new IllegalStateException("Catalogue des territoires invalide : " + String.join(" ; ", construction.erreurs));
        }
        return Collections.unmodifiableMap(construction.parCode);
    }

    /** Territoires retenus, par code, et erreurs relevées pendant la lecture du fichier. */
    private static final class Construction {

        private final Map<String, Territoire> parCode = new LinkedHashMap<>();
        private final List<String> erreurs = new ArrayList<>();

        /** Retient le territoire ; faux, avec une erreur relevée, si son code ou son libellé manque ou s'il est déjà déclaré. */
        boolean ajouter(String code, Element element, Territoire.Type type, String region) {
            if (element.code() == null || element.code().isBlank() || element.libelle() == null || element.libelle().isBlank()) {
                erreurs.add("code ou libellé absent : " + code);
                return false;
            }
            if (parCode.containsKey(code)) {
                erreurs.add("territoire déclaré deux fois : " + code);
                return false;
            }
            parCode.put(code, new Territoire(code, element.libelle(), type, region));
            return true;
        }
    }

    private static List<Element> elementsOuAucun(List<Element> elements) {
        return elements == null ? List.of() : elements;
    }
}
