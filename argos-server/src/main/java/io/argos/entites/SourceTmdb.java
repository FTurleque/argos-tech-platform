package io.argos.entites;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.ingestion.tmdb.ClientTmdb;
import io.argos.ingestion.tmdb.DonneesTmdb;
import io.argos.ingestion.tmdb.ErreurTmdb;
import io.argos.ingestion.tmdb.TypeTmdb;

/**
 * TMDB pour les ports du module : recherche d'entités par nom ({@link RechercheExterne}, ENT-02) et résolution d'un
 * identifiant {@code tmdb-*} en copie locale ({@link ResolutionEntites}, ENT-01). La recherche multiple de TMDB rend des
 * films, des séries et des personnes ; les collections et les sociétés se suivent par l'univers qui les cite.
 *
 * <p>Une source qui ne répond pas fait restituer les fiches locales seules (ENT-02-S2) ; une résolution qui échoue, quelle
 * qu'en soit la cause, ne donne pas de fiche : l'entité n'est pas copiée et sera résolue au prochain suivi.
 */
@ApplicationScoped
class SourceTmdb implements RechercheExterne, ResolutionEntites {

    private static final Logger LOG = Logger.getLogger(SourceTmdb.class);

    @Inject
    ClientTmdb client;

    @Override
    public boolean concerne(TypeEntite type) {
        return type == null || recherchable(type);
    }

    @Override
    public List<CandidatExterne> chercher(String texte, TypeEntite type) throws RechercheExterneIndisponibleException {
        if (!concerne(type)) {
            return List.of();
        }
        try {
            return client.chercher(texte).stream().map(SourceTmdb::candidat).flatMap(Optional::stream)
                    .filter(candidat -> type == null || candidat.identifiant().source().type() == type).toList();
        } catch (ErreurTmdb indisponible) {
            throw new RechercheExterneIndisponibleException("TMDB : " + indisponible.motif(), indisponible);
        }
    }

    @Override
    public Optional<FicheEntite> resoudre(IdentifiantEntite identifiant) {
        Optional<TypeTmdb> type = type(identifiant.source());
        if (type.isEmpty()) {
            return Optional.empty();
        }
        try {
            DonneesTmdb.Nom nom = client.nom(type.get(), Long.parseLong(identifiant.valeur()));
            return Optional.of(new FicheEntite(nom.nom(), nom.alias(), Map.of("tmdb", identifiant.valeur())));
        } catch (ErreurTmdb indisponible) {
            LOG.infof("résolution de %s : TMDB sans fiche (%s)", identifiant.texte(), indisponible.motif());
            return Optional.empty();
        }
    }

    private static boolean recherchable(TypeEntite type) {
        return type == TypeEntite.FILM || type == TypeEntite.SERIE || type == TypeEntite.PERSONNE;
    }

    private static Optional<CandidatExterne> candidat(DonneesTmdb.Resultat resultat) {
        SourceEntite source = switch (resultat.type()) {
            case FILM -> SourceEntite.TMDB_FILM;
            case SERIE -> SourceEntite.TMDB_SERIE;
            case PERSONNE -> SourceEntite.TMDB_PERSONNE;
            default -> null;
        };
        if (source == null) {
            return Optional.empty();
        }
        return IdentifiantEntite.analyser(source.code() + ":" + resultat.id())
                .map(identifiant -> new CandidatExterne(identifiant, resultat.nom(), resultat.indice()));
    }

    private static Optional<TypeTmdb> type(SourceEntite source) {
        return switch (source) {
            case TMDB_FILM -> Optional.of(TypeTmdb.FILM);
            case TMDB_SERIE -> Optional.of(TypeTmdb.SERIE);
            case TMDB_PERSONNE -> Optional.of(TypeTmdb.PERSONNE);
            case TMDB_COLLECTION -> Optional.of(TypeTmdb.COLLECTION);
            case TMDB_SOCIETE -> Optional.of(TypeTmdb.SOCIETE);
            case TMDB_FOURNISSEUR, UNIVERS, MEDIA, MB_ARTISTE, MB_LABEL -> Optional.empty();
        };
    }
}
