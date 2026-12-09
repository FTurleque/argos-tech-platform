package io.argos.api;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import io.argos.api.security.Access;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;
import io.argos.commun.securite.LimiteDebitAtteinte;
import io.argos.commun.securite.LimiteurDebit;
import io.quarkus.security.Authenticated;

/**
 * Catalogue des sujets suivables et suivi d'un sujet par l'appelant (SUJ-02 à SUJ-06, ABO-10). Aucun droit n'est tiré
 * d'un sujet (ABO-05) : toute personne connectée consulte le catalogue et gère ses propres suivis ; le suivi d'un sujet
 * est un abonnement personnel, jamais un abonnement d'équipe.
 */
@Path("/api/v1/sujets")
@Tag(name = "Sujets")
@Authenticated
@Produces(MediaType.APPLICATION_JSON)
public class SujetsResource {

    /** Longueur maximale du texte cherché. */
    static final int RECHERCHE_MAX = 100;

    /** Paramètres de la liste : filtres du catalogue, puis page et taille (ADR-0040). */
    public static class DemandeSujets extends DemandePage {

        @Parameter(description = "Catégorie du catalogue, par exemple developpement")
        @QueryParam("categorie")
        String categorie;

        @Parameter(description = "Texte cherché dans le libellé, la description et les mots-clés (sans casse ni accent), "
                + "au plus " + RECHERCHE_MAX + " caractères")
        @QueryParam("q")
        String texte;

        @Parameter(description = "true : seulement les sujets que l'appelant suit ou que son équipe inclut",
                schema = @Schema(type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.BOOLEAN))
        @QueryParam("suivis")
        String suivis;

        boolean suivisSeulement() {
            if (suivis == null || suivis.isBlank() || "false".equalsIgnoreCase(suivis.strip())) {
                return false;
            }
            if ("true".equalsIgnoreCase(suivis.strip())) {
                return true;
            }
            throw new DonneeInvalide("DONNEE_INVALIDE", "Le paramètre « suivis » doit valoir true ou false.", "suivis");
        }

        String texteCherche() {
            if (texte != null && texte.strip().length() > RECHERCHE_MAX) {
                throw new DonneeInvalide("DONNEE_INVALIDE", "Le paramètre « q » dépasse " + RECHERCHE_MAX + " caractères.", "q");
            }
            return texte;
        }
    }

    @Inject
    Access access;

    @Inject
    SuiviDesSujets suivi;

    @ConfigProperty(name = "argos.sujets.debit.requetes-par-minute", defaultValue = "60")
    int requetesParMinute;

    private LimiteurDebit limiteur;

    @PostConstruct
    void initialiser() {
        limiteur = new LimiteurDebit(requetesParMinute);
    }

    private Caller appelant() {
        Caller caller = access.authenticated();
        if (!limiteur.admettre(caller.accountId())) {
            throw new LimiteDebitAtteinte();
        }
        return caller;
    }

    @GET
    @Operation(summary = "Catalogue des sujets suivables, avec l'état de suivi de l'appelant (SUIVI, INCLUS, NON_SUIVI) "
            + "et les indicateurs de chaque sujet, trié par libellé puis identifiant")
    @APIResponse(responseCode = "200", description = "Page du catalogue au format commun des listes")
    @APIResponse(responseCode = "400", description = "Paramètre invalide (DONNEE_INVALIDE)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Page<SujetVue> catalogue(@BeanParam DemandeSujets demande) {
        // La limite de débit compte la requête avant la validation de ses paramètres : une requête invalide la consomme.
        Caller caller = appelant();
        Pagination pagination = demande.pagination();
        boolean suivisSeulement = demande.suivisSeulement();
        String texte = demande.texteCherche();
        return suivi.catalogue(caller, demande.categorie, texte, suivisSeulement, pagination);
    }

    @POST
    @Path("/{id}/suivi")
    @Operation(summary = "Suit le sujet : abonnement personnel dont l'unique filtre est le sujet, profil du sujet activé")
    @APIResponse(responseCode = "201", description = "Suivi créé ; corps : le sujet",
            content = @Content(schema = @Schema(implementation = SujetVue.class)))
    @APIResponse(responseCode = "200", description = "Sujet déjà suivi ; corps : le sujet",
            content = @Content(schema = @Schema(implementation = SujetVue.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "404", description = "Sujet inconnu du catalogue")
    @APIResponse(responseCode = "409", description = "Sujet inclus par un abonnement d'équipe (SUJET_INCLUS)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Response suivre(@PathParam("id") String id) {
        Caller caller = appelant();
        try {
            SuiviDesSujets.Suivi resultat = suivi.suivre(caller, id);
            return Response.status(resultat.cree() ? Response.Status.CREATED : Response.Status.OK)
                    .entity(resultat.sujet()).build();
        } catch (SuiviDesSujets.SujetInclus inclus) {
            return Response.status(Response.Status.CONFLICT).type(MediaType.APPLICATION_JSON)
                    .entity(new Erreur("SUJET_INCLUS", inclus.getMessage(), "id")).build();
        }
    }

    @DELETE
    @Path("/{id}/suivi")
    @Operation(summary = "Ne plus suivre le sujet : supprime l'abonnement personnel au sujet, sans désactiver le profil")
    @APIResponse(responseCode = "204", description = "Suivi supprimé, ou aucun suivi")
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "404", description = "Sujet inconnu du catalogue")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Response nePlusSuivre(@PathParam("id") String id) {
        Caller caller = appelant();
        suivi.nePlusSuivre(caller, id);
        return Response.noContent().build();
    }
}
