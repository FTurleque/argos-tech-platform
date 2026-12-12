package io.argos.workspace.subscription;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import javax.sql.DataSource;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.commun.ContexteBase;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;

/**
 * Abonnements de veille {@code TEAM} et {@code PERSONAL} (ABO-01 à ABO-04, ABO-06) ; état actif ou
 * suspendu et suppression distincte (ABO-07, ABO-08, décision J7 du 2026-11-19).
 *
 * <p>Ce service ne lit ni n'écrit aucune donnée d'autorisation (INV-D7) : les espaces dont
 * l'utilisateur est membre lui sont fournis par l'appelant ({@code API & Security}), qui vérifie
 * aussi qu'un abonnement {@code TEAM} est créé par un administrateur de l'espace. Un abonnement
 * n'élargit jamais le périmètre autorisé (ABO-05).
 *
 * <p>Chaque transaction s'exécute sous le rôle {@code argos_app} avec le compte de l'appelant
 * (protocole de la migration V2) : la politique RLS de {@code subscription} sert de garde-fou.
 */
@ApplicationScoped
public class SubscriptionService {

    /** Nombre maximal de baromètres suivis par un compte (EMP-03-S5, décision du porteur du projet, 2026-12-09). */
    public static final int BAROMETRES_PAR_COMPTE = 50;

    /** Valeurs acceptées pour un critère {@code SEVERITY}. */
    public static final Set<String> SEVERITIES = Set.of("LOW", "MODERATE", "MEDIUM", "HIGH", "CRITICAL");

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<SubscriptionRequest.Filter>> FILTERS = new TypeReference<>() {
    };

    /**
     * Abonnement enregistré. {@code sujetsRetires} nomme les sujets de ses filtres {@code SUJET} que le catalogue ne
     * publie plus : l'abonnement porte alors sur un sujet retiré et ne retient aucun élément (SUJ-08) ; vide sinon.
     * {@code profil} est le profil de veille d'un abonnement {@code PERSONAL} ; nul pour un abonnement {@code TEAM}, qui
     * paraît avec chaque profil (ABO-14).
     */
    public record Subscription(UUID id, String scope, @JsonProperty("ownerWorkspaceId") UUID espaceProprietaireId,
            UUID ownerUserId,
            List<SubscriptionRequest.Filter> filters, String channel, String frequency, boolean mandatory, String state,
            Instant createdAt, String profil, List<String> sujetsRetires) {

        /** Vrai si l'abonnement est actif ; faux s'il est suspendu ({@code SUSPENDED}). */
        public boolean actif() {
            return ETAT_ACTIF.equals(state);
        }
    }

    /**
     * Résultat d'un suivi de sujet : l'abonnement personnel au sujet, et vrai s'il vient d'être créé, faux s'il existait
     * (SUJ-03-S2).
     */
    public record Suivi(Subscription abonnement, boolean cree) {
    }

    /** Issue d'une demande de retrait (ABO-06). */
    public enum LeaveOutcome { LEFT, MANDATORY, NOT_FOUND }

    @Inject
    DataSource dataSource;

    @Inject
    Jdbc jdbc;

    @Inject
    SujetsConnus sujetsConnus;

    @Inject
    ControleEntites controleEntites;

    @Inject
    ControleBarometres controleBarometres;

