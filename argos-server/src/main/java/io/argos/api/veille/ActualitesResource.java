package io.argos.api.veille;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import io.argos.api.DemandePage;
import io.argos.api.Erreur;
import io.argos.api.security.Access;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Page;
import io.argos.commun.securite.Caller;
import io.argos.signal.web.ActualitesWeb;
import io.quarkus.security.Authenticated;

/**
 * Page « Actualités » de l'utilisateur courant (PRF-20, PRF-21) : les éléments qui informent sur les sujets suivis,
 * à côté de « Ma veille » ({@link VeilleProfilsResource}) qui restitue ce qui peut demander une action. Les deux
 * lectures ne partagent aucun élément : celle-ci ne lit que les actualités des sources web.
 *
 * <p>Mêmes règles de visibilité que « Ma veille » : lectures sous la RLS avec le compte de l'appelant, sources
 * personnelles et sources des espaces dont il est membre. Le serveur ne porte aucune règle propre à un thème : il
 * filtre sur le thème de la source (WEB-08).
 */
@Path("/api/v1/me/actualites")
@Tag(name = "Veille")
@Authenticated
@Produces(MediaType.APPLICATION_JSON)
public class ActualitesResource {

    /** Longueur maximale du nom d'un thème demandé (décision du porteur du 2026-12-08, question Q-3 de `enrichir-ma-veille`). */
    static final int THEME_LONGUEUR_MAX = 40;

    @Inject
    Access access;

    @Inject
    ActualitesWeb actualites;

    @GET
    @Operation(summary = "Actualités de l'appelant par thème : articles des sources web qu'il suit, une seule fois chacun,"
            + " du plus récent au plus ancien")
    @APIResponse(responseCode = "200", description = "Page d'actualités, contenu externe cité et marqué non fiable")
    @APIResponse(responseCode = "400", description = "Paramètre page ou size non entier, ou thème de plus de 40"
            + " caractères (DONNEE_INVALIDE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @APIResponse(responseCode = "401", description = "Non authentifié")
    public Page<ActualitesWeb.Actualite> actualites(@BeanParam DemandePage demande,
            @Parameter(description = "Thème à afficher ; absent ou blanc : toutes les actualités. Un thème sans actualité"
                    + " donne une page vide.") @QueryParam("theme") String theme) {
        var pagination = demande.pagination();
        String themeDemande = theme == null || theme.isBlank() ? null : theme.strip();
        if (themeDemande != null && themeDemande.length() > THEME_LONGUEUR_MAX) {
            throw new DonneeInvalide("Le thème ne doit pas dépasser " + THEME_LONGUEUR_MAX + " caractères.");
        }
        Caller caller = access.authenticated();
        return actualites.page(caller.accountId(), themeDemande, pagination);
    }

    @GET
    @Path("/themes")
    @Operation(summary = "Thèmes non vides des actualités de l'appelant, avec leur nombre d'actualités visibles")
    @APIResponse(responseCode = "200", description = "Thèmes à proposer dans le sous-menu « Actualités » ; vide tant"
            + " qu'aucune source n'a de thème")
    @APIResponse(responseCode = "401", description = "Non authentifié")
    public List<ActualitesWeb.ThemeActualites> themes() {
        return actualites.themes(access.authenticated().accountId());
    }
}
