package io.argos.entites;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.catalog.TexteComparable;
import io.argos.catalog.univers.CatalogueUnivers;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Registre des entités suivies (ENT-01, ADR-0045) : tient la copie locale minimale de chaque entité désignée par un
 * identifiant {@code <source>:<identifiant>}, et la crée à la première résolution auprès des sources branchées
 * ({@link ResolutionEntites}).
 *
 * <p>La copie ne porte aucune donnée de compte : elle se lit et s'écrit sous le rôle technique, sans contexte
 * utilisateur. Aucune transaction n'est ouverte autour de l'interrogation d'une source externe.
 */
@ApplicationScoped
public class RegistreEntites {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, String>> IDENTIFIANTS = new TypeReference<>() {
    };

    /** Nombre de comptes à partir duquel un nombre se restitue ; appliqué par la base (INV-3). */
    static final int SEUIL_COMPTES = 5;

    private static final String COLONNES = "identifiant, nom, alias, identifiants_externes::text, mis_a_jour_le";

    @Inject
    Jdbc jdbc;

    @Inject
    Clock horloge;

    @Inject
    @Any
    Instance<ResolutionEntites> sources;

    @Inject
    CatalogueUnivers catalogue;

    @Inject
    LiensEntites liens;

    /** Copie locale de l'entité, vide si elle n'a jamais été résolue sur l'instance. */
    public Optional<Entite> trouver(IdentifiantEntite identifiant) {
        return jdbc.unique("SELECT " + COLONNES + " FROM entite WHERE identifiant = ?",
                Jdbc.parametres(identifiant.texte()), RegistreEntites::lire);
    }

    /**
     * Copie locale de l'entité ; à défaut, la fiche donnée par la première source branchée qui la connaît, copiée
     * localement avec la date de mise à jour de l'horloge. Vide si ni la copie ni aucune source ne la connaît.
     */
    public Optional<Entite> resoudre(IdentifiantEntite identifiant) {
        Optional<Entite> locale = trouver(identifiant);
        if (locale.isPresent()) {
            return locale;
        }
        for (ResolutionEntites source : sources) {
            Optional<FicheEntite> fiche = source.resoudre(identifiant);
            if (fiche.isPresent()) {
                return Optional.of(copier(identifiant, fiche.get()));
            }
        }
        return Optional.empty();
    }

    /**
     * Nom de chaque entité de la liste qui a une copie locale, lus en une requête ; une entité sans copie est absente.
     */
    public Map<IdentifiantEntite, String> noms(Collection<IdentifiantEntite> identifiants) {
        Map<IdentifiantEntite, String> noms = new LinkedHashMap<>();
        if (identifiants.isEmpty()) {
            return noms;
        }
        List<String> textes = identifiants.stream().map(IdentifiantEntite::texte).toList();
        Map<String, String> parTexte = new HashMap<>();
        jdbc.lister("SELECT identifiant, nom FROM entite WHERE identifiant = ANY (?)",
                Jdbc.parametres(new Jdbc.Tableau("text", textes)),
                ligne -> parTexte.put(ligne.getString(1), ligne.getString(2)));
        identifiants.stream().filter(identifiant -> parTexte.containsKey(identifiant.texte()))
                .forEach(identifiant -> noms.put(identifiant, parTexte.get(identifiant.texte())));
        return noms;
    }

    /**
     * Entités que désigne l'identifiant d'un suivi : l'entité elle-même, puis ce qu'elle regroupe. Un univers regroupe les
     * membres de sa fiche et les œuvres observées de ces membres ; une collection ou une société, ses œuvres observées ; une
     * personne, les œuvres où elle est créditée pour l'une des fonctions données (ENT-07). Un média, une œuvre, une série ou
     * un fournisseur ne regroupe rien. Chaque appel relit la fiche : une liste corrigée s'applique à la lecture suivante.
     *
     * @param fonctions fonctions retenues pour une personne ; ignorées pour les autres entités
     */
    public List<IdentifiantEntite> deplier(IdentifiantEntite identifiant, Set<FonctionPersonne> fonctions) {
        Set<IdentifiantEntite> deplies = new LinkedHashSet<>();
        deplies.add(identifiant);
        deplies.addAll(regroupees(identifiant, fonctions));
        return List.copyOf(deplies);
    }

    private List<IdentifiantEntite> regroupees(IdentifiantEntite identifiant, Set<FonctionPersonne> fonctions) {
        return switch (identifiant.source()) {
            case UNIVERS -> membresEtOeuvres(identifiant);
            case TMDB_PERSONNE -> liens.enfants(List.of(identifiant), fonctions.stream().map(Enum::name).toList());
            case TMDB_COLLECTION, TMDB_SOCIETE -> liens.enfants(List.of(identifiant), List.of(""));
            case TMDB_FILM, TMDB_SERIE, TMDB_FOURNISSEUR, MEDIA, MB_ARTISTE, MB_LABEL -> List.of();
        };
    }

