package io.argos.api;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import org.jboss.resteasy.reactive.ResponseStatus;

import io.argos.api.security.Access;
import io.argos.commun.DonneeInvalide;
import io.argos.entites.IdentifiantEntite;
import io.argos.entites.SignalementsEntites;

/**
 * Entités suivies : signalement « hors sujet » du rattachement d'un article à une entité (ENT-09-S3, S4), réservé à
 * l'exploitant. Le droit est vérifié avant la lecture de la demande.
 */
@Path("/api/v1/entites")
@Tag(name = "Entités suivies")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class EntitesResource {

    /** Statut HTTP d'un signalement enregistré. */
    private static final int CREE = 201;

    /** Longueur maximale du motif d'un signalement, comme la contrainte de la table. */
    static final int MOTIF_MAX = 200;

    /**
     * Demande de signalement.
     *
     * @param entite  identifiant {@code <source>:<identifiant>} de l'entité à laquelle l'article est rattaché
     * @param element identifiant de l'article rattaché
     * @param motif   raison du signalement, {@value #MOTIF_MAX} caractères au plus ; {@code HORS_SUJET} par défaut
     */
    public record DemandeSignalement(String entite, String element, String motif) {
    }

    @Inject
    Access access;

    @Inject
    SignalementsEntites signalements;

    @POST
    @Path("/signalements")
    @ResponseStatus(CREE)
    @Operation(summary = "Signale hors sujet le rattachement d'un article à une entité (exploitant)")
    @APIResponse(responseCode = "201", description = "Signalement enregistré : son identifiant (le même si le rattachement"
            + " était déjà signalé)")
    @APIResponse(responseCode = "400", description = "Entité, article ou motif mal formé")
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "403", description = "Rôle d'exploitation requis")
    @APIResponse(responseCode = "404", description = "L'article n'est pas rattaché à cette entité")
    public Map<String, UUID> signaler(DemandeSignalement demande) {
        access.operator();
        IdentifiantEntite entite = entite(demande);
        UUID article = article(demande);
        Optional<UUID> id = signalements.signaler(entite, article, motif(demande));
        return Map.of("id", id.orElseThrow(NotFoundException::new));
    }

    private static IdentifiantEntite entite(DemandeSignalement demande) {
        if (demande == null || demande.entite() == null) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "L'entité est obligatoire.", "entite");
        }
        return IdentifiantEntite.analyser(demande.entite()).orElseThrow(
                () -> new DonneeInvalide("DONNEE_INVALIDE", "L'identifiant d'entité est mal formé.", "entite"));
    }

    private static UUID article(DemandeSignalement demande) {
        if (demande.element() == null) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "L'article est obligatoire.", "element");
        }
        try {
            return UUID.fromString(demande.element());
        } catch (IllegalArgumentException illisible) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "L'identifiant d'article est mal formé.", "element");
        }
    }

    private static String motif(DemandeSignalement demande) {
        if (demande.motif() == null) {
            return SignalementsEntites.MOTIF_PAR_DEFAUT;
        }
        String motif = demande.motif().strip();
        if (motif.isEmpty() || motif.length() > MOTIF_MAX || motif.chars().anyMatch(Character::isISOControl)) {
            throw new DonneeInvalide("DONNEE_INVALIDE",
                    "Le motif compte de 1 à " + MOTIF_MAX + " caractères, sans caractère de contrôle.", "motif");
        }
        return motif;
    }
}
