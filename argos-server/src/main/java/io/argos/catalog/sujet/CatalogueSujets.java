package io.argos.catalog.sujet;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.runtime.Startup;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.catalog.FicheInvalideException;
import io.argos.catalog.FichesPubliees;
import io.argos.catalog.LectureFiches;
import io.argos.catalog.TexteCherche;
import io.argos.catalog.TexteComparable;
import io.argos.catalog.profil.CatalogueProfils;
import io.argos.catalog.profil.ManifesteProfil;
import io.argos.commun.DonneeInvalide;

/**
 * Catalogue des sujets suivables (SUJ-01, décision D1, ARCH-0060).
 *
 * <p>Chaque identifiant listé dans {@code argos.catalogue.sujets.fiches} correspond à la fiche
 * {@code catalog/sujets/<identifiant>.json}. Toutes les fiches sont validées au démarrage par
 * {@link ValidateurSujets} : une fiche invalide empêche le serveur de démarrer plutôt que de publier un sujet
 * incohérent. Un sujet listé dans {@code argos.catalogue.sujets.retires} n'est plus publié.
 *
 * <p>Les sources éditoriales que désignent les fiches sont déclarées dans {@code catalog/sources-editoriales.json}
 * (SUJ-12, ADR-0050) et validées avec elles par {@link ValidateurSourcesEditoriales}.
 *
 * <p>Publier un sujet revient à ajouter une fiche. Ne connaît ni les abonnements ni les préférences des
 * utilisateurs.
 */
@ApplicationScoped
@Startup
public class CatalogueSujets {

    static final String DOSSIER = "catalog/sujets/";

    private static final LectureFiches<FicheSujet> LECTURE = new LectureFiches<>("sujets", DOSSIER, FicheSujet.class,
            FicheSujet::identifiant);

    private static final Logger LOG = Logger.getLogger(CatalogueSujets.class);

    private final FichesPubliees<FicheSujet> publiees;

    private final List<SourceEditoriale> sources;

    /**
     * Source éditoriale désignée par des sujets publiés.
     *
     * @param source source déclarée au catalogue
     * @param sujets identifiants des sujets publiés qui la désignent, dans l'ordre de déclaration
     */
    public record SourceDesignee(SourceEditoriale source, List<String> sujets) {

        public SourceDesignee {
            sujets = List.copyOf(sujets);
        }
    }

    @Inject
    public CatalogueSujets(ObjectMapper mapper, CatalogueProfils profils,
            @ConfigProperty(name = "argos.catalogue.sujets.fiches") List<String> fiches,
            @ConfigProperty(name = "argos.catalogue.sujets.retires") Optional<Set<String>> retires) {
        this(LECTURE.lire(mapper.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES), fiches),
                retires.orElse(Set.of()),
                profils.publies().stream().map(ManifesteProfil::identifiant).collect(Collectors.toSet()),
                IconesSujets.lire(mapper), SourceEditoriale.lire(mapper));
        LOG.infof("Catalogue des sujets : %d sujet(s) publié(s)", publies().size());
    }

    CatalogueSujets(List<FicheSujet> fiches, Set<String> retires, Set<String> profilsConnus, Set<String> iconesConnues,
            List<SourceEditoriale> sources) {
        List<String> erreurs = new ArrayList<>(ValidateurSujets.erreurs(fiches, profilsConnus, iconesConnues));
        erreurs.addAll(ValidateurSourcesEditoriales.erreurs(sources));
        erreurs.addAll(ValidateurSourcesEditoriales.erreursDesignation(fiches,
                sources.stream().filter(Objects::nonNull).map(SourceEditoriale::identifiant).collect(Collectors.toSet())));
        if (!erreurs.isEmpty()) {
            throw new FicheInvalideException(erreurs);
        }
        this.publiees = new FichesPubliees<>(fiches, retires, FicheSujet::identifiant);
        this.sources = List.copyOf(sources);
    }

    /** Sujets publiés, dans l'ordre de déclaration. */
    public List<FicheSujet> publies() {
        return publiees.publies();
    }

    /** Sujet publié de cet identifiant ; vide pour un sujet inconnu ou retiré (SUJ-08). */
    public Optional<FicheSujet> trouver(String identifiant) {
        return publiees.trouver(identifiant);
    }

    /**
     * Sujets publiés de la catégorie donnée dont le libellé, la description ou un mot-clé contient le texte (sans tenir
     * compte de la casse ni des accents), triés par libellé puis identifiant (SUJ-02). Une catégorie ou un texte absent
     * ne restreint pas.
     *
     * @param categorie catégorie du catalogue, ou {@code null}
     * @param texte     texte cherché, ou {@code null}
     * @throws DonneeInvalide si le texte, non vide, ne compte aucun caractère une fois sans accents : il serait contenu dans tout
     */
    public List<FicheSujet> rechercher(String categorie, String texte) {
        String categorieCherchee = categorie == null || categorie.isBlank() ? null : TexteComparable.normaliser(categorie);
        String texteCherche = texte == null || texte.isBlank() ? null : TexteCherche.normaliser(texte, 1);
        Collator ordre = Collator.getInstance(Locale.FRENCH);
        return publies().stream()
                .filter(fiche -> categorieCherchee == null
                        || categorieCherchee.equals(TexteComparable.normaliser(fiche.categorie())))
                .filter(fiche -> texteCherche == null || contient(fiche, texteCherche))
                .sorted(Comparator.comparing(FicheSujet::libelle, ordre).thenComparing(FicheSujet::identifiant))
                .toList();
    }

    private static boolean contient(FicheSujet fiche, String texteNormalise) {
        return Stream.concat(Stream.of(fiche.libelle(), fiche.description()), fiche.motsCles().stream())
                .anyMatch(champ -> TexteComparable.normaliser(champ).contains(texteNormalise));
    }

    /**
     * Produits du calendrier des sorties que désignent les sujets publiés, sans doublon, par ordre alphabétique : ceux que
     * la synchronisation quotidienne d'endoflife.date doit tenir à jour (PRF-15-S3).
     */
    public List<String> produitsCalendrier() {
        return publies().stream().flatMap(fiche -> fiche.criteres().produitsCalendrier().stream()).distinct().sorted()
                .toList();
    }

    /**
     * Sources éditoriales actives que désignent les sujets publiés, dans l'ordre du catalogue des sources, avec ces
     * sujets (SUJ-12) : celles que la synchronisation au démarrage tient en base. Une source inactive, ou que ne désigne
     * aucun sujet publié, n'y figure pas.
     */
    public List<SourceDesignee> sourcesEditoriales() {
        return sourcesDesignees().stream().filter(designee -> designee.source().active()).toList();
    }

    /**
     * Sources éditoriales que désignent les sujets publiés, actives ou non, dans l'ordre du catalogue des sources, avec ces
     * sujets : une source inactive n'est pas collectée pour l'instance, mais reste celle de ses sujets (WEB-11).
     */
    public List<SourceDesignee> sourcesDesignees() {
        Map<String, List<String>> sujetsParSource = new LinkedHashMap<>();
        for (FicheSujet fiche : publies()) {
            for (String source : fiche.criteres().sourcesEditoriales()) {
                sujetsParSource.computeIfAbsent(source, cle -> new ArrayList<>()).add(fiche.identifiant());
            }
        }
        return sources.stream().filter(source -> sujetsParSource.containsKey(source.identifiant()))
                .map(source -> new SourceDesignee(source, sujetsParSource.get(source.identifiant()))).toList();
    }
}