    /**
     * Valide puis enregistre la demande ; lève {@link SubscriptionRejectedException} si un attribut manque, si un
     * filtre {@code SUJET} désigne un sujet inconnu, si un filtre {@code ENTITE} est mal formé ou demandé par une
     * équipe, si un filtre {@code BAROMETRE} est refusé (ABO-12), ou si le compte suit déjà ce sujet ou ce baromètre par
     * un abonnement personnel (INV-2).
     */
    @Transactional
    public Subscription create(SubscriptionRequest request, UUID accountId) {
        Validated validated = validate(request);
        verifierSujets(validated.filters(), sujetsConnus);
        verifierEntites(validated.scope(), validated.filters(), controleEntites);
        verifierBarometres(validated.scope(), validated.filters(), controleBarometres);
        Optional<String> sujet = sujetSeul(validated);
        if (sujet.isPresent()) {
            Suivi suivi = suivreSujet(request, accountId);
            if (!suivi.cree()) {
                throw new SubscriptionRejectedException("filters", "sujet déjà suivi : " + sujet.get());
            }
            return suivi.abonnement();
        }
        if (filtreSeul(validated, FILTRE_BAROMETRE).isPresent()) {
            Suivi suivi = suivreBarometre(request, accountId);
            if (!suivi.cree()) {
                throw new SubscriptionRejectedException("filters", "baromètre déjà suivi");
            }
            return suivi.abonnement();
        }
        return enregistrer(request, validated, accountId);
    }

    /**
     * Suit un sujet : crée l'abonnement personnel dont l'unique filtre est {@code SUJET}, ou renvoie celui qui existe
     * (SUJ-03-S2). Des suivis simultanés du même sujet par le même compte sont sérialisés par un verrou consultatif
     * de la transaction, posé avant la lecture de l'existant : un seul crée l'abonnement (INV-2).
     */
    @Transactional
    public Suivi suivreSujet(SubscriptionRequest request, UUID accountId) {
        return suivreSeul(request, accountId, SuiviUnique.SUJET,
                validated -> verifierSujets(validated.filters(), sujetsConnus), SANS_CONTROLE_AVANT_CREATION);
    }

    /**
     * Suit une entité : crée l'abonnement personnel dont l'unique filtre est {@code ENTITE}, ou renvoie celui qui existe
     * (ENT-03). Des suivis simultanés de la même entité par le même compte sont sérialisés par un verrou consultatif de la
     * transaction, posé avant la lecture de l'existant : un seul crée l'abonnement. Les options de l'abonnement existant ne
     * changent pas.
     */
    @Transactional
    public Suivi suivreEntite(SubscriptionRequest request, UUID accountId) {
        return suivreSeul(request, accountId, SuiviUnique.ENTITE,
                validated -> verifierEntites(validated.scope(), validated.filters(), controleEntites), SANS_CONTROLE_AVANT_CREATION);
    }

    /**
     * Suit un baromètre : crée l'abonnement personnel dont l'unique filtre est {@code BAROMETRE}, ou renvoie celui qui existe
     * (EMP-03). Des suivis simultanés du même baromètre par le même compte sont sérialisés par un verrou consultatif de la
     * transaction, posé avant la lecture de l'existant : un seul crée l'abonnement. Au-delà de
     * {@value #BAROMETRES_PAR_COMPTE} baromètres suivis par le propriétaire, la création est refusée (EMP-03-S5) ; un second
     * verrou, propre au propriétaire, sérialise ce décompte entre baromètres différents.
     */
    @Transactional
    public Suivi suivreBarometre(SubscriptionRequest request, UUID accountId) {
        return suivreSeul(request, accountId, SuiviUnique.BAROMETRE,
                validated -> verifierBarometres(validated.scope(), validated.filters(), controleBarometres), () -> {
                    if (barometresSuivisSousVerrou(request.ownerUserId(), accountId) >= BAROMETRES_PAR_COMPTE) {
                        throw new SubscriptionRejectedException("filters", "un compte suit au plus " + BAROMETRES_PAR_COMPTE
                                + " baromètres : ne plus en suivre un avant d'en ajouter");
                    }
                });
    }

    /** Suivi d'une seule valeur par un abonnement personnel dont c'est l'unique filtre : type et nom du suivi. */
    private enum SuiviUnique {
        SUJET(TypeCritere.SUJET, "le suivi d'un sujet"),
        ENTITE(TypeCritere.ENTITE, "le suivi d'une entité"),
        BAROMETRE(TypeCritere.BAROMETRE, "le suivi d'un baromètre");

        private final String type;
        private final String nom;

        SuiviUnique(TypeCritere type, String nom) {
            this.type = type.name();
            this.nom = nom;
        }
    }

