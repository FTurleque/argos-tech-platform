package io.argos.api;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import io.argos.api.security.Access;
import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;
import io.argos.impact.ImpactQueries;
import io.argos.impact.MatchRules;
import io.argos.signal.SignalQueries;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Restitution de la veille de l'appelant (DF-ABO-2) : les abonnements choisissent les signaux
 * publics à restituer ; les impacts internes associés sont toujours limités aux espaces dont
 * l'appelant est membre, quel que soit le filtre (ABO-05, COR-08).
 */
@Path("/api/v1/me/watch")
@Tag(name = "Veille")
@Produces(MediaType.APPLICATION_JSON)
public class WatchResource {

    /** Impact restitué dans la veille : seulement ceux du périmètre autorisé. */
    public record WatchImpact(UUID impactId, UUID projectId, String projectName, MatchRules.Level level) {
    }

    /**
     * Élément de veille : un signal, les abonnements qui l'ont retenu, les motifs pour lesquels il est restitué (SUJ-10)
     * et les impacts visibles.
     */
    public record WatchItem(UUID signalId, String source, String externalId, String title, String severity,
            Instant modifiedAt, Set<UUID> subscriptions,
            @Schema(description = "Sujets suivis et abonnements pour lesquels le signal est restitué, une seule fois chacun"
                    + " (SUJ-10)") List<MotifVeille> motifs,
            List<WatchImpact> impacts) {
    }

    @Inject
    Access access;

    @Inject
    SubscriptionService subscriptions;

    @Inject
    SignauxAbonnements signauxAbonnements;

    @Inject
    ImpactQueries impacts;

    /** Ordre de la veille par abonnements : modification la plus récente d'abord, puis identifiant (texte). */
    private static final Comparator<SignalQueries.SignalView> ORDRE = Comparator
            .comparing(SignalQueries.SignalView::modifiedAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(signal -> signal.id().toString());

    @GET
    @Operation(summary = "Veille de l'appelant : socle TEAM hérité et abonnements PERSONAL")
    @APIResponse(responseCode = "200", description = "Page de la veille, triée par date de modification décroissante puis"
            + " identifiant")
    @APIResponse(responseCode = "400", description = "Paramètre page ou size non entier (DONNEE_INVALIDE)",
            content = @Content(schema = @Schema(implementation = Erreur.class)))
    public Page<WatchItem> watch(@BeanParam DemandePage demande) {
        Pagination pagination = demande.pagination();
        Caller caller = access.authenticated();
        Set<UUID> scope = caller.espacesMembre();
        SignauxAbonnements.Correspondances retenus = signauxAbonnements.pour(
                subscriptions.activeFor(caller.accountId(), scope), caller);
        Page<SignalQueries.SignalView> page = Page.extraire(
                retenus.signaux().values().stream().sorted(ORDRE).toList(), pagination);

        // Les impacts ne sont lus que pour les signaux de la page.
        Map<UUID, List<WatchImpact>> visibles = impactsVisibles(
                page.items().stream().map(SignalQueries.SignalView::id).toList(), caller.accountId(), scope);
        return page.convertir(signal -> new WatchItem(signal.id(), signal.source(), signal.externalId(), signal.title(),
                signal.severity(), signal.modifiedAt(), retenus.retenusPar().get(signal.id()),
                retenus.motifs().getOrDefault(signal.id(), List.of()), visibles.getOrDefault(signal.id(), List.of())));
    }

    /** Impacts actifs visibles des signaux donnés, limités aux espaces dont l'appelant est membre. */
    private Map<UUID, List<WatchImpact>> impactsVisibles(List<UUID> signalIds, UUID compteId, Set<UUID> espaces) {
        Map<UUID, List<WatchImpact>> visibles = new LinkedHashMap<>();
        for (ImpactQueries.ImpactView impact : impacts.forSignals(signalIds, compteId, espaces)) {
            visibles.computeIfAbsent(impact.signalId(), cle -> new ArrayList<>())
                    .add(new WatchImpact(impact.id(), impact.projectId(), impact.projectName(), impact.level()));
        }
        return visibles;
    }
}
