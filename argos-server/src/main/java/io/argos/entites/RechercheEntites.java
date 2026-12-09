package io.argos.entites;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.catalog.TexteComparable;
import io.argos.catalog.media.CatalogueMedias;
import io.argos.catalog.univers.CatalogueUnivers;
import io.argos.commun.Jdbc;
import io.argos.observabilite.ErreursImprevues;

/**
 * Recherche d'entités par leur nom (ENT-02) : les copies locales et les fiches locales des médias du catalogue, puis les
 * sources externes branchées ({@link RechercheExterne}). Le texte se compare sans casse ni accent, au nom et aux alias.
 *
 * <p>Une entité trouvée plusieurs fois n'est restituée qu'une fois : le nom est celui de la copie locale, l'indice celui de
 * la source externe, plus précis. Une source externe qui ne répond pas, ou l'absence de source branchée, donne les
 * résultats locaux seuls avec l'indication {@link Reponse#externeIndisponible()} (ENT-02-S2). Noms et indices externes sont
 * des données non fiables : bornés à {@value #LONGUEUR_MAX} caractères, à rendre comme du texte.
 */
@ApplicationScoped
public class RechercheEntites {

    /** Longueur minimale du texte cherché (ENT-02). */
    public static final int TEXTE_MIN = 2;

    /** Longueur maximale du texte cherché. */
    public static final int TEXTE_MAX = 100;

    /** Longueur maximale d'un nom ou d'un indice restitué. */
    static final int LONGUEUR_MAX = 200;

    /** Nombre maximal de candidats gardés par source externe. */
    static final int CANDIDATS_MAX = 200;

    /** Nombre maximal de copies locales parcourues : la conservation borne la table aux entités suivies ou récentes. */
    static final int COPIES_MAX = 5000;

    private static final Logger LOG = Logger.getLogger(RechercheEntites.class);

    /** Entité trouvée, avec son indice de désambiguïsation. */
    public record Resultat(IdentifiantEntite identifiant, String nom, String indice) {
    }

    /**
     * Résultats triés par nom puis identifiant.
     *
     * @param externeIndisponible vrai si aucune source externe n'a répondu : seuls les résultats locaux sont restitués
     */
    public record Reponse(List<Resultat> resultats, boolean externeIndisponible) {
    }

    @Inject
    Jdbc jdbc;

    @Inject
    CatalogueMedias medias;

    @Inject
    CatalogueUnivers univers;

    @Inject
    @Any
    Instance<RechercheExterne> sources;

    /**
     * Entités dont le nom ou un alias contient le texte.
     *
     * @param texte texte cherché, de {@value #TEXTE_MIN} à {@value #TEXTE_MAX} caractères
     * @param type  type demandé, ou {@code null} pour tous
     */
    public Reponse chercher(String texte, TypeEntite type) {
        String cherche = TexteComparable.normaliser(texte);
        Map<IdentifiantEntite, Resultat> trouves = new LinkedHashMap<>();
        copiesLocales(cherche, type).forEach(resultat -> trouves.put(resultat.identifiant(), resultat));
        fichesDeMedias(cherche, type).forEach(resultat -> trouves.putIfAbsent(resultat.identifiant(), resultat));
        fichesDUnivers(cherche, type).forEach(resultat -> trouves.putIfAbsent(resultat.identifiant(), resultat));
        boolean externeIndisponible = ajouterExternes(texte, type, trouves);
        List<Resultat> tries = new ArrayList<>(trouves.values());
        tries.sort(Comparator.comparing((Resultat resultat) -> TexteComparable.normaliser(resultat.nom()))
                .thenComparing(resultat -> resultat.identifiant().texte()));
        return new Reponse(tries, externeIndisponible);
    }

    /** Indice d'une entité connue seulement par sa copie locale, qui ne garde ni métier, ni œuvre, ni année. */
    public static String indiceLocal(TypeEntite type, List<String> alias) {
        if (type == TypeEntite.UNIVERS) {
            return "liste éditoriale";
        }
        if (type == TypeEntite.MEDIA) {
            return "média spécialisé";
        }
        if (!alias.isEmpty()) {
            return limiter("aussi appelé « " + alias.get(0) + " »");
        }
        return type.name().toLowerCase(Locale.ROOT);
    }

    /** Copie locale lue, avec ses alias pour la comparaison. */
    private record Copie(Resultat resultat, List<String> alias) {

        boolean correspond(String cherche) {
            return TexteComparable.normaliser(resultat.nom()).contains(cherche)
                    || alias.stream().anyMatch(autre -> TexteComparable.normaliser(autre).contains(cherche));
        }
    }

