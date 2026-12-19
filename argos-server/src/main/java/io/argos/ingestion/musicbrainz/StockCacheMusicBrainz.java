package io.argos.ingestion.musicbrainz;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Cache des réponses de MusicBrainz en base (table {@code cache_musicbrainz}, DATA-0056) : une ligne par identifiant et par
 * ressource, remplacée à chaque écriture. La table n'a pas de données de compte ; la règle {@link ConservationCacheMusicBrainz}
 * la purge.
 */
@ApplicationScoped
public class StockCacheMusicBrainz implements CacheMusicBrainz {

    @Inject
    Jdbc jdbc;

    @Override
    public Optional<String> lire(String mbid, String ressource, Instant limite) {
        return jdbc.unique("SELECT reponse FROM cache_musicbrainz WHERE mbid = ? AND ressource = ? AND lu_le >= ?",
                Jdbc.parametres(mbid, ressource, Conversions.utc(limite)), resultat -> resultat.getString(1));
    }

    @Override
    @Transactional
    public void ecrire(String mbid, String ressource, String reponse, Instant instant) {
        jdbc.modifier("""
                INSERT INTO cache_musicbrainz (id, mbid, ressource, reponse, lu_le) VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (mbid, ressource) DO UPDATE SET reponse = EXCLUDED.reponse, lu_le = EXCLUDED.lu_le
                """, Jdbc.parametres(UUID.randomUUID(), mbid, ressource, reponse, Conversions.utc(instant)));
    }
}