    private List<IdentifiantEntite> membresEtOeuvres(IdentifiantEntite univers) {
        List<IdentifiantEntite> membres = catalogue.trouver(univers.valeur()).stream()
                .flatMap(fiche -> fiche.membres().stream())
                .flatMap(membre -> IdentifiantEntite.analyser(membre.entite()).stream()).toList();
        List<IdentifiantEntite> resultat = new ArrayList<>(membres);
        resultat.addAll(liens.enfants(membres, List.of("")));
        return resultat;
    }

    /**
     * Nombre de comptes qui suivent chaque univers ou média de la liste, seulement à partir de {@value #SEUIL_COMPTES}
     * (ENT-11) : la base applique le seuil et ne rend aucune ligne sous lui, ni pour une personne, une œuvre ou une société.
     * Une entité absente du résultat n'a pas de nombre à restituer.
     */
    public Map<IdentifiantEntite, Integer> nombreDeSuiveurs(Collection<IdentifiantEntite> identifiants) {
        Map<IdentifiantEntite, Integer> nombres = new LinkedHashMap<>();
        if (identifiants.isEmpty()) {
            return nombres;
        }
        Map<String, Integer> parTexte = new HashMap<>();
        jdbc.lister("SELECT identifiant, comptes FROM argos_suiveurs_entites(?)", Jdbc.parametres(new Jdbc.Tableau("text",
                identifiants.stream().map(IdentifiantEntite::texte).toList())),
                ligne -> parTexte.put(ligne.getString(1), ligne.getInt(2)));
        identifiants.stream().filter(identifiant -> parTexte.containsKey(identifiant.texte()))
                .forEach(identifiant -> nombres.put(identifiant, parTexte.get(identifiant.texte())));
        return nombres;
    }

    /**
     * Date du passage des entités qu'un abonnement désigne, actif ou suspendu : le délai de conservation d'une entité
     * court depuis le dernier passage qui l'a vue suivie.
     *
     * @return nombre d'entités datées
     */
    public int rafraichirSuivies(Instant instant) {
        return jdbc.unique("SELECT argos_marquer_entites_suivies(?)", Jdbc.parametres(Conversions.utc(instant)),
                ligne -> ligne.getInt(1)).orElse(0);
    }

    /**
     * Écrit la copie avec son nom et ses alias normalisés (ENT-21) ; deux premières résolutions simultanées donnent la même
     * copie, la première écrite.
     */
    private Entite copier(IdentifiantEntite identifiant, FicheEntite fiche) {
        jdbc.modifier("""
                INSERT INTO entite (identifiant, source, type, nom, alias, nom_normalise, alias_normalises, identifiants_externes,
                    mis_a_jour_le, suivie_le)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?)
                ON CONFLICT (identifiant) DO NOTHING
                """, Jdbc.parametres(identifiant.texte(), identifiant.source().code(), identifiant.source().type().name(),
                fiche.nom(), new Jdbc.Tableau("text", fiche.alias()), TexteComparable.normaliser(fiche.nom()),
                new Jdbc.Tableau("text", NomsNormalises.alias(fiche.alias())), serialiser(fiche.identifiantsExternes()),
                Conversions.utc(horloge.instant()), Conversions.utc(horloge.instant())));
        return trouver(identifiant).orElseThrow(() -> new IllegalStateException("copie de l'entité absente après écriture : "
                + identifiant.texte()));
    }

    private static Entite lire(ResultSet ligne) throws SQLException {
        String texte = ligne.getString(1);
        IdentifiantEntite identifiant = IdentifiantEntite.analyser(texte).orElseThrow(
                () -> new IllegalStateException("identifiant d'entité illisible en base : " + texte));
        List<String> alias = new ArrayList<>(Arrays.asList((String[]) ligne.getArray(3).getArray()));
        return new Entite(identifiant, ligne.getString(2), List.copyOf(alias), deserialiser(ligne.getString(4)),
                Conversions.instant(ligne, 5));
    }

    private static String serialiser(Map<String, String> identifiants) {
        try {
            return MAPPER.writeValueAsString(identifiants);
        } catch (JsonProcessingException erreur) {
            throw new IllegalStateException("sérialisation des identifiants externes impossible", erreur);
        }
    }

    private static Map<String, String> deserialiser(String document) {
        try {
            return Map.copyOf(MAPPER.readValue(document, IDENTIFIANTS));
        } catch (JsonProcessingException erreur) {
            throw new IllegalStateException("identifiants externes illisibles en base", erreur);
        }
    }
}
