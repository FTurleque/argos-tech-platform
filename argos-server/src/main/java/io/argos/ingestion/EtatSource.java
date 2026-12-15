package io.argos.ingestion;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * État d'une source externe pour l'exploitation : dernière réponse obtenue, dernière erreur et échecs consécutifs. Chaque
 * source en tient un bean, sous-classe qui ne porte que son nom et le type de ses motifs ; {@link #suivre} met l'état à jour
 * autour de chaque appel selon la nature du motif ({@link NatureEchec}).
 *
 * @param <M> motifs d'échec de la source
 */
public abstract class EtatSource<M extends MotifSource> {

    private final Class<M> motifs;
    private Instant derniereReussite;
    private M derniereErreur;
    private int echecsConsecutifs;

    protected EtatSource(Class<M> motifs) {
        this.motifs = motifs;
    }

    /** Compte une réponse de la source : les échecs consécutifs repartent de zéro. */
    public synchronized void reussite(Instant instant) {
        derniereReussite = instant;
        echecsConsecutifs = 0;
    }

    /** Compte un échec de la source. */
    public synchronized void echec(M motif) {
        derniereErreur = motif;
        echecsConsecutifs++;
    }

    public synchronized Optional<Instant> derniereReussite() {
        return Optional.ofNullable(derniereReussite);
    }

    public synchronized Optional<M> derniereErreur() {
        return Optional.ofNullable(derniereErreur);
    }

    public synchronized int echecsConsecutifs() {
        return echecsConsecutifs;
    }

    /**
     * Appelle la source et tient l'état : un résultat compte une réussite ; une erreur de la source de nature
     * {@link NatureEchec#LOCAL} ne change rien, {@link NatureEchec#ABSENCE} compte une réussite, {@link NatureEchec#ECHEC} un
     * échec, remis au journal de l'appelant. L'erreur est relancée telle quelle ; celle d'une autre source ne change pas l'état.
     *
     * @param horloge horloge des instants de réussite
     * @param appel   appel de la source, lecture de la réponse comprise : une réponse illisible est un échec
     * @param journal journalisation d'un échec, propre à la source
     */
    public <T> T suivre(Clock horloge, Supplier<T> appel, Consumer<M> journal) {
        try {
            T resultat = appel.get();
            reussite(horloge.instant());
            return resultat;
        } catch (ErreurSource erreur) {
            if (motifs.isInstance(erreur.motif())) {
                noter(horloge, motifs.cast(erreur.motif()), journal);
            }
            throw erreur;
        }
    }

    private void noter(Clock horloge, M motif, Consumer<M> journal) {
        switch (motif.nature()) {
            case LOCAL -> {
                // aucune requête n'est partie : la source n'a rien dit
            }
            case ABSENCE -> reussite(horloge.instant());
            case ECHEC -> {
                echec(motif);
                journal.accept(motif);
            }
        }
    }
}
