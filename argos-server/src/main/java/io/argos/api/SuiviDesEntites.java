package io.argos.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;

import io.argos.api.EntiteVue.OptionsChoisies;
import io.argos.api.EntiteVue.OptionsDisponibles;
import io.argos.api.SujetVue.EtatSuivi;
import io.argos.api.preference.ResolutionPreferences;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;
import io.argos.entites.Entite;
import io.argos.entites.FamilleEvenement;
import io.argos.entites.FonctionPersonne;
import io.argos.entites.FormatEdition;
import io.argos.entites.IdentifiantEntite;
import io.argos.entites.OptionInvalideException;
import io.argos.entites.OptionsSuivi;
import io.argos.entites.RechercheEntites;
import io.argos.entites.RegistreEntites;
import io.argos.entites.TypeEntite;
import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.subscription.SubscriptionRequest;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Recherche et suivi des entités par l'appelant (ENT-02, ENT-03, ENT-11) : suivre crée un abonnement personnel dont l'unique
 * filtre est {@code ENTITE} avec ses options et active le profil {@code culture} ; ne plus suivre supprime cet abonnement sans
 * désactiver le profil. Un suivi n'accorde aucun droit (ABO-05). Un compte ne voit que ses propres suivis : le nombre de
 * comptes d'un univers ou d'un média vient de la base, qui applique le seuil de 5 (ENT-11).
 */
@ApplicationScoped
public class SuiviDesEntites {

    /** Profil que le premier suivi d'une entité active (ENT-03). */
    static final String PROFIL_CULTURE = "culture";

    private static final String FILTRE_ENTITE = SubscriptionRequest.Filter.ENTITE;
    private static final String PORTEE_PERSONNELLE = "PERSONAL";

    /** Issue d'un suivi : le détail restitué et vrai si le suivi vient d'être créé. */
    public record Suivi(EntiteVue.Detail detail, boolean cree) {
    }

    @Inject
    RechercheEntites recherche;

    @Inject
    RegistreEntites registre;

    @Inject
    SubscriptionService subscriptions;

    @Inject
    PreferencesService preferences;

    @Inject
    ResolutionPreferences resolution;

    /** Page des entités dont le nom ou un alias contient le texte, avec l'état de suivi de l'appelant. */
    public Page<EntiteVue> rechercher(Caller caller, String texte, TypeEntite type, Pagination pagination) {
        RechercheEntites.Reponse reponse = recherche.chercher(texte, type);
        Page<RechercheEntites.Resultat> page = Page.extraire(reponse.resultats(), pagination);
        Map<String, SubscriptionRequest.Filter> suivies = suivies(caller);
        Map<IdentifiantEntite, Integer> comptes = registre.nombreDeSuiveurs(
                page.items().stream().map(RechercheEntites.Resultat::identifiant).toList());
        return page.convertir(resultat -> new EntiteVue(resultat.identifiant().texte(), resultat.identifiant().source().type(),
                resultat.nom(), resultat.indice(), etat(suivies, resultat.identifiant()), comptes.get(resultat.identifiant()),
                reponse.externeIndisponible()));
    }

    /**
     * Détail de l'entité : sa copie locale, créée à la première résolution auprès des sources branchées.
     *
     * @throws NotFoundException si ni la copie ni aucune source ne connaît l'identifiant
     */
    public EntiteVue.Detail detail(Caller caller, IdentifiantEntite identifiant) {
        Entite entite = registre.resoudre(identifiant).orElseThrow(NotFoundException::new);
        return detail(entite, suivies(caller).get(identifiant.texte()), comptes(identifiant));
    }

    /**
     * Suit l'entité : crée l'abonnement personnel avec les options choisies ou, par défaut, le territoire {@code FR}, les
     * types d'événements cochés par défaut de son type et, pour une personne, toutes les fonctions ; renvoie celui qui
     * existe, inchangé et réactivé s'il était suspendu ; active le profil {@code culture} s'il ne l'est pas (ENT-03).
     *
     * @throws NotFoundException si ni la copie ni aucune source ne connaît l'identifiant
     * @throws DonneeInvalide    si une option est inconnue (le champ nomme l'option)
     */
    public Suivi suivre(Caller caller, IdentifiantEntite identifiant, DemandeSuivi demande) {
        SubscriptionRequest.Options options = options(identifiant, demande);
        Entite entite = registre.resoudre(identifiant).orElseThrow(NotFoundException::new);
        SubscriptionService.Suivi suivi = subscriptions.suivreEntite(new SubscriptionRequest(PORTEE_PERSONNELLE, null,
                caller.accountId(), List.of(new SubscriptionRequest.Filter(FILTRE_ENTITE, identifiant.texte(), options)),
                SuiviDesSujets.CANAL_PAR_DEFAUT, SuiviDesSujets.FREQUENCE_PAR_DEFAUT, false), caller.accountId());
        if (!suivi.cree() && !"ACTIVE".equals(suivi.abonnement().state())) {
            subscriptions.reactivate(suivi.abonnement().id(), caller.accountId());
        }
        preferences.activerProfil(caller.accountId(), PROFIL_CULTURE,
                enregistrees -> resolution.resoudre(enregistrees).profilsActifs());
        return new Suivi(detail(entite, suivi.abonnement().filters().get(0), comptes(identifiant)), suivi.cree());
    }

