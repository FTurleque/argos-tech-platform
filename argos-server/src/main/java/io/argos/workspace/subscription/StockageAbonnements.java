package io.argos.workspace.subscription;

import static io.argos.workspace.subscription.ValeursAbonnement.FILTRE_SUJET;
import static io.argos.workspace.subscription.ValeursAbonnement.PORTEE_EQUIPE;
import static io.argos.workspace.subscription.ValeursAbonnement.PORTEE_PERSONNELLE;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.sql.DataSource;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.argos.commun.ContexteBase;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.workspace.subscription.SubscriptionService.Subscription;
import io.argos.workspace.subscription.ValidationAbonnement.Validated;

/**
 * Stockage et lectures de la table {@code subscription} : enregistrement d'une demande validée, lecture d'un abonnement,
 * des abonnements actifs ou visibles d'un compte et de plusieurs comptes. Les méthodes s'exécutent dans la transaction de
 * l'appelant, sous le rôle {@code argos_app} avec le compte donné (protocole de la migration V2).
 */
@Singleton
class StockageAbonnements {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<SubscriptionRequest.Filter>> FILTERS = new TypeReference<>() {
    };
    private static final String TYPE_UUID = "uuid";
    private static final String COLUMNS = """
            s.id, s.scope, s.owner_workspace_id, s.owner_user_id, s.filters::text, s.channel, s.frequency, s.mandatory,
            s.state, s.created_at, s.profil""".replace("s.", "");

    @Inject
    DataSource dataSource;

    @Inject
    Jdbc jdbc;

    @Inject
    SujetsConnus sujetsConnus;

    Subscription enregistrer(SubscriptionRequest request, Validated validated, UUID accountId) {
        UUID id = UUID.randomUUID();
        String sql = """
                INSERT INTO subscription(id, scope, owner_workspace_id, owner_user_id, filters, channel, frequency,
                                         mandatory, profil, state, created_at)
                VALUES (?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, 'ACTIVE', now())
                """;
        Jdbc.Liaison liaison = Jdbc.parametres(id, validated.scope(),
                PORTEE_EQUIPE.equals(validated.scope()) ? request.espaceProprietaireId() : null,
                PORTEE_PERSONNELLE.equals(validated.scope()) ? request.ownerUserId() : null,
                filtresSerialises(validated.filters()), validated.channel(), validated.frequency(), request.mandatory(),
                request.profil());
        try {
            sousLeCompte(accountId, "enregistrement de l'abonnement impossible",
                    connexion -> Jdbc.modifier(connexion, sql, liaison));
        } catch (ErreurBase erreur) {
            if (erreur.violationCleEtrangere()) {
                throw new SubscriptionRejectedException("ownerWorkspaceId", "espace propriétaire inconnu");
            }
            throw erreur;
        }
        return find(id, accountId).orElseThrow();
    }

    /** Travail exécuté sous le rôle applicatif avec le compte donné, dans la transaction en cours. */
    <T> T sousLeCompte(UUID accountId, String operation, ContexteBase.Travail<T> travail) {
        return Jdbc.surConnexion(dataSource, operation, connexion -> {
            ContexteBase.appliquer(connexion, ContexteBase.Contexte.duCompte(accountId));
            return travail.executer(connexion);
        });
    }

    Optional<Subscription> find(UUID id, UUID accountId) {
        List<Subscription> found = query(accountId, "SELECT " + COLUMNS + " FROM subscription WHERE id = ?", id);
        return found.stream().findFirst();
    }

    /**
     * Abonnements actifs qui s'appliquent à l'utilisateur : socle {@code TEAM} des espaces dont il est
     * membre, hors abonnements facultatifs qu'il a quittés (ABO-03, ABO-06), et ses abonnements
     * {@code PERSONAL} (ABO-04).
     */
    List<Subscription> activeFor(UUID userId, Set<UUID> espacesMembre) {
        String sql = "SELECT " + COLUMNS + """
                 FROM subscription s WHERE s.state = 'ACTIVE' AND (
                    (s.scope = 'PERSONAL' AND s.owner_user_id = ?)
                    OR (s.scope = 'TEAM' AND s.owner_workspace_id = ANY (?)
                        AND (s.mandatory OR NOT EXISTS (SELECT 1 FROM subscription_opt_out o
                                                        WHERE o.subscription_id = s.id AND o.user_id = ?))))
                ORDER BY s.created_at, s.id
                """;
        return query(userId, sql, userId, espacesMembre, userId);
    }

