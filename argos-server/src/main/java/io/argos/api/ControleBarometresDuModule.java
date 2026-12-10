package io.argos.api;

import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.catalog.territoire.CatalogueTerritoires;
import io.argos.emploi.IdentifiantBarometre;
import io.argos.emploi.ReferentielMetiers;
import io.argos.workspace.subscription.ControleBarometres;
import io.argos.workspace.subscription.SubscriptionRequest;

/**
 * Contrôle des filtres {@code BAROMETRE} d'un abonnement (ABO-12) : le module {@code workspace} ne dépend ni de {@code emploi}
 * ni de {@code catalog} pour les territoires ; ce pont est porté par la couche {@code api}, qui dépend des trois. Le refus
 * n'est jamais écrit dans un journal par ce contrôle : il ne fait que le rendre à l'appelant (EMP-09).
 */
@ApplicationScoped
public class ControleBarometresDuModule implements ControleBarometres {

    @Inject
    ReferentielMetiers metiers;

    @Inject
    CatalogueTerritoires territoires;

    @Override
    public Optional<String> refus(SubscriptionRequest.Filter filtre) {
        Optional<IdentifiantBarometre> identifiant = IdentifiantBarometre.analyser(filtre.value());
        if (identifiant.isEmpty()) {
            return Optional.of(formeRefusee(filtre.value()));
        }
        return refus(identifiant.get());
    }

    /** Refus d'un baromètre bien formé dont le métier ou le territoire n'existe pas, vide sinon. */
    Optional<String> refus(IdentifiantBarometre identifiant) {
        if (!metiers.connu(identifiant.codeRome())) {
            return Optional.of("métier inconnu : " + identifiant.codeRome());
        }
        if (!territoires.connu(identifiant.territoire())) {
            return Optional.of("territoire inconnu : " + identifiant.territoire());
        }
        return Optional.empty();
    }

    /** Raison d'une valeur mal formée : un territoire hors de France se dit tel quel (EMP-03-S2). */
    private static String formeRefusee(String valeur) {
        int separateur = valeur.indexOf(IdentifiantBarometre.SEPARATEUR);
        if (separateur >= 0 && !IdentifiantBarometre.territoireBienForme(valeur.substring(separateur + 1))) {
            return "seuls les territoires de France sont disponibles (FR, REG-<code>, DEP-<code>)";
        }
        return "valeur mal formée : <code ROME>:<territoire> attendu";
    }
}
