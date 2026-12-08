package io.argos.api;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;

import io.argos.api.SujetVue.EtatSuivi;
import io.argos.api.preference.ResolutionPreferences;
import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.catalog.sujet.FicheSujet;
import io.argos.catalog.sujet.StatistiquesSujets;
import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;
import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.subscription.SubscriptionRequest;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Suivi des sujets du catalogue par l'appelant (SUJ-02 à SUJ-06) : catalogue paginé avec l'état de suivi, suivre, ne plus
 * suivre. Suivre un sujet crée un abonnement personnel dont l'unique filtre est {@code SUJET} et active le profil du sujet ;
 * ne plus le suivre supprime cet abonnement sans désactiver le profil. Un suivi n'accorde aucun droit (ABO-05).
 *
 * <p>Le catalogue est lu en mémoire ; l'état de suivi vient d'une lecture des abonnements actifs de l'appelant et les
 * indicateurs d'une lecture des statistiques : le nombre de requêtes de {@link #catalogue} ne dépend pas du nombre de sujets.
 */
@ApplicationScoped
public class SuiviDesSujets {

    /** Canal des suivis créés ; aucune source ne le fixe ([QUESTION] Q-8 de {@code suivre-des-sujets}). */
    static final String CANAL_PAR_DEFAUT = "in_app";
    /** Fréquence des suivis créés ; aucune source ne la fixe ([QUESTION] Q-8 de {@code suivre-des-sujets}). */
    static final String FREQUENCE_PAR_DEFAUT = "daily";

    private static final String FILTRE_SUJET = "SUJET";
    private static final String PORTEE_PERSONNELLE = "PERSONAL";
    private static final String PORTEE_EQUIPE = "TEAM";

    /** Issue d'un suivi : le sujet restitué et vrai si le suivi vient d'être créé. */
    public record Suivi(SujetVue sujet, boolean cree) {
    }

    /** Refus d'un suivi : un abonnement d'équipe couvre déjà le sujet. */
    public static class SujetInclus extends RuntimeException {

        private static final long serialVersionUID = 1L;

        SujetInclus(String identifiant) {
            super("le sujet " + identifiant + " est déjà inclus par un abonnement d'équipe");
        }
    }

    @Inject
    CatalogueSujets catalogue;

    @Inject
    SubscriptionService subscriptions;

    @Inject
    StatistiquesSujets statistiques;

    @Inject
    PreferencesService preferences;

    @Inject
    ResolutionPreferences resolution;

    /**
     * Page du catalogue pour l'appelant, triée par libellé puis identifiant.
     *
     * @param categorie catégorie demandée, ou {@code null}
     * @param texte     texte cherché dans le libellé, la description et les mots-clés, ou {@code null}
     * @param suivisSeulement vrai pour ne garder que les sujets suivis ou inclus
     */
    public Page<SujetVue> catalogue(Caller caller, String categorie, String texte, boolean suivisSeulement,
            Pagination pagination) {
        Etats etats = etats(caller);
        Map<String, StatistiquesSujets.Statistique> indicateurs = statistiques.lire(caller.accountId());
        List<SujetVue> retenus = catalogue.rechercher(categorie, texte).stream()
                .map(fiche -> vue(fiche, etats.etatDe(fiche.identifiant()), indicateurs.get(fiche.identifiant())))
                .filter(sujet -> !suivisSeulement || sujet.etatSuivi() != EtatSuivi.NON_SUIVI)
                .toList();
        return Page.extraire(retenus, pagination);
    }

    /**
     * Suit le sujet : crée l'abonnement personnel, ou renvoie celui qui existe (réactivé s'il était suspendu), et active le
     * profil du sujet s'il ne l'est pas.
     *
     * @throws SujetInclus si un abonnement d'équipe actif couvre déjà le sujet
     * @throws NotFoundException si le sujet n'est pas au catalogue
     */
    public Suivi suivre(Caller caller, String identifiant) {
        FicheSujet fiche = catalogue.trouver(identifiant).orElseThrow(NotFoundException::new);
        if (etats(caller).etatDe(identifiant) == EtatSuivi.INCLUS) {
            throw new SujetInclus(identifiant);
        }
        SubscriptionService.Suivi suivi = subscriptions.suivreSujet(new SubscriptionRequest(PORTEE_PERSONNELLE, null,
                caller.accountId(), List.of(new SubscriptionRequest.Filter(FILTRE_SUJET, identifiant)), CANAL_PAR_DEFAUT,
                FREQUENCE_PAR_DEFAUT, false), caller.accountId());
        if (!suivi.cree() && !"ACTIVE".equals(suivi.abonnement().state())) {
            subscriptions.reactivate(suivi.abonnement().id(), caller.accountId());
        }
        activerLeProfil(caller.accountId(), fiche.profil());
        return new Suivi(vue(fiche, EtatSuivi.SUIVI, statistiques.lire(caller.accountId()).get(identifiant)), suivi.cree());
    }

