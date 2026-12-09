package io.argos.entites;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.ingestion.musicbrainz.ClientMusicBrainz;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Genre;
import io.argos.ingestion.musicbrainz.ErreurMusicBrainz;

/**
 * MusicBrainz pour les ports du module : recherche d'artistes et de labels par nom ({@link RechercheExterne}, ENT-12) et
 * résolution d'un identifiant {@code mb-artiste} ou {@code mb-label} en copie locale ({@link ResolutionEntites}, ENT-01).
 *
 * <p>L'indice de désambiguïsation d'un résultat donne son type (personne, groupe…), son pays, ses années d'activité et la
 * mention de désambiguïsation de MusicBrainz quand elle existe (ENT-12-S3). Une source qui ne répond pas, ou qui n'a pas de
 * contact configuré, fait restituer les fiches locales seules (ENT-02-S2) ; une résolution qui échoue, quelle qu'en soit la
 * cause, ne donne pas de fiche : l'entité n'est pas copiée et sera résolue au prochain suivi. La copie garde l'identifiant
 * courant de MusicBrainz sous la clé {@value #CLE_EXTERNE} : un identifiant fusionné redirige vers lui.
 */
@ApplicationScoped
class SourceMusicBrainz implements RechercheExterne, ResolutionEntites {

    /** Clé de l'identifiant courant de MusicBrainz dans les identifiants externes de la copie locale. */
    static final String CLE_EXTERNE = "musicbrainz";

    private static final Logger LOG = Logger.getLogger(SourceMusicBrainz.class);
    private static final Map<String, String> TYPES = Map.of("Person", "personne", "Group", "groupe", "Orchestra", "orchestre",
            "Choir", "chœur", "Character", "personnage");

    @Inject
    ClientMusicBrainz client;

    @Override
    public boolean concerne(TypeEntite type) {
        return type == null || type.musical();
    }

    @Override
    public List<CandidatExterne> chercher(String texte, TypeEntite type) throws RechercheExterneIndisponibleException {
        if (!concerne(type)) {
            return List.of();
        }
        List<Genre> genres = type == null ? List.of(Genre.ARTISTE, Genre.LABEL)
                : List.of(type == TypeEntite.ARTISTE ? Genre.ARTISTE : Genre.LABEL);
        List<CandidatExterne> candidats = new ArrayList<>();
        ErreurMusicBrainz derniere = null;
        int echecs = 0;
        for (Genre genre : genres) {
            try {
                client.chercher(genre, texte).forEach(resultat -> candidat(genre, resultat).ifPresent(candidats::add));
            } catch (ErreurMusicBrainz indisponible) {
                derniere = indisponible;
                echecs++;
            }
        }
        if (echecs == genres.size()) {
            throw new RechercheExterneIndisponibleException("MusicBrainz : " + derniere.motif(), derniere);
        }
        return candidats;
    }

    @Override
    public Optional<FicheEntite> resoudre(IdentifiantEntite identifiant) {
        if (!identifiant.source().musicale()) {
            return Optional.empty();
        }
        Genre genre = identifiant.source() == SourceEntite.MB_ARTISTE ? Genre.ARTISTE : Genre.LABEL;
        try {
            DonneesMusicBrainz.Identite identite = client.identiteEnLigne(genre, identifiant.valeur());
            return Optional.of(new FicheEntite(identite.nom(), identite.alias(), Map.of(CLE_EXTERNE, identite.mbid())));
        } catch (ErreurMusicBrainz indisponible) {
            LOG.infof("résolution de %s : MusicBrainz sans fiche (%s)", identifiant.texte(), indisponible.motif());
            return Optional.empty();
        }
    }

    private static Optional<CandidatExterne> candidat(Genre genre, DonneesMusicBrainz.Resultat resultat) {
        SourceEntite source = genre == Genre.ARTISTE ? SourceEntite.MB_ARTISTE : SourceEntite.MB_LABEL;
        return IdentifiantEntite.analyser(source.code() + ":" + resultat.mbid())
                .map(identifiant -> new CandidatExterne(identifiant, resultat.nom(), indice(genre, resultat)));
    }

    /** Type, pays, années d'activité et désambiguïsation, séparés par « · » ; les éléments absents sont omis. */
    static String indice(Genre genre, DonneesMusicBrainz.Resultat resultat) {
        List<String> parties = new ArrayList<>();
        parties.add(genre == Genre.LABEL ? "label" : TYPES.getOrDefault(resultat.type(), "artiste"));
        parties.add(resultat.pays());
        parties.add(annees(resultat.debut(), resultat.fin()));
        parties.add(resultat.desambiguisation());
        return String.join(" · ", parties.stream().filter(partie -> !partie.isEmpty()).toList());
    }

    private static String annees(String debut, String fin) {
        if (debut.isEmpty()) {
            return fin.isEmpty() ? "" : "jusqu'en " + fin;
        }
        return fin.isEmpty() ? "depuis " + debut : debut + "–" + fin;
    }
}