    /**
     * Abonnements actifs de plusieurs comptes en une requête (évaluation des alertes, ALR-10) : pour chaque compte, les
     * mêmes que {@link #activeFor} avec ses espaces donnés. Lecture technique, hors rôle applicatif : elle sert
     * seulement à savoir quelles règles appliquer ; les espaces de chaque compte viennent de ses appartenances, lues
     * par l'appelant dans la même évaluation.
     *
     * @param espacesParCompte espaces dont chaque compte est membre
     * @return abonnements actifs de chaque compte, dans l'ordre de création ; un compte sans abonnement est absent
     */
    Map<UUID, List<Subscription>> activesDesComptes(Map<UUID, Set<UUID>> espacesParCompte) {
        Map<UUID, List<Subscription>> parCompte = new LinkedHashMap<>();
        if (espacesParCompte.isEmpty()) {
            return parCompte;
        }
        List<UUID> comptes = new ArrayList<>();
        List<UUID> espaces = new ArrayList<>();
        espacesParCompte.forEach((compte, espacesDuCompte) -> espacesDuCompte.forEach(espace -> {
            comptes.add(compte);
            espaces.add(espace);
        }));
        String sql = """
                WITH membres AS (SELECT * FROM unnest(?::uuid[], ?::uuid[]) AS m(compte_id, espace_id)),
                     destinataires AS (SELECT * FROM unnest(?::uuid[]) AS d(compte_id))
                SELECT d.compte_id, """ + COLUMNS + """
                 FROM destinataires d JOIN subscription s ON s.state = 'ACTIVE' AND (
                    (s.scope = 'PERSONAL' AND s.owner_user_id = d.compte_id)
                    OR (s.scope = 'TEAM'
                        AND EXISTS (SELECT 1 FROM membres m WHERE m.compte_id = d.compte_id AND m.espace_id = s.owner_workspace_id)
                        AND (s.mandatory OR NOT EXISTS (SELECT 1 FROM subscription_opt_out o
                                                        WHERE o.subscription_id = s.id AND o.user_id = d.compte_id))))
                ORDER BY d.compte_id, s.created_at, s.id
                """;
        jdbc.lister(sql, Jdbc.parametres(new Jdbc.Tableau(TYPE_UUID, comptes), new Jdbc.Tableau(TYPE_UUID, espaces),
                new Jdbc.Tableau(TYPE_UUID, espacesParCompte.keySet())),
                rows -> Map.entry(rows.getObject(1, UUID.class), subscription(rows, 2)))
                .forEach(ligne -> parCompte.computeIfAbsent(ligne.getKey(), compte -> new ArrayList<>())
                        .add(avecSujetsRetires(ligne.getValue())));
        return parCompte;
    }

    /**
     * Abonnements visibles de l'utilisateur, actifs ou suspendus (ABO-07-S4) : ses abonnements
     * {@code PERSONAL} et les abonnements {@code TEAM} des espaces dont il est membre, hors abonnements
     * facultatifs qu'il a quittés. Chacun porte son état ; seuls les actifs s'appliquent ({@link #activeFor}).
     */
    List<Subscription> listFor(UUID userId, Set<UUID> espacesMembre) {
        String sql = "SELECT " + COLUMNS + """
                 FROM subscription s WHERE (
                    (s.scope = 'PERSONAL' AND s.owner_user_id = ?)
                    OR (s.scope = 'TEAM' AND s.owner_workspace_id = ANY (?)
                        AND (s.mandatory OR NOT EXISTS (SELECT 1 FROM subscription_opt_out o
                                                        WHERE o.subscription_id = s.id AND o.user_id = ?))))
                ORDER BY s.created_at, s.id
                """;
        return query(userId, sql, userId, espacesMembre, userId);
    }

    private static String filtresSerialises(List<SubscriptionRequest.Filter> filtres) {
        try {
            return MAPPER.writeValueAsString(filtres);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("sérialisation des filtres impossible", error);
        }
    }

    /** Abonnement lu à partir de la colonne {@code premiere} (colonnes {@link #COLUMNS}). */
    private static Subscription subscription(ResultSet rows, int premiere) throws SQLException {
        return new Subscription(rows.getObject(premiere, UUID.class), rows.getString(premiere + 1),
                rows.getObject(premiere + 2, UUID.class), rows.getObject(premiere + 3, UUID.class),
                filtresLus(rows.getString(premiere + 4)), rows.getString(premiere + 5),
                rows.getString(premiere + 6), rows.getBoolean(premiere + 7), rows.getString(premiere + 8),
                rows.getObject(premiere + 9, OffsetDateTime.class).toInstant(), rows.getString(premiere + 10), List.of());
    }

    /** Même abonnement, avec les sujets de ses filtres que le catalogue ne publie plus (SUJ-08). */
    private Subscription avecSujetsRetires(Subscription abonnement) {
        List<String> retires = abonnement.filters().stream().filter(filtre -> FILTRE_SUJET.equals(filtre.type()))
                .map(SubscriptionRequest.Filter::value).filter(sujet -> !sujetsConnus.connu(sujet)).toList();
        if (retires.isEmpty()) {
            return abonnement;
        }
        return new Subscription(abonnement.id(), abonnement.scope(), abonnement.espaceProprietaireId(),
                abonnement.ownerUserId(), abonnement.filters(), abonnement.channel(), abonnement.frequency(),
                abonnement.mandatory(), abonnement.state(), abonnement.createdAt(), abonnement.profil(), retires);
    }

    private static List<SubscriptionRequest.Filter> filtresLus(String document) {
        try {
            return MAPPER.readValue(document, FILTERS);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("filtres d'abonnement illisibles", error);
        }
    }

    /** Lecture sous le compte ; un ensemble d'identifiants est lié comme tableau SQL. */
    private List<Subscription> query(UUID accountId, String sql, Object... params) {
        Object[] valeurs = Arrays.stream(params)
                .map(param -> param instanceof Set<?> ensemble ? new Jdbc.Tableau(TYPE_UUID, ensemble) : param)
                .toArray();
        return sousLeCompte(accountId, "lecture des abonnements impossible",
                connexion -> Jdbc.lister(connexion, sql, Jdbc.parametres(valeurs), rows -> subscription(rows, 1))).stream()
                .map(this::avecSujetsRetires).toList();
    }
}
