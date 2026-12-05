package io.argos.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.concurrent.CompletionException;

import org.junit.jupiter.api.Test;

/**
 * Erreurs des observateurs asynchrones (EXP-28) : celles que le conteneur CDI enveloppe dans une
 * {@link CompletionException}, en cause pour un observateur, en erreurs supprimées pour plusieurs.
 */
class PublicationAsynchroneTest {

    @Test
    void erreurDUnObservateurEnCause() {
        IllegalArgumentException erreur = new IllegalArgumentException("observateur en échec");

        assertEquals(List.of(erreur), PublicationAsynchrone.erreursDesObservateurs(new CompletionException(erreur)));
    }

    @Test
    void erreursDePlusieursObservateursEnErreursSupprimees() {
        IllegalArgumentException premiere = new IllegalArgumentException("premier observateur");
        IllegalStateException seconde = new IllegalStateException("second observateur");
        CompletionException enveloppe = new CompletionException((Throwable) null);
        enveloppe.addSuppressed(premiere);
        enveloppe.addSuppressed(seconde);

        assertEquals(List.of(premiere, seconde), PublicationAsynchrone.erreursDesObservateurs(enveloppe));
    }

    @Test
    void enveloppeSansErreurRendueTelleQuelle() {
        CompletionException enveloppe = new CompletionException((Throwable) null);

        assertEquals(List.of(enveloppe), PublicationAsynchrone.erreursDesObservateurs(enveloppe));
    }

    @Test
    void erreurNonEnveloppeeRendueTelleQuelle() {
        IllegalArgumentException erreur = new IllegalArgumentException("erreur directe");

        assertEquals(List.of(erreur), PublicationAsynchrone.erreursDesObservateurs(erreur));
    }
}
