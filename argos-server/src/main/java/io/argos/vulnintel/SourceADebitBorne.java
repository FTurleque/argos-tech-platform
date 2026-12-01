package io.argos.vulnintel;

import java.time.Instant;
import java.util.Optional;

/**
 * Source d'enrichissement dont le débit est borné : chaque requête se réserve avant {@link #lookup(String)}, et une CVE
 * qui a obtenu une réponse n'est pas réinterrogée pour la même demande ({@link Enricher}).
 */
public interface SourceADebitBorne extends EnrichmentSource {

    /** Réserve une requête ; vide si elle est accordée, sinon l'instant à partir duquel une requête le sera. */
    Optional<Instant> reserver();
}