    private List<Resultat> copiesLocales(String cherche, TypeEntite type) {
        List<String> codes = type == null ? List.of() : Arrays.stream(SourceEntite.values())
                .filter(source -> source.type() == type).map(SourceEntite::code).toList();
        if (type != null && codes.isEmpty()) {
            return List.of();
        }
        String filtre = type == null ? "" : "WHERE source = ANY (?) ";
        Jdbc.Liaison liaison = type == null ? Jdbc.parametres(COPIES_MAX)
                : Jdbc.parametres(new Jdbc.Tableau("text", codes), COPIES_MAX);
        List<Optional<Copie>> copies = jdbc.lister("SELECT identifiant, nom, alias FROM entite " + filtre
                + "ORDER BY nom, identifiant LIMIT ?", liaison, ligne -> copie(ligne.getString(1), ligne.getString(2),
                        Arrays.asList((String[]) ligne.getArray(3).getArray())));
        return copies.stream().flatMap(Optional::stream).filter(copie -> copie.correspond(cherche)).map(Copie::resultat)
                .toList();
    }

    private static Optional<Copie> copie(String texte, String nom, List<String> alias) {
        return IdentifiantEntite.analyser(texte).map(identifiant -> new Copie(new Resultat(identifiant, limiter(nom),
                indiceLocal(identifiant.source().type(), alias)), alias));
    }

    private List<Resultat> fichesDeMedias(String cherche, TypeEntite type) {
        if (type != null && type != TypeEntite.MEDIA) {
            return List.of();
        }
        return medias.publies().stream()
                .filter(fiche -> TexteComparable.normaliser(fiche.libelle()).contains(cherche)
                        || TexteComparable.normaliser(fiche.identifiant()).contains(cherche))
                .map(fiche -> IdentifiantEntite.analyser(SourceEntite.MEDIA.code() + ":" + fiche.identifiant())
                        .map(identifiant -> new Resultat(identifiant, limiter(fiche.libelle()),
                                indiceLocal(TypeEntite.MEDIA, List.of()))))
                .flatMap(Optional::stream).toList();
    }

    /** Univers publiés dont le libellé, un alias ou l'identifiant contient le texte : trouvés sans source externe (ENT-02-S2). */
    private List<Resultat> fichesDUnivers(String cherche, TypeEntite type) {
        if (type != null && type != TypeEntite.UNIVERS) {
            return List.of();
        }
        return univers.publies().stream()
                .filter(fiche -> Stream.concat(Stream.of(fiche.libelle(), fiche.identifiant()), fiche.alias().stream())
                        .anyMatch(nom -> TexteComparable.normaliser(nom).contains(cherche)))
                .map(fiche -> IdentifiantEntite.analyser(SourceEntite.UNIVERS.code() + ":" + fiche.identifiant())
                        .map(identifiant -> new Resultat(identifiant, limiter(fiche.libelle()),
                                indiceLocal(TypeEntite.UNIVERS, List.of()))))
                .flatMap(Optional::stream).toList();
    }

    /**
     * Ajoute les résultats des sources externes qui cherchent le type demandé ; rend vrai si aucune de celles-ci n'a
     * répondu. Une source qui ne répond pas, ou qui échoue de façon imprévue, est écartée sans perdre les résultats déjà
     * réunis ni celles qui suivent ; l'erreur imprévue est journalisée avec sa cause.
     */
    private boolean ajouterExternes(String texte, TypeEntite type, Map<IdentifiantEntite, Resultat> trouves) {
        ErreursImprevues imprevues = new ErreursImprevues();
        boolean repondu = false;
        boolean interrogee = false;
        for (RechercheExterne source : sources) {
            if (!source.concerne(type)) {
                continue;
            }
            interrogee = true;
            Optional<List<CandidatExterne>> candidats = imprevues.isolerAvecRepli(LOG,
                    "recherche d'entités : source " + source.getClass().getSimpleName(), () -> interroger(source, texte, type),
                    erreur -> Optional.empty());
            candidats.ifPresent(liste -> liste.forEach(candidat -> retenir(trouves, candidat)));
            repondu |= candidats.isPresent();
        }
        return interrogee && !repondu;
    }

    /** Candidats du type demandé, dans la limite de {@value #CANDIDATS_MAX} ; vide si la source ne répond pas. */
    private static Optional<List<CandidatExterne>> interroger(RechercheExterne source, String texte, TypeEntite type) {
        try {
            return Optional.of(source.chercher(texte, type).stream()
                    .filter(candidat -> type == null || candidat.identifiant().source().type() == type)
                    .limit(CANDIDATS_MAX).toList());
        } catch (RechercheExterneIndisponibleException indisponible) {
            LOG.warnf("recherche d'entités : source %s indisponible (%s)", source.getClass().getSimpleName(),
                    indisponible.getMessage());
            return Optional.empty();
        }
    }

    private static void retenir(Map<IdentifiantEntite, Resultat> trouves, CandidatExterne candidat) {
        Resultat existant = trouves.get(candidat.identifiant());
        String nom = existant == null ? limiter(candidat.nom()) : existant.nom();
        trouves.put(candidat.identifiant(), new Resultat(candidat.identifiant(), nom, limiter(candidat.indice())));
    }

    private static String limiter(String texte) {
        if (texte == null) {
            return "";
        }
        String propre = texte.strip();
        return propre.length() <= LONGUEUR_MAX ? propre : propre.substring(0, LONGUEUR_MAX);
    }
}