    /**
     * Valide la demande, la contrôle par {@code verification}, puis renvoie l'abonnement personnel existant dont l'unique
     * filtre est cette valeur, ou crée l'abonnement après {@code avantCreation}, qui peut le refuser. L'existant est lu
     * sous le verrou consultatif du triplet propriétaire, type et valeur.
     */
    private Suivi suivreSeul(SubscriptionRequest request, UUID accountId, SuiviUnique suivi, Consumer<Validated> verification,
            Runnable avantCreation) {
        Validated validated = validate(request);
        verification.accept(validated);
        String valeur = filtreSeul(validated, suivi.type).orElseThrow(() -> new SubscriptionRejectedException("filters",
                suivi.nom + " est un abonnement PERSONAL dont l'unique filtre est " + suivi.type));
        Optional<Subscription> existant = abonnementUniqueSousVerrou(suivi.type, request.ownerUserId(), valeur, accountId);
        if (existant.isPresent()) {
            return new Suivi(existant.get(), false);
        }
        avantCreation.run();
        return new Suivi(enregistrer(request, validated, accountId), true);
    }

    /**
     * Nombre d'abonnements personnels du propriétaire dont l'unique filtre est {@code BAROMETRE}, actifs ou suspendus, lu
     * après avoir pris le verrou consultatif du plafond de ce propriétaire, tenu jusqu'à la fin de la transaction.
     */
    private long barometresSuivisSousVerrou(UUID proprietaire, UUID accountId) {
        return sousLeCompte(accountId, "lecture des baromètres suivis impossible", connexion -> {
            Jdbc.lister(connexion, "SELECT pg_advisory_xact_lock(hashtext(?::text))",
                    Jdbc.parametres("plafond_barometre:" + proprietaire), resultat -> 1);
            return Jdbc.unique(connexion, """
                    SELECT count(*) FROM subscription WHERE scope = 'PERSONAL' AND owner_user_id = ?
                      AND jsonb_array_length(filters) = 1 AND filters->0->>'type' = ?
                    """, Jdbc.parametres(proprietaire, FILTRE_BAROMETRE), resultat -> resultat.getLong(1)).orElse(0L);
        });
    }

    /** Sujet visé par une demande personnelle dont l'unique filtre est {@code SUJET} ; vide pour toute autre demande. */
    private static Optional<String> sujetSeul(Validated validated) {
        return filtreSeul(validated, FILTRE_SUJET);
    }

    /** Valeur du filtre d'une demande personnelle dont l'unique filtre est de ce type ; vide pour toute autre demande. */
    private static Optional<String> filtreSeul(Validated validated, String type) {
        if (!PORTEE_PERSONNELLE.equals(validated.scope()) || validated.filters().size() != 1
                || !type.equals(validated.filters().get(0).type())) {
            return Optional.empty();
        }
        return Optional.of(validated.filters().get(0).value());
    }

    /**
     * Abonnement personnel existant du propriétaire dont l'unique filtre est de ce type et de cette valeur, lu après avoir
     * pris le verrou consultatif du triplet propriétaire, type et valeur, tenu jusqu'à la fin de la transaction.
     */
    private Optional<Subscription> abonnementUniqueSousVerrou(String type, UUID proprietaire, String valeur, UUID accountId) {
        Optional<UUID> existant = sousLeCompte(accountId, "lecture du suivi impossible", connexion -> {
            Jdbc.lister(connexion, "SELECT pg_advisory_xact_lock(hashtext(?::text))",
                    Jdbc.parametres(cleVerrouSuivi(type, proprietaire, valeur)), resultat -> 1);
            return Jdbc.unique(connexion, """
                    SELECT id FROM subscription WHERE scope = 'PERSONAL' AND owner_user_id = ?
                      AND jsonb_array_length(filters) = 1 AND filters->0->>'type' = ? AND filters->0->>'value' = ?
                    ORDER BY created_at, id LIMIT 1
                    """, Jdbc.parametres(proprietaire, type, valeur), resultat -> resultat.getObject(1, UUID.class));
        });
        return existant.flatMap(id -> find(id, accountId));
    }

