package io.argos.catalog.sujet;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Contrôles des sources éditoriales du catalogue et de leur désignation par les fiches de sujets (SUJ-12, ADR-0050).
 *
 * <p>Chaque erreur nomme le fichier et le champ fautifs. Une source est refusée si son identifiant est mal formé ou
 * répété, si son libellé manque ou dépasse {@value #LIBELLE_MAX} caractères, ou si son adresse n'est pas une adresse
 * {@code https} absolue, sans identifiants ni fragment, d'au plus {@value #ADRESSE_MAX} caractères, ou est répétée. Une
 * fiche ne peut désigner qu'une source déclarée, et une source n'est désignée que par une fiche : aucune règle de
 * sélection ne s'applique encore aux actualités (SUJ-09).
 */
final class ValidateurSourcesEditoriales {

    /** Longueur maximale du libellé, celle de la colonne {@code source_web.libelle}. */
    static final int LIBELLE_MAX = 200;

    /** Longueur maximale de l'adresse, celle de la colonne {@code source_web.adresse}. */
    static final int ADRESSE_MAX = 2000;

    /** Longueur maximale de l'identifiant, celle de la colonne {@code source_web.cle_catalogue}. */
    static final int IDENTIFIANT_MAX = 64;

    private static final String SCHEMA_ADMIS = "https";

    private ValidateurSourcesEditoriales() {
    }

    /** Erreurs des sources déclarées ; liste vide si elles sont valides. */
    static List<String> erreurs(List<SourceEditoriale> sources) {
        List<String> erreurs = new ArrayList<>();
        Set<String> identifiants = new HashSet<>();
        Set<String> adresses = new HashSet<>();
        for (SourceEditoriale source : sources) {
            if (source == null) {
                erreurs.add(SourceEditoriale.RESSOURCE + " : source vide");
                continue;
            }
            erreurIdentifiant(erreurs, source, identifiants);
            erreurLibelle(erreurs, source);
            erreurAdresse(erreurs, source, adresses);
        }
        return erreurs;
    }

    /** Identifiant bien formé et non encore déclaré ; l'ajoute aux identifiants déclarés. */
    private static void erreurIdentifiant(List<String> erreurs, SourceEditoriale source, Set<String> identifiants) {
        String identifiant = source.identifiant();
        if (identifiant == null || identifiant.length() > IDENTIFIANT_MAX
                || !ValidateurSujets.IDENTIFIANT.matcher(identifiant).matches()) {
            ajouter(erreurs, source, "identifiant", "absent ou mal formé : " + identifiant);
        } else if (!identifiants.add(identifiant)) {
            ajouter(erreurs, source, "identifiant", "source déclarée deux fois");
        }
    }

    private static void erreurLibelle(List<String> erreurs, SourceEditoriale source) {
        if (source.libelle() == null || source.libelle().isBlank()) {
            ajouter(erreurs, source, "libelle", "absent");
        } else if (source.libelle().length() > LIBELLE_MAX) {
            ajouter(erreurs, source, "libelle", "plus de " + LIBELLE_MAX + " caractères");
        }
    }

    /** Adresse admise et non encore déclarée ; l'ajoute aux clés des adresses déclarées. */
    private static void erreurAdresse(List<String> erreurs, SourceEditoriale source, Set<String> adresses) {
        Optional<String> motifAdresse = motifAdresseRefusee(source.adresse());
        if (motifAdresse.isPresent()) {
            ajouter(erreurs, source, "adresse", motifAdresse.get());
        } else if (!adresses.add(cleAdresse(source.adresse()))) {
            ajouter(erreurs, source, "adresse", "adresse déclarée par deux sources");
        }
    }

    /**
     * Erreurs de désignation : source inconnue, ou désignée par plusieurs fiches.
     *
     * @param fiches       fiches déclarées
     * @param identifiants identifiants des sources déclarées
     */
    static List<String> erreursDesignation(List<FicheSujet> fiches, Set<String> identifiants) {
        List<String> erreurs = new ArrayList<>();
        Map<String, List<String>> fichesParSource = new LinkedHashMap<>();
        for (FicheSujet fiche : fiches) {
            Set<String> designees = new HashSet<>();
            for (String source : fiche.criteres().sourcesEditoriales()) {
                if (source == null || !identifiants.contains(source)) {
                    erreurs.add(fichier(fiche) + " : champ « criteres.sourcesEditoriales » : " + source
                            + " absente de " + SourceEditoriale.RESSOURCE);
                } else if (!designees.add(source)) {
                    erreurs.add(fichier(fiche) + " : champ « criteres.sourcesEditoriales » : source « " + source
                            + " » répétée");
                } else {
                    fichesParSource.computeIfAbsent(source, cle -> new ArrayList<>()).add(String.valueOf(fiche.identifiant()));
                }
            }
        }
        fichesParSource.forEach((source, designantes) -> {
            if (designantes.size() > 1) {
                erreurs.add(SourceEditoriale.RESSOURCE + " : source « " + source + " » désignée par plusieurs fiches ("
                        + String.join(", ", designantes) + ") : aucune règle de sélection ne s'applique aux actualités");
            }
        });
        return erreurs;
    }

    /** Motif du refus d'une adresse, vide si elle est admise. */
    private static Optional<String> motifAdresseRefusee(String adresse) {
        if (adresse == null || adresse.isBlank()) {
            return Optional.of("absente");
        }
        if (adresse.length() > ADRESSE_MAX) {
            return Optional.of("plus de " + ADRESSE_MAX + " caractères");
        }
        try {
            URI uri = new URI(adresse);
            if (!SCHEMA_ADMIS.equalsIgnoreCase(uri.getScheme())) {
                return Optional.of("adresse https attendue : " + adresse);
            }
            if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawFragment() != null) {
                return Optional.of("hôte absent, identifiants ou fragment présents : " + adresse);
            }
            return Optional.empty();
        } catch (URISyntaxException illisible) {
            return Optional.of("adresse illisible : " + adresse);
        }
    }

    /**
     * Clé d'unicité d'une adresse admise : le schéma et l'hôte, insensibles à la casse, en minuscules ; le port quand il est
     * donné (un port vide vaut son absence) ; le chemin et la requête tels qu'écrits, car ils distinguent deux flux d'un même
     * site.
     */
    private static String cleAdresse(String adresse) {
        URI uri = URI.create(adresse);
        String port = uri.getPort() < 0 ? "" : ":" + uri.getPort();
        String requete = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        return uri.getScheme().toLowerCase(Locale.ROOT) + "://" + uri.getHost().toLowerCase(Locale.ROOT) + port + uri.getRawPath()
                + requete;
    }

    private static String fichier(FicheSujet fiche) {
        return "catalog/sujets/" + ValidateurSujets.identifiantAffiche(fiche.identifiant()) + ".json";
    }

    private static void ajouter(List<String> erreurs, SourceEditoriale source, String champ, String message) {
        String identifiant = ValidateurSujets.identifiantAffiche(source.identifiant());
        erreurs.add(SourceEditoriale.RESSOURCE + " : source « " + identifiant + " » : champ « " + champ + " » : "
                + message);
    }
}