    /**
     * Ne plus suivre le sujet : supprime l'abonnement personnel dont l'unique filtre est ce sujet, sans effet s'il n'existe
     * pas ; les abonnements d'équipe et le profil actif ne changent pas (SUJ-04).
     *
     * @throws NotFoundException si le sujet n'est pas au catalogue
     */
    public void nePlusSuivre(Caller caller, String identifiant) {
        catalogue.trouver(identifiant).orElseThrow(NotFoundException::new);
        for (SubscriptionService.Subscription abonnement : subscriptions.listFor(caller.accountId(), caller.espacesMembre())) {
            if (estSuiviPersonnel(abonnement, caller.accountId(), identifiant)) {
                subscriptions.delete(abonnement.id(), caller.accountId());
            }
        }
    }

    /** Active le profil du sujet en gardant les profils actifs de l'utilisateur ; sans effet s'il l'est déjà (PRF-01). */
    private void activerLeProfil(UUID compteId, String profil) {
        List<String> actifs = resolution.resoudre(preferences.lire(compteId)).profilsActifs();
        if (!actifs.contains(profil)) {
            Set<String> profils = new LinkedHashSet<>(actifs);
            profils.add(profil);
            preferences.remplacerProfils(compteId, profils);
        }
    }

    /** Sujets suivis personnellement et sujets inclus par l'équipe, lus en une requête. */
    private Etats etats(Caller caller) {
        Set<String> suivis = new HashSet<>();
        Set<String> inclus = new HashSet<>();
        for (SubscriptionService.Subscription abonnement : subscriptions.activeFor(caller.accountId(),
                caller.espacesMembre())) {
            if (PORTEE_EQUIPE.equals(abonnement.scope())) {
                abonnement.filters().stream().filter(filtre -> FILTRE_SUJET.equals(filtre.type()))
                        .forEach(filtre -> inclus.add(filtre.value()));
            } else if (PORTEE_PERSONNELLE.equals(abonnement.scope()) && caller.accountId().equals(abonnement.ownerUserId())) {
                filtreUnique(abonnement).ifPresent(suivis::add);
            }
        }
        return new Etats(suivis, inclus);
    }

    private static boolean estSuiviPersonnel(SubscriptionService.Subscription abonnement, UUID compteId, String identifiant) {
        return PORTEE_PERSONNELLE.equals(abonnement.scope()) && compteId.equals(abonnement.ownerUserId())
                && filtreUnique(abonnement).filter(identifiant::equals).isPresent();
    }

    /** Sujet d'un abonnement dont l'unique filtre est {@code SUJET}. */
    private static Optional<String> filtreUnique(SubscriptionService.Subscription abonnement) {
        List<SubscriptionRequest.Filter> filtres = new ArrayList<>(abonnement.filters());
        if (filtres.size() == 1 && FILTRE_SUJET.equals(filtres.get(0).type())) {
            return Optional.of(filtres.get(0).value());
        }
        return Optional.empty();
    }

    private static SujetVue vue(FicheSujet fiche, EtatSuivi etat, StatistiquesSujets.Statistique indicateurs) {
        return new SujetVue(fiche.identifiant(), fiche.libelle(), fiche.description(), fiche.categorie(), fiche.icone(), etat,
                indicateurs == null ? null : indicateurs.elements30j(), indicateurs == null ? null : indicateurs.comptes());
    }

    /** Sujets suivis personnellement et sujets inclus par l'équipe ; l'inclusion l'emporte (SUJ-05). */
    private record Etats(Set<String> suivis, Set<String> inclus) {

        EtatSuivi etatDe(String identifiant) {
            if (inclus.contains(identifiant)) {
                return EtatSuivi.INCLUS;
            }
            return suivis.contains(identifiant) ? EtatSuivi.SUIVI : EtatSuivi.NON_SUIVI;
        }
    }
}