    /** Clé du verrou consultatif du couple propriétaire et sujet, haché par {@code hashtext} côté base. */
    static String cleVerrouSuivi(UUID proprietaire, String sujet) {
        return cleVerrouSuivi(FILTRE_SUJET, proprietaire, sujet);
    }

    /** Clé du verrou consultatif du triplet propriétaire, type de filtre et valeur, haché par {@code hashtext} côté base. */
    static String cleVerrouSuivi(String type, UUID proprietaire, String valeur) {
        return "suivi_" + type.toLowerCase(Locale.ROOT) + ":" + proprietaire + ":" + valeur;
    }

    /** Refuse un filtre {@code SUJET} dont le sujet n'est pas publié au catalogue (ABO-10-S2). */
    static void verifierSujets(List<SubscriptionRequest.Filter> filtres, SujetsConnus catalogue) {
        for (SubscriptionRequest.Filter filtre : filtres) {
            if (FILTRE_SUJET.equals(filtre.type()) && !catalogue.connu(filtre.value())) {
                throw new SubscriptionRejectedException("filters", "sujet inconnu : " + filtre.value());
            }
        }
    }

    /**
     * Refuse un filtre {@code ENTITE} dans un abonnement d'équipe (ABO-11-S2), puis tout filtre {@code ENTITE} que le
     * contrôle des entités juge mal formé ou aux options inacceptables (ABO-11-S3).
     */
    static void verifierEntites(String scope, List<SubscriptionRequest.Filter> filtres, ControleEntites controle) {
        for (SubscriptionRequest.Filter filtre : filtresPersonnels(scope, filtres, FILTRE_ENTITE)) {
            controle.refus(filtre).ifPresent(refus -> {
                throw new SubscriptionRejectedException("filters", "filtre ENTITE : " + refus);
            });
        }
    }

    /**
     * Refuse un filtre {@code BAROMETRE} dans un abonnement d'équipe (ABO-12-S2) ou combiné à un autre filtre, puis tout
     * filtre que le contrôle des baromètres juge mal formé, de métier ou de territoire inconnu (ABO-12-S1, S4, EMP-03-S2).
     */
    static void verifierBarometres(String scope, List<SubscriptionRequest.Filter> filtres, ControleBarometres controle) {
        for (SubscriptionRequest.Filter filtre : filtresPersonnels(scope, filtres, FILTRE_BAROMETRE)) {
            if (filtres.size() != 1) {
                throw new SubscriptionRejectedException("filters", "le filtre BAROMETRE est l'unique filtre de l'abonnement");
            }
            controle.refus(filtre).ifPresent(refus -> {
                throw new SubscriptionRejectedException("filters", "filtre BAROMETRE : " + refus);
            });
        }
    }

    /** Filtres du type donné ; refusés dans un abonnement d'équipe, ce type étant réservé aux abonnements personnels. */
    private static List<SubscriptionRequest.Filter> filtresPersonnels(String scope, List<SubscriptionRequest.Filter> filtres,
            String type) {
        List<SubscriptionRequest.Filter> retenus = filtres.stream().filter(filtre -> type.equals(filtre.type())).toList();
        if (!retenus.isEmpty() && PORTEE_EQUIPE.equals(scope)) {
            throw new SubscriptionRejectedException("filters", "le filtre " + type + " est réservé aux abonnements personnels");
        }
        return retenus;
    }

