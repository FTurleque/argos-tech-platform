package io.argos.entites;

import java.sql.Array;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.catalog.CatalogueDeFiches;
import io.argos.catalog.TexteComparable;
import io.argos.catalog.media.CatalogueMedias;
import io.argos.catalog.media.FicheMedia;
import io.argos.catalog.univers.CatalogueUnivers;
import io.argos.catalog.univers.FicheUnivers;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Jdbc;
import io.argos.observabilite.ErreursImprevues;

/**
 * Recherche d'entités par leur nom (ENT-02) : les copies locales et les fiches locales des médias du catalogue, puis les
 * sources externes branchées ({@link RechercheExterne}). Le texte se compare sans casse ni accent, au nom et aux alias.
 *
 * <p>Les copies locales se filtrent en base sur leur nom et leurs alias normalisés (ENT-21) : au plus
 * {@value #COPIES_RENDUES_MAX} copies, les premières dans l'ordre de la liste rendue ; au-delà, la réponse l'indique
 * ({@link Reponse#localesIncompletes()}). Une copie que la tâche {@code entites-reprise-noms} n'a pas encore reprise se
 * compare en Java, avec le même résultat (ENT-21-S4). Les fiches publiées du catalogue, normalisées au chargement, ne
 * comptent pas dans cette borne.
 *
 * <p>Une entité trouvée plusieurs fois n'est restituée qu'une fois : le nom est celui de la copie locale, l'indice celui de
 * la source externe, plus précis. Une source externe qui ne répond pas, ou l'absence de source branchée, donne les
 * résultats locaux seuls avec l'indication {@link Reponse#externeIndisponible()} (ENT-02-S2). Noms et indices externes sont
 * des données non fiables : bornés à {@value #LONGUEUR_MAX} caractères, à rendre comme du texte.
 */
@ApplicationScoped
public class RechercheEntites {

    /** Longueur minimale du texte cherché (ENT-02), comptée aussi une fois le texte sans accents (ENT-22). */
    public static final int TEXTE_MIN = 2;

    /** Longueur maximale du texte cherché. */
    public static final int TEXTE_MAX = 100;

    /** Longueur maximale d'un nom ou d'un indice restitué. */
    static final int LONGUEUR_MAX = 200;

    /** Nombre maximal de candidats gardés par source externe. */
    static final int CANDIDATS_MAX = 200;

    /** Nombre maximal de copies locales rendues (ENT-21). */
    static final int COPIES_RENDUES_MAX = 200;

    /** Ordre des copies : nom normalisé puis identifiant, par point de code comme la collation « C » de la requête. */
    private static final Comparator<Copie> ORDRE_DES_COPIES = Comparator
            .comparing(Copie::nomNormalise, RechercheEntites::comparerParPointDeCode)
            .thenComparing(copie -> copie.resultat().identifiant().texte(), RechercheEntites::comparerParPointDeCode);

    private static final Logger LOG = Logger.getLogger(RechercheEntites.class);

    /** Entité trouvée, avec son indice de désambiguïsation. */
    public record Resultat(IdentifiantEntite identifiant, String nom, String indice) {
    }

