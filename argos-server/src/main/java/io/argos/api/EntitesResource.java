package io.argos.api;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import io.quarkus.security.Authenticated;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import org.jboss.resteasy.reactive.ResponseStatus;

import io.argos.api.security.Access;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;
import io.argos.commun.securite.LimiteDebitAtteinte;
import io.argos.commun.securite.LimiteurDebit;
import io.argos.entites.IdentifiantEntite;
import io.argos.entites.RechercheEntites;
import io.argos.entites.SignalementsEntites;
import io.argos.entites.TypeEntite;

/**
 * Entités suivies : recherche, détail, suivi et fin de suivi par toute personne connectée (ENT-02, ENT-03, ENT-11), et
 * signalement « hors sujet » du rattachement d'un article à une entité, réservé à l'exploitant (ENT-09-S3, S4). Le droit
 * d'exploitation est vérifié avant la lecture de la demande de signalement. Aucun droit n'est tiré d'un suivi (ABO-05) : le
 * suivi est un abonnement personnel de l'appelant, jamais un abonnement d'équipe.
 */
@Path("/api/v1/entites")
@Tag(name = "Entités suivies")
@Authenticated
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

    /** Paramètres de la recherche : texte et type, puis page et taille (ADR-0040). */
    public static class DemandeEntites extends DemandePage {

        @Parameter(description = "Texte cherché dans le nom et les alias (sans casse ni accent), de "
                + RechercheEntites.TEXTE_MIN + " à " + RechercheEntites.TEXTE_MAX + " caractères", required = true)
        @QueryParam("q")
        String texte;

        @Parameter(description = "Type d'entité : PERSONNE, FILM, COLLECTION, SERIE, SOCIETE, PLATEFORME, UNIVERS ou MEDIA")
        @QueryParam("type")
        String type;

        String texteCherche() {
            String cherche = texte == null ? "" : texte.strip();
            if (cherche.length() < RechercheEntites.TEXTE_MIN || cherche.length() > RechercheEntites.TEXTE_MAX) {
                throw new DonneeInvalide("DONNEE_INVALIDE", "Le paramètre « q » compte de " + RechercheEntites.TEXTE_MIN
                        + " à " + RechercheEntites.TEXTE_MAX + " caractères.", "q");
            }
            return cherche;
        }

        TypeEntite typeDemande() {
            if (type == null || type.isBlank()) {
                return null;
            }
            try {
                return TypeEntite.valueOf(type.strip().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException inconnu) {
                throw new DonneeInvalide("DONNEE_INVALIDE", "Type d'entité inconnu : " + type, "type");
            }
        }
    }

    @Inject
    Access access;

    @Inject
    SignalementsEntites signalements;

    @Inject
    SuiviDesEntites suivi;

    @ConfigProperty(name = "argos.entites.debit.requetes-par-minute", defaultValue = "60")
    int requetesParMinute;

    private LimiteurDebit limiteur;

    @PostConstruct
    void initialiser() {
        limiteur = new LimiteurDebit(requetesParMinute);
    }

    /** Appelant connecté ; la limite de débit compte la requête avant la validation de ses paramètres. */
    private Caller appelant() {
        Caller caller = access.authenticated();
        if (!limiteur.admettre(caller.accountId())) {
            throw new LimiteDebitAtteinte();
        }
        return caller;
    }

    @GET
    @Operation(summary = "Recherche d'entités par leur nom : fiches locales et source externe, avec l'état de suivi de"
            + " l'appelant")
    @APIResponse(responseCode = "200", description = "Page de résultats au format commun des listes ; sans réponse de la"
            + " source externe, fiches locales seules et externeIndisponible vrai")
    @APIResponse(responseCode = "400", description = "Texte absent ou hors de 2 à 100 caractères, type inconnu ou page"
            + " invalide (DONNEE_INVALIDE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Page<EntiteVue> rechercher(@BeanParam DemandeEntites demande) {
        Caller caller = appelant();
        Pagination pagination = demande.pagination();
        TypeEntite type = demande.typeDemande();
        return suivi.rechercher(caller, demande.texteCherche(), type, pagination);
    }

    @GET
    @Path("/{id}")
    @Operation(summary = "Détail d'une entité avec les options de suivi de son type")
    @APIResponse(responseCode = "200", description = "Entité, options disponibles et, si l'appelant la suit, ses options",
            content = @Content(schema = @Schema(implementation = EntiteVue.Detail.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "404", description = "Identifiant mal formé ou entité inconnue")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public EntiteVue.Detail detail(@PathParam("id") String id) {
        Caller caller = appelant();
        return suivi.detail(caller, identifiantConnu(id));
    }

    @POST
    @Path("/{id}/suivi")
    @Operation(summary = "Suit l'entité : abonnement personnel dont l'unique filtre est l'entité, avec ses options, profil"
            + " culture activé")
    @APIResponse(responseCode = "201", description = "Suivi créé ; corps : le détail de l'entité",
            content = @Content(schema = @Schema(implementation = EntiteVue.Detail.class)))
    @APIResponse(responseCode = "200", description = "Entité déjà suivie, options inchangées ; corps : le détail",
            content = @Content(schema = @Schema(implementation = EntiteVue.Detail.class)))
    @APIResponse(responseCode = "400", description = "Option inconnue, nommée par le champ (DONNEE_INVALIDE)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "404", description = "Identifiant mal formé ou entité inconnue")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Response suivre(@PathParam("id") String id, SuiviDesEntites.DemandeSuivi demande) {
        Caller caller = appelant();
        IdentifiantEntite identifiant = identifiantConnu(id);
        SuiviDesEntites.Suivi resultat = suivi.suivre(caller, identifiant,
                demande == null ? SuiviDesEntites.DemandeSuivi.parDefaut() : demande);
        return Response.status(resultat.cree() ? Response.Status.CREATED : Response.Status.OK).entity(resultat.detail()).build();
    }

    @DELETE
    @Path("/{id}/suivi")
    @Operation(summary = "Ne plus suivre l'entité : supprime l'abonnement personnel à l'entité, sans désactiver le profil")
    @APIResponse(responseCode = "204", description = "Suivi supprimé, ou aucun suivi")
    @APIResponse(responseCode = "401", description = "Non authentifié")
    @APIResponse(responseCode = "404", description = "Identifiant mal formé ou entité inconnue sans suivi")
    @APIResponse(responseCode = "429", description = "Limite de débit du compte atteinte, en-tête Retry-After",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Response nePlusSuivre(@PathParam("id") String id) {
        Caller caller = appelant();
        suivi.nePlusSuivre(caller, identifiantConnu(id));
        return Response.noContent().build();
    }

    /** Identifiant lu du chemin ; un identifiant mal formé désigne une entité qui n'existe pas. */
    private static IdentifiantEntite identifiantConnu(String id) {
        return IdentifiantEntite.analyser(id).orElseThrow(NotFoundException::new);
    }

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
