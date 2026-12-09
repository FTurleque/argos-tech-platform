package io.argos.api;

import java.util.List;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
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
import io.argos.catalog.territoire.Territoire;
import io.argos.commun.Page;
import io.argos.commun.securite.Caller;
import io.argos.commun.securite.LimiteDebitAtteinte;
import io.argos.commun.securite.LimiteurDebit;
import io.argos.emploi.ReferentielMetiers;
import io.quarkus.security.Authenticated;

/**
 * Baromètres du marché du travail (EMP-02, EMP-03, EMP-07) : métiers du ROME, territoires de France, suivi d'un baromètre par
 * l'appelant. Aucun droit n'est tiré d'un baromètre (ABO-05) : toute personne connectée cherche un métier et gère ses propres
 * suivis ; un suivi est un abonnement personnel, jamais un abonnement d'équipe, et n'est visible que de son propriétaire.
 */
@Path("/api/v1/emploi")
@Tag(name = "Emploi")
@Authenticated
@Produces(MediaType.APPLICATION_JSON)
public class BarometresResource {

    /**
     * Baromètre à suivre.
     *
     * @param codeRome   code ROME du métier, par exemple {@code M1805}
     * @param territoire {@code FR}, {@code REG-<code>} ou {@code DEP-<code>}
     */
    @Schema(name = "DemandeBarometre", description = "Métier du ROME et territoire de France à suivre")
    public record DemandeBarometre(
            @Schema(description = "Code ROME du métier, une lettre majuscule et quatre chiffres", examples = "M1805")
            String codeRome,
            @Schema(description = "Territoire de France : FR, REG-<code> ou DEP-<code>", examples = "DEP-69")
            String territoire) {
    }

    @Inject
    Access access;

    @Inject
    SuiviDesBarometres suivi;

    @ConfigProperty(name = "argos.emploi.debit.requetes-par-minute", defaultValue = "60")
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
    @Path("/metiers")
    @Operation(summary = "Cherche un métier du ROME par intitulé ou appellation, sans tenir compte de la casse ni des accents, "
            + "trié par code")
    @APIResponse(responseCode = "200", description = "Page de métiers au format commun des listes")
    @APIResponse(responseCode = "400", description = "Texte absent, de moins de 2 ou de plus de 100 caractères (DONNEE_INVALIDE)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Page<ReferentielMetiers.Metier> metiers(@BeanParam DemandePage demande,
            @Parameter(description = "Texte cherché dans l'intitulé et les appellations, de 2 à 100 caractères")
            @QueryParam("q") String texte) {
        // La limite de débit compte la requête avant la validation de ses paramètres : une requête invalide la consomme.
        Caller caller = appelant();
        return suivi.chercherMetiers(texte, demande.pagination());
    }

    @GET
    @Path("/territoires")
    @Operation(summary = "Territoires de France d'un baromètre : la France entière, les régions et les départements")
    @APIResponse(responseCode = "200", description = "Territoires dont le libellé ou le code contient le texte, la France "
            + "d'abord ; catalogue fixe et borné, sans pagination")
    @APIResponse(responseCode = "400", description = "Texte de plus de 100 caractères (DONNEE_INVALIDE)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public List<Territoire> territoires(
            @Parameter(description = "Texte cherché dans le libellé et le code du territoire") @QueryParam("q") String texte) {
        appelant();
        return suivi.chercherTerritoires(texte);
    }

    @GET
    @Path("/barometres")
    @Operation(summary = "Baromètres que l'appelant suit, triés par métier puis par niveau de territoire")
    @APIResponse(responseCode = "200", description = "Page de baromètres au format commun des listes ; le nombre de personnes "
            + "n'y figure qu'à partir de 5")
    @APIResponse(responseCode = "400", description = "Paramètre page ou size non entier (DONNEE_INVALIDE)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Page<BarometreVue> barometres(@BeanParam DemandePage demande) {
        Caller caller = appelant();
        return suivi.suivis(caller, demande.pagination());
    }

    @POST
    @Path("/barometres")
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Suit un baromètre : abonnement personnel dont l'unique filtre est le couple métier-territoire, "
            + "profil emploi activé")
    @APIResponse(responseCode = "201", description = "Suivi créé ; corps : le baromètre",
            content = @Content(schema = @Schema(implementation = BarometreVue.class)))
    @APIResponse(responseCode = "200", description = "Baromètre déjà suivi ; corps : le baromètre",
            content = @Content(schema = @Schema(implementation = BarometreVue.class)))
    @APIResponse(responseCode = "400", description = "Métier ou territoire absent ou inconnu, ou territoire hors de France "
            + "(DONNEE_INVALIDE, ABONNEMENT_INVALIDE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Response suivre(DemandeBarometre demande) {
        Caller caller = appelant();
        DemandeBarometre saisie = demande == null ? new DemandeBarometre(null, null) : demande;
        SuiviDesBarometres.Suivi resultat = suivi.suivre(caller, saisie.codeRome(), saisie.territoire());
        return Response.status(resultat.cree() ? Response.Status.CREATED : Response.Status.OK).entity(resultat.barometre())
                .build();
    }

    @DELETE
    @Path("/barometres/{barometre}")
    @Operation(summary = "Ne plus suivre le baromètre : supprime l'abonnement personnel, sans désactiver le profil")
    @APIResponse(responseCode = "204", description = "Suivi supprimé, ou aucun suivi")
    @APIResponse(responseCode = "400", description = "Valeur qui n'a pas la forme <code ROME>:<territoire> (DONNEE_INVALIDE)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Response nePlusSuivre(@Parameter(description = "Baromètre : code ROME, deux-points, territoire, par exemple "
            + "M1805:DEP-69") @PathParam("barometre") String barometre) {
        Caller caller = appelant();
        suivi.nePlusSuivre(caller, barometre);
        return Response.noContent().build();
    }
}