    /**
     * Résultats triés par nom puis identifiant.
     *
     * @param externeIndisponible vrai si aucune source externe n'a répondu : seuls les résultats locaux sont restitués
     * @param localesIncompletes  vrai si plus de {@value #COPIES_RENDUES_MAX} copies locales correspondent : seules les
     *                            premières sont restituées (ENT-21-S5)
     */
    public record Reponse(List<Resultat> resultats, boolean externeIndisponible, boolean localesIncompletes) {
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
     * @throws DonneeInvalide si le texte comparé, sans accents, compte moins de {@value #TEXTE_MIN} caractères : vide, il
     *                        serait contenu dans tous les noms
     */
    public Reponse chercher(String texte, TypeEntite type) {
        String cherche = TexteComparable.normaliser(texte);
        if (cherche.length() < TEXTE_MIN) {
            throw new DonneeInvalide("DONNEE_INVALIDE",
                    "Le paramètre « q » compte au moins " + TEXTE_MIN + " caractères, accents non comptés.", "q");
        }
        Map<IdentifiantEntite, Resultat> trouves = new LinkedHashMap<>();
        CopiesRetenues copies = copiesLocales(cherche, type);
        copies.resultats().forEach(resultat -> trouves.put(resultat.identifiant(), resultat));
        new FichesDeSource<>(medias, SourceEntite.MEDIA, FicheMedia::identifiant, FicheMedia::libelle)
                .trouvees(cherche, type).forEach(resultat -> trouves.putIfAbsent(resultat.identifiant(), resultat));
        new FichesDeSource<>(univers, SourceEntite.UNIVERS, FicheUnivers::identifiant, FicheUnivers::libelle)
                .trouvees(cherche, type).forEach(resultat -> trouves.putIfAbsent(resultat.identifiant(), resultat));
        boolean externeIndisponible = ajouterExternes(texte, type, trouves);
        List<Resultat> tries = new ArrayList<>(trouves.values());
        tries.sort(Comparator.comparing((Resultat resultat) -> TexteComparable.normaliser(resultat.nom()),
                RechercheEntites::comparerParPointDeCode)
                .thenComparing(resultat -> resultat.identifiant().texte(), RechercheEntites::comparerParPointDeCode));
        return new Reponse(tries, externeIndisponible, copies.incompletes());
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

    /** Copie lue : ses formes normalisées sont nulles tant que la tâche {@code entites-reprise-noms} ne l'a pas reprise. */
    private record CopieLue(String identifiant, String nom, List<String> alias, String nomNormalise) {

        boolean reprise() {
            return nomNormalise != null;
        }

        /** Copie restituable si elle correspond au texte : en base pour une copie reprise, en Java sinon. */
        Optional<Copie> retenue(String cherche) {
            String nomCompare = reprise() ? nomNormalise : NomsNormalises.nom(nom);
            boolean correspond = reprise() || nomCompare.contains(cherche)
                    || NomsNormalises.alias(alias).stream().anyMatch(autre -> autre.contains(cherche));
            return correspond ? IdentifiantEntite.analyser(identifiant).map(trouvee -> new Copie(
                    new Resultat(trouvee, limiter(nom), indiceLocal(trouvee.source().type(), alias)), nomCompare))
                    : Optional.empty();
        }
    }

    /** Copie locale correspondante, avec son nom normalisé pour l'ordre de la borne. */
    private record Copie(Resultat resultat, String nomNormalise) {
    }

    /** Copies locales restituées, et vrai si d'autres correspondent au-delà de {@value #COPIES_RENDUES_MAX}. */
    private record CopiesRetenues(List<Resultat> resultats, boolean incompletes) {
    }

    /**
     * Les {@value #COPIES_RENDUES_MAX} premières copies correspondantes. Une seule instruction, donc un seul instantané,
     * lit au plus {@value #COPIES_RENDUES_MAX} + 1 copies reprises, filtrées en base dans l'ordre de la liste, et les copies
     * pas encore reprises, comparées en Java : une copie que la reprise écrit pendant la recherche est lue une fois.
     */
    private CopiesRetenues copiesLocales(String cherche, TypeEntite type) {
        List<String> codesSources = Arrays.stream(SourceEntite.values())
                .filter(source -> type == null || source.type() == type).map(SourceEntite::code).toList();
        if (codesSources.isEmpty()) {
            return new CopiesRetenues(List.of(), false);
        }
        Jdbc.Tableau parametreSources = new Jdbc.Tableau("text", codesSources);
        List<CopieLue> lues = jdbc.lister("""
                (SELECT identifiant, nom, alias, nom_normalise FROM entite
                WHERE nom_normalise IS NOT NULL AND source = ANY (?)
                    AND (strpos(nom_normalise, ?) > 0 OR EXISTS (SELECT 1 FROM unnest(alias_normalises) AS alias_normalise
                        WHERE strpos(alias_normalise, ?) > 0))
                ORDER BY nom_normalise COLLATE "C", identifiant COLLATE "C" LIMIT ?)
                UNION ALL
                SELECT identifiant, nom, alias, NULL FROM entite WHERE nom_normalise IS NULL AND source = ANY (?)
                """, Jdbc.parametres(parametreSources, cherche, cherche, COPIES_RENDUES_MAX + 1, parametreSources),
                ligne -> new CopieLue(ligne.getString(1), ligne.getString(2), alias(ligne.getArray(3)), ligne.getString(4)));
        long reprisesLues = lues.stream().filter(CopieLue::reprise).count();
        List<Copie> copies = new ArrayList<>(lues.stream().map(lue -> lue.retenue(cherche)).flatMap(Optional::stream)
                .toList());
        copies.sort(ORDRE_DES_COPIES);
        return new CopiesRetenues(copies.stream().limit(COPIES_RENDUES_MAX).map(Copie::resultat).toList(),
                copies.size() > COPIES_RENDUES_MAX || reprisesLues > COPIES_RENDUES_MAX);
    }

    private static List<String> alias(Array colonneAlias) throws SQLException {
        return Arrays.asList((String[]) colonneAlias.getArray());
    }

    /**
     * Ordre par point de code, celui de la collation « C » de PostgreSQL en UTF-8 : {@link String#compareTo} compare des
     * unités UTF-16 et place un caractère hors du plan de base avant un caractère de U+E000 à U+FFFF.
     */
    static int comparerParPointDeCode(String gauche, String droite) {
        return Arrays.compare(gauche.codePoints().toArray(), droite.codePoints().toArray());
    }

    /** Catalogue de fiches publiées, la source qu'il alimente et la lecture de l'identifiant et du libellé d'une fiche. */
    private record FichesDeSource<T>(CatalogueDeFiches<T> catalogue, SourceEntite source,
            Function<T, String> identifiant, Function<T, String> libelle) {

        /** Fiches publiées dont un nom normalisé contient le texte : trouvées sans source externe (ENT-02-S2). */
        List<Resultat> trouvees(String cherche, TypeEntite type) {
            if (type != null && type != source.type()) {
                return List.of();
            }
            return catalogue.publiesNommees().stream()
                    .filter(nommee -> nommee.contient(cherche))
                    .map(CatalogueDeFiches.FicheNommee::fiche)
                    .map(fiche -> IdentifiantEntite.analyser(source.code() + ":" + identifiant.apply(fiche))
                            .map(trouvee -> new Resultat(trouvee, limiter(libelle.apply(fiche)),
                                    indiceLocal(source.type(), List.of()))))
                    .flatMap(Optional::stream).toList();
        }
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