    private Subscription enregistrer(SubscriptionRequest request, Validated validated, UUID accountId) {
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

    private static String filtresSerialises(List<SubscriptionRequest.Filter> filtres) {
        try {
            return MAPPER.writeValueAsString(filtres);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("sérialisation des filtres impossible", error);
        }
    }

    /** Travail exécuté sous le rôle applicatif avec le compte donné, dans la transaction en cours. */
    private <T> T sousLeCompte(UUID accountId, String operation, ContexteBase.Travail<T> travail) {
        return Jdbc.surConnexion(dataSource, operation, connexion -> {
            ContexteBase.appliquer(connexion, ContexteBase.Contexte.duCompte(accountId));
            return travail.executer(connexion);
        });
    }

    @Transactional
    public Optional<Subscription> find(UUID id, UUID accountId) {
        List<Subscription> found = query(accountId, "SELECT " + COLUMNS + " FROM subscription WHERE id = ?", id);
        return found.stream().findFirst();
    }

    /**
     * Abonnements actifs qui s'appliquent à l'utilisateur : socle {@code TEAM} des espaces dont il est
     * membre, hors abonnements facultatifs qu'il a quittés (ABO-03, ABO-06), et ses abonnements
     * {@code PERSONAL} (ABO-04).
     */
    @Transactional
    public List<Subscription> activeFor(UUID userId, Set<UUID> espacesMembre) {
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
    @Transactional
    public Map<UUID, List<Subscription>> activesDesComptes(Map<UUID, Set<UUID>> espacesParCompte) {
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
    @Transactional
    public List<Subscription> listFor(UUID userId, Set<UUID> espacesMembre) {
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

    /**
     * Suspend un abonnement : critères, canal, fréquence et retraits conservés, plus aucune notification
     * (ABO-07, décision J7 du 2026-11-19). Idempotent. Vide si l'abonnement est inconnu, invisible ou si la
     * politique RLS refuse la modification (ni propriétaire du {@code PERSONAL}, ni administrateur de
     * l'espace du {@code TEAM}).
     */
    @Transactional
    public Optional<Subscription> suspend(UUID subscriptionId, UUID accountId) {
        return changeState(subscriptionId, accountId, ETAT_SUSPENDU);
    }

    /** Réactive un abonnement suspendu, sans rejouer la période de suspension (ABO-07-S2, P-4). Idempotent. */
    @Transactional
    public Optional<Subscription> reactivate(UUID subscriptionId, UUID accountId) {
        return changeState(subscriptionId, accountId, ETAT_ACTIF);
    }

    /**
     * Supprime définitivement un abonnement, actif ou suspendu, avec ses critères et les retraits de ses
     * membres (ABO-08). Faux si l'abonnement est inconnu, invisible ou si la politique RLS refuse la suppression.
     */
    @Transactional
    public boolean delete(UUID subscriptionId, UUID accountId) {
        return sousLeCompte(accountId, "suppression de l'abonnement impossible", connexion -> Jdbc.modifier(connexion,
                "DELETE FROM subscription WHERE id = ?", Jdbc.parametres(subscriptionId)) == 1);
    }

    private Optional<Subscription> changeState(UUID subscriptionId, UUID accountId, String state) {
        int updated = sousLeCompte(accountId, "changement d'état de l'abonnement impossible", connexion -> Jdbc.modifier(connexion,
                "UPDATE subscription SET state = ? WHERE id = ?", Jdbc.parametres(state, subscriptionId)));
        return updated == 1 ? find(subscriptionId, accountId) : Optional.empty();
    }

    /**
     * Rattache un abonnement {@code PERSONAL} à un autre profil (ABO-14-S2), que l'appelant a confronté au catalogue.
     * Idempotent. Vide si l'abonnement est inconnu, n'est pas personnel ou n'appartient pas au compte.
     */
    @Transactional
    public Optional<Subscription> changerProfil(UUID subscriptionId, UUID accountId, String profil) {
        int modifies = sousLeCompte(accountId, "changement de profil de l'abonnement impossible", connexion -> Jdbc.modifier(
                connexion, "UPDATE subscription SET profil = ? WHERE id = ? AND scope = 'PERSONAL' AND owner_user_id = ?",
                Jdbc.parametres(profil, subscriptionId, accountId)));
        return modifies == 1 ? find(subscriptionId, accountId) : Optional.empty();
    }

    /**
     * Retrait de l'utilisateur d'un abonnement : refusé pour un {@code TEAM} obligatoire ; retrait
     * personnel pour un {@code TEAM} facultatif actif (décision du 2026-11-16, Q-5) ; suspension pour un
     * {@code PERSONAL} qu'il possède, actif ou déjà suspendu (proposition P-8 du changement
     * {@code automatiser-chaine-veille}).
     */
    @Transactional
    public LeaveOutcome leave(UUID subscriptionId, UUID userId, Set<UUID> espacesMembre) {
        Optional<Subscription> found = find(subscriptionId, userId)
                .filter(candidate -> PORTEE_PERSONNELLE.equals(candidate.scope()) || candidate.actif());
        if (found.isEmpty()) {
            return LeaveOutcome.NOT_FOUND;
        }
        Subscription subscription = found.get();
        if (PORTEE_PERSONNELLE.equals(subscription.scope())) {
            if (!subscription.ownerUserId().equals(userId)) {
                return LeaveOutcome.NOT_FOUND;
            }
            return suspend(subscriptionId, userId).isPresent() ? LeaveOutcome.LEFT : LeaveOutcome.NOT_FOUND;
        }
        return sousLeCompte(userId, "retrait de l'abonnement impossible", connexion -> {
            if (!espacesMembre.contains(subscription.espaceProprietaireId())) {
                return LeaveOutcome.NOT_FOUND;
            }
            if (subscription.mandatory()) {
                return LeaveOutcome.MANDATORY;
            }
            Jdbc.modifier(connexion, """
                    INSERT INTO subscription_opt_out(subscription_id, user_id, opted_out_at) VALUES (?, ?, now())
                    ON CONFLICT DO NOTHING
                    """, Jdbc.parametres(subscriptionId, userId));
            return LeaveOutcome.LEFT;
        });
    }

    /** Suivi d'un sujet ou d'une entité : aucun plafond, la création suit la lecture de l'existant. */
    private static final Runnable SANS_CONTROLE_AVANT_CREATION = () -> {
        // Aucun contrôle : seul le suivi d'un baromètre a un plafond (EMP-03-S5).
    };

    private static final String ETAT_ACTIF = "ACTIVE";
    private static final String ETAT_SUSPENDU = "SUSPENDED";
    private static final String PORTEE_EQUIPE = "TEAM";
    private static final String PORTEE_PERSONNELLE = "PERSONAL";
    private static final String FILTRE_GRAVITE = TypeCritere.SEVERITY.name();
    private static final String FILTRE_SUJET = TypeCritere.SUJET.name();
    private static final String FILTRE_ENTITE = TypeCritere.ENTITE.name();
    private static final String FILTRE_BAROMETRE = TypeCritere.BAROMETRE.name();
    private static final String TYPE_UUID = "uuid";
    private static final String ATTRIBUT_PROFIL = "profil";

    record Validated(String scope, List<SubscriptionRequest.Filter> filters, String channel, String frequency) {
    }

    /** Contrôle des attributs obligatoires, dans l'ordre de la spec (ABO-02). */
    static Validated validate(SubscriptionRequest request) {
        String scope = portee(request);
        validerProprietaire(scope, request);
        List<SubscriptionRequest.Filter> filters = filtres(request.filters());
        if (blank(request.channel())) {
            throw new SubscriptionRejectedException("channel", "attribut manquant : canal");
        }
        if (blank(request.frequency())) {
            throw new SubscriptionRejectedException("frequency", "attribut manquant : fréquence");
        }
        if (request.mandatory() == null) {
            throw new SubscriptionRejectedException("mandatory", "attribut manquant : caractère obligatoire ou facultatif");
        }
        validerProfil(scope, request.profil());
        return new Validated(scope, filters, request.channel().strip().toUpperCase(Locale.ROOT),
                request.frequency().strip().toUpperCase(Locale.ROOT));
    }

    /** Portée normalisée de la demande : {@code TEAM} ou {@code PERSONAL}. */
    private static String portee(SubscriptionRequest request) {
        if (request == null) {
            throw new SubscriptionRejectedException("scope", "demande vide : portée manquante");
        }
        if (blank(request.scope())) {
            throw new SubscriptionRejectedException("scope", "attribut manquant : portée (scope)");
        }
        String scope = request.scope().strip().toUpperCase(Locale.ROOT);
        if (!scope.equals(PORTEE_EQUIPE) && !scope.equals(PORTEE_PERSONNELLE)) {
            throw new SubscriptionRejectedException("scope", "portée invalide : TEAM ou PERSONAL attendu");
        }
        return scope;
    }

    /** Un abonnement d'équipe a une équipe et aucun utilisateur propriétaires ; un abonnement personnel, l'inverse. */
    private static void validerProprietaire(String scope, SubscriptionRequest request) {
        boolean equipe = scope.equals(PORTEE_EQUIPE);
        if (equipe && request.espaceProprietaireId() == null) {
            throw new SubscriptionRejectedException("ownerWorkspaceId", "attribut manquant : équipe propriétaire");
        }
        if (equipe && request.ownerUserId() != null) {
            throw new SubscriptionRejectedException("ownerUserId", "un abonnement TEAM n'a pas d'utilisateur propriétaire");
        }
        if (!equipe && request.ownerUserId() == null) {
            throw new SubscriptionRejectedException("ownerUserId", "attribut manquant : utilisateur propriétaire");
        }
        if (!equipe && request.espaceProprietaireId() != null) {
            throw new SubscriptionRejectedException("ownerWorkspaceId", "un abonnement PERSONAL n'a pas d'équipe propriétaire");
        }
    }

    /** Un abonnement personnel est rattaché à un profil, un abonnement d'équipe à aucun (ABO-14). */
    private static void validerProfil(String scope, String profil) {
        if (scope.equals(PORTEE_PERSONNELLE) && blank(profil)) {
            throw new SubscriptionRejectedException(ATTRIBUT_PROFIL, "attribut manquant : profil de veille");
        }
        if (scope.equals(PORTEE_EQUIPE) && profil != null) {
            throw new SubscriptionRejectedException(ATTRIBUT_PROFIL, "un abonnement TEAM n'est rattaché à aucun profil");
        }
    }

    /** Filtres validés et normalisés ; au moins un filtre est exigé. */
    private static List<SubscriptionRequest.Filter> filtres(List<SubscriptionRequest.Filter> recus) {
        if (recus == null || recus.isEmpty()) {
            throw new SubscriptionRejectedException("filters", "attribut manquant : filtres");
        }
        return recus.stream().map(SubscriptionService::filtre).toList();
    }

    /** Filtre complet, de type connu, gravité reconnue pour un filtre {@code SEVERITY}. */
    private static SubscriptionRequest.Filter filtre(SubscriptionRequest.Filter filter) {
        if (filter == null || blank(filter.type()) || blank(filter.value())) {
            throw new SubscriptionRejectedException("filters", "filtre incomplet : type et valeur attendus");
        }
        String type = filter.type().strip().toUpperCase(Locale.ROOT);
        if (TypeCritere.lire(type).isEmpty()) {
            throw new SubscriptionRejectedException("filters", "type de filtre inconnu : " + filter.type());
        }
        String value = filter.value().strip();
        if (type.equals(FILTRE_GRAVITE)) {
            value = value.toUpperCase(Locale.ROOT);
            if (!SEVERITIES.contains(value)) {
                throw new SubscriptionRejectedException("filters", "gravité inconnue : " + filter.value());
            }
        }
        if (filter.options() != null && !type.equals(FILTRE_ENTITE)) {
            throw new SubscriptionRejectedException("filters", "options réservées au filtre ENTITE : " + type);
        }
        return new SubscriptionRequest.Filter(type, value, filter.options());
    }

    private static final String COLUMNS = """
            s.id, s.scope, s.owner_workspace_id, s.owner_user_id, s.filters::text, s.channel, s.frequency, s.mandatory,
            s.state, s.created_at, s.profil""".replace("s.", "");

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

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
