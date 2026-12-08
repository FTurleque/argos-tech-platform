package io.argos.catalog.sujet;

import java.io.IOException;
import java.io.InputStream;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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

import io.argos.catalog.profil.CatalogueProfils;
import io.argos.catalog.profil.ManifesteProfil;

/**
 * Catalogue des sujets suivables (SUJ-01, décision D1, ADR-0044).
 *
 * <p>Chaque identifiant listé dans {@code argos.catalogue.sujets.fiches} correspond à la fiche
 * {@code catalog/sujets/<identifiant>.json}. Toutes les fiches sont validées au démarrage par
 * {@link ValidateurSujets} : une fiche invalide empêche le serveur de démarrer plutôt que de publier un sujet
 * incohérent. Un sujet listé dans {@code argos.catalogue.sujets.retires} n'est plus publié.
 *
 * <p>Publier un sujet revient à ajouter une fiche. Ne connaît ni les abonnements ni les préférences des
 * utilisateurs.
 */
@ApplicationScoped
@Startup
public class CatalogueSujets {

    static final String DOSSIER = "catalog/sujets/";

    private static final Logger LOG = Logger.getLogger(CatalogueSujets.class);

    private final List<FicheSujet> declarees;
    private final Set<String> retires;

    @Inject
    public CatalogueSujets(ObjectMapper mapper, CatalogueProfils profils,
            @ConfigProperty(name = "argos.catalogue.sujets.fiches") List<String> fiches,
            @ConfigProperty(name = "argos.catalogue.sujets.retires") Optional<Set<String>> retires) {
        this(lire(mapper.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES), fiches),
                retires.orElse(Set.of()),
                profils.publies().stream().map(ManifesteProfil::identifiant).collect(Collectors.toSet()),
                IconesSujets.lire(mapper));
        LOG.infof("Catalogue des sujets : %d sujet(s) publié(s)", publies().size());
    }

    CatalogueSujets(List<FicheSujet> fiches, Set<String> retires, Set<String> profilsConnus, Set<String> iconesConnues) {
        List<String> erreurs = ValidateurSujets.erreurs(fiches, profilsConnus, iconesConnues);
        if (!erreurs.isEmpty()) {
            throw new FicheInvalideException(erreurs);
        }
        this.declarees = List.copyOf(fiches);
        this.retires = Set.copyOf(retires);
    }

    /** Sujets publiés, dans l'ordre de déclaration. */
    public List<FicheSujet> publies() {
        return declarees.stream().filter(fiche -> !retires.contains(fiche.identifiant())).toList();
    }

    /** Sujet publié de cet identifiant ; vide pour un sujet inconnu ou retiré (SUJ-08). */
    public Optional<FicheSujet> trouver(String identifiant) {
        return publies().stream().filter(fiche -> fiche.identifiant().equals(identifiant)).findFirst();
    }

    /**
     * Sujets publiés de la catégorie donnée dont le libellé, la description ou un mot-clé contient le texte (sans tenir
     * compte de la casse ni des accents), triés par libellé puis identifiant (SUJ-02). Une catégorie ou un texte absent
     * ne restreint pas.
     *
     * @param categorie catégorie du catalogue, ou {@code null}
     * @param texte     texte cherché, ou {@code null}
     */
    public List<FicheSujet> rechercher(String categorie, String texte) {
        String categorieCherchee = categorie == null || categorie.isBlank() ? null : RegleSelection.normaliser(categorie);
        String texteCherche = texte == null || texte.isBlank() ? null : RegleSelection.normaliser(texte);
        Collator ordre = Collator.getInstance(Locale.FRENCH);
        return publies().stream()
                .filter(fiche -> categorieCherchee == null
                        || categorieCherchee.equals(RegleSelection.normaliser(fiche.categorie())))
                .filter(fiche -> texteCherche == null || contient(fiche, texteCherche))
                .sorted(Comparator.comparing(FicheSujet::libelle, ordre).thenComparing(FicheSujet::identifiant))
                .toList();
    }

    private static boolean contient(FicheSujet fiche, String texteNormalise) {
        return Stream.concat(Stream.of(fiche.libelle(), fiche.description()), fiche.motsCles().stream())
                .anyMatch(champ -> RegleSelection.normaliser(champ).contains(texteNormalise));
    }

    /**
     * Produits du calendrier des sorties que désignent les sujets publiés, sans doublon, par ordre alphabétique : ceux que
     * la synchronisation quotidienne d'endoflife.date doit tenir à jour (PRF-15-S3).
     */
    public List<String> produitsCalendrier() {
        return publies().stream().flatMap(fiche -> fiche.criteres().produitsCalendrier().stream()).distinct().sorted()
                .toList();
    }

    static List<FicheSujet> lire(ObjectMapper mapper, List<String> identifiants) {
        List<FicheSujet> fiches = new ArrayList<>();
        ClassLoader chargeur = Thread.currentThread().getContextClassLoader();
        for (String identifiant : identifiants) {
            String ressource = DOSSIER + identifiant + ".json";
            try (InputStream flux = chargeur.getResourceAsStream(ressource)) {
                if (flux == null) {
                    throw new FicheInvalideException(List.of(ressource + " : ressource absente"));
                }
                FicheSujet fiche = mapper.readValue(flux, FicheSujet.class);
                if (!identifiant.equals(fiche.identifiant())) {
                    throw new FicheInvalideException(List.of(ressource + " : champ « identifiant » : "
                            + fiche.identifiant() + " diffère du nom du fichier"));
                }
                fiches.add(fiche);
            } catch (IOException erreur) {
                throw new FicheInvalideException(List.of(ressource + " : lecture impossible : " + erreur.getMessage()),
                        erreur);
            }
        }
        return fiches;
    }
}