    /**
     * Ne plus suivre l'entité : supprime les abonnements personnels dont l'unique filtre est cette entité, sans effet s'il n'y
     * en a pas ; les abonnements d'équipe et le profil actif ne changent pas.
     *
     * @throws NotFoundException si l'appelant ne la suit pas et que ni la copie ni aucune source ne la connaît
     */
    public void nePlusSuivre(Caller caller, IdentifiantEntite identifiant) {
        boolean supprime = false;
        for (SubscriptionService.Subscription abonnement : subscriptions.listFor(caller.accountId(), caller.espacesMembre())) {
            if (estSuiviPersonnel(abonnement, caller.accountId(), identifiant.texte())) {
                subscriptions.delete(abonnement.id(), caller.accountId());
                supprime = true;
            }
        }
        if (!supprime) {
            registre.resoudre(identifiant).orElseThrow(NotFoundException::new);
        }
    }

    /** Demande de suivi : options facultatives, lues comme celles d'un abonnement (ABO-11). */
    public record DemandeSuivi(List<String> evenements, String territoire, List<String> fonctions, List<String> formats) {

        /** Demande sans option : toutes les valeurs par défaut. */
        public static DemandeSuivi parDefaut() {
            return new DemandeSuivi(null, null, null, null);
        }
    }

    /** Options explicites du filtre : celles choisies, complétées par les valeurs par défaut (ENT-03-S4). */
    private static SubscriptionRequest.Options options(IdentifiantEntite identifiant, DemandeSuivi demande) {
        OptionsSuivi lues;
        try {
            lues = OptionsSuivi.lire(identifiant.source().type(), demande.evenements(), demande.territoire(),
                    demande.fonctions(), demande.formats());
        } catch (OptionInvalideException refus) {
            throw new DonneeInvalide("DONNEE_INVALIDE", refus.getMessage(), refus.option());
        }
        TypeEntite type = identifiant.source().type();
        List<String> fonctions = type == TypeEntite.PERSONNE ? lues.fonctions().stream().map(Enum::name).toList() : null;
        List<String> formats = type.musical() ? lues.formats().stream().map(Enum::name).toList() : null;
        return new SubscriptionRequest.Options(lues.familles().stream().map(Enum::name).toList(), lues.territoire(), fonctions,
                formats);
    }

    private static EntiteVue.Detail detail(Entite entite, SubscriptionRequest.Filter suivi, Integer comptes) {
        TypeEntite type = entite.identifiant().source().type();
        OptionsChoisies choisies = suivi == null || suivi.options() == null ? null : new OptionsChoisies(
                suivi.options().evenements(), suivi.options().territoire(), suivi.options().fonctions(),
                suivi.options().formats());
        return new EntiteVue.Detail(entite.identifiant().texte(), type, entite.nom(),
                RechercheEntites.indiceLocal(type, entite.alias()), entite.alias(),
                suivi == null ? EtatSuivi.NON_SUIVI : EtatSuivi.SUIVI, comptes, disponibles(type), choisies);
    }

    /** Nombre de comptes qui suivent l'entité, que la base ne rend que pour un univers ou un média et à partir de 5 (ENT-11). */
    private Integer comptes(IdentifiantEntite identifiant) {
        return registre.nombreDeSuiveurs(List.of(identifiant)).get(identifiant);
    }

    private static OptionsDisponibles disponibles(TypeEntite type) {
        List<String> fonctions = type == TypeEntite.PERSONNE
                ? Arrays.stream(FonctionPersonne.values()).map(Enum::name).toList() : List.of();
        List<String> formats = type.musical() ? Arrays.stream(FormatEdition.values()).map(Enum::name).toList() : List.of();
        return new OptionsDisponibles(noms(FamilleEvenement.proposees(type)), OptionsSuivi.TERRITOIRE_PAR_DEFAUT, fonctions,
                formats, noms(FamilleEvenement.parDefaut(type)));
    }

    /** Noms des types d'événements, dans l'ordre de déclaration. */
    private static List<String> noms(Set<FamilleEvenement> familles) {
        return familles.stream().sorted().map(Enum::name).toList();
    }

    private static EtatSuivi etat(Map<String, SubscriptionRequest.Filter> suivies, IdentifiantEntite identifiant) {
        return suivies.containsKey(identifiant.texte()) ? EtatSuivi.SUIVI : EtatSuivi.NON_SUIVI;
    }

    /** Entités que l'appelant suit par un abonnement personnel actif dont l'unique filtre est {@code ENTITE}, avec ce filtre. */
    private Map<String, SubscriptionRequest.Filter> suivies(Caller caller) {
        Map<String, SubscriptionRequest.Filter> suivies = new HashMap<>();
        for (SubscriptionService.Subscription abonnement : subscriptions.activeFor(caller.accountId(),
                caller.espacesMembre())) {
            filtreUnique(abonnement).filter(filtre -> PORTEE_PERSONNELLE.equals(abonnement.scope())
                    && caller.accountId().equals(abonnement.ownerUserId()))
                    .ifPresent(filtre -> suivies.putIfAbsent(filtre.value(), filtre));
        }
        return suivies;
    }

    private static boolean estSuiviPersonnel(SubscriptionService.Subscription abonnement, UUID compteId, String identifiant) {
        return PORTEE_PERSONNELLE.equals(abonnement.scope()) && compteId.equals(abonnement.ownerUserId())
                && filtreUnique(abonnement).filter(filtre -> identifiant.equals(filtre.value())).isPresent();
    }

    /** Filtre d'un abonnement dont l'unique filtre est {@code ENTITE}. */
    private static Optional<SubscriptionRequest.Filter> filtreUnique(SubscriptionService.Subscription abonnement) {
        List<SubscriptionRequest.Filter> filtres = new ArrayList<>(abonnement.filters());
        if (filtres.size() == 1 && FILTRE_ENTITE.equals(filtres.get(0).type())) {
            return Optional.of(filtres.get(0));
        }
        return Optional.empty();
    }
}
