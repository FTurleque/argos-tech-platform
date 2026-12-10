package io.argos.api;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.api.preference.ResolutionPreferences;
import io.argos.catalog.territoire.CatalogueTerritoires;
import io.argos.catalog.territoire.Territoire;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;
import io.argos.emploi.IdentifiantBarometre;
import io.argos.emploi.ReferentielMetiers;
import io.argos.emploi.SuiveursBarometres;
import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.subscription.SubscriptionRequest;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Suivi des baromètres du marché du travail par l'appelant (EMP-02, EMP-03, EMP-07) : recherche d'un métier, territoires de
 * France, suivre, ne plus suivre, liste des baromètres suivis. Suivre un baromètre crée un abonnement personnel dont l'unique
 * filtre est {@code BAROMETRE} et active le profil {@code emploi} ; ne plus le suivre supprime cet abonnement sans désactiver
 * le profil. Un suivi n'accorde aucun droit (ABO-05) et n'est jamais écrit dans un journal (EMP-09) : aucun message de cette
 * classe ne cite un métier ni un territoire.
 */
@ApplicationScoped
public class SuiviDesBarometres {

    /** Profil activé par le premier suivi (EMP-01-S1). */
    static final String PROFIL = "emploi";

    private static final String FILTRE_BAROMETRE = SubscriptionRequest.Filter.BAROMETRE;
    private static final String PORTEE_PERSONNELLE = "PERSONAL";
    private static final String DONNEE_INVALIDE = "DONNEE_INVALIDE";
    private static final int TERRITOIRE_TEXTE_MAX = 100;

    /** Issue d'un suivi : le baromètre restitué et vrai si le suivi vient d'être créé. */
    public record Suivi(BarometreVue barometre, boolean cree) {
    }

    @Inject
    ReferentielMetiers metiers;

    @Inject
    CatalogueTerritoires territoires;

    @Inject
    SuiveursBarometres suiveurs;

    @Inject
    SubscriptionService subscriptions;

    @Inject
    PreferencesService preferences;

    @Inject
    ResolutionPreferences resolution;

    /**
     * Page des métiers dont l'intitulé ou une appellation contient les mots du texte.
     *
     * @throws DonneeInvalide si le texte compte moins de 2 ou plus de 100 caractères
     */
    public Page<ReferentielMetiers.Metier> chercherMetiers(String texte, Pagination pagination) {
        try {
            return metiers.chercher(texte, pagination);
        } catch (IllegalArgumentException refus) {
            throw new DonneeInvalide(DONNEE_INVALIDE, refus.getMessage(), "q");
        }
    }

    /**
     * Territoires de France dont le libellé ou le code contient le texte ; sans texte, tous : la France, puis les régions et
     * les départements. Le catalogue est fixe et borné, la liste n'est pas paginée.
     *
     * @throws DonneeInvalide si le texte dépasse 100 caractères
     */
    public List<Territoire> chercherTerritoires(String texte) {
        if (texte != null && texte.strip().length() > TERRITOIRE_TEXTE_MAX) {
            throw new DonneeInvalide(DONNEE_INVALIDE, "Le paramètre « q » dépasse " + TERRITOIRE_TEXTE_MAX + " caractères.", "q");
        }
        return territoires.chercher(texte);
    }

    /**
     * Suit le baromètre : crée l'abonnement personnel, ou renvoie celui qui existe (réactivé s'il était suspendu), et active le
     * profil {@code emploi} s'il ne l'est pas.
     *
     * @throws DonneeInvalide                                               si le métier ou le territoire manque
     * @throws io.argos.workspace.subscription.SubscriptionRejectedException si le métier ou le territoire est inconnu ou hors
     *                                                                      de France
     */
    public Suivi suivre(Caller caller, String codeRome, String territoire) {
        String valeur = exiger("codeRome", codeRome) + IdentifiantBarometre.SEPARATEUR + exiger("territoire", territoire);
        SubscriptionService.Suivi suivi = subscriptions.suivreBarometre(new SubscriptionRequest(PORTEE_PERSONNELLE, null,
                caller.accountId(), List.of(new SubscriptionRequest.Filter(FILTRE_BAROMETRE, valeur)),
                SuiviDesSujets.CANAL_PAR_DEFAUT, SuiviDesSujets.FREQUENCE_PAR_DEFAUT, false), caller.accountId());
        if (!suivi.cree() && !suivi.abonnement().actif()) {
            subscriptions.reactivate(suivi.abonnement().id(), caller.accountId());
        }
        preferences.activerProfil(caller.accountId(), PROFIL, enregistrees -> resolution.resoudre(enregistrees).profilsActifs());
        BarometreSuivi suiviActif = new BarometreSuivi(suivi.abonnement().id(), IdentifiantBarometre.analyser(valeur).orElseThrow(),
                BarometreVue.EtatBarometre.ACTIF);
        return new Suivi(vues(List.of(suiviActif)).get(0), suivi.cree());
    }

    /**
     * Ne plus suivre le baromètre : supprime l'abonnement personnel dont l'unique filtre est ce baromètre, sans effet s'il n'y
     * en a pas ; le profil actif ne change pas.
     *
     * @param barometre valeur {@code <code ROME>:<territoire>}
     * @throws DonneeInvalide si la valeur n'a pas cette forme
     */
    public void nePlusSuivre(Caller caller, String barometre) {
        IdentifiantBarometre identifiant = IdentifiantBarometre.analyser(barometre).orElseThrow(() -> new DonneeInvalide(
                DONNEE_INVALIDE, "Baromètre attendu sous la forme <code ROME>:<territoire>.", "barometre"));
        for (SubscriptionService.Subscription abonnement : subscriptions.listFor(caller.accountId(), caller.espacesMembre())) {
            if (valeurSeule(abonnement, caller.accountId()).filter(identifiant.texte()::equals).isPresent()) {
                subscriptions.delete(abonnement.id(), caller.accountId());
            }
        }
    }

    /** Baromètre que l'appelant suit, avec l'abonnement personnel qui le porte et l'état de ce suivi. */
    public record BarometreSuivi(UUID abonnementId, IdentifiantBarometre identifiant, BarometreVue.EtatBarometre etat) {

        /** Vrai si le suivi est actif : seul un suivi actif donne un élément dans « Actualités ». */
        public boolean actif() {
            return etat == BarometreVue.EtatBarometre.ACTIF;
        }
    }

    /**
     * Baromètres que l'appelant suit, actifs et suspendus, chacun avec son état : les suivis que compte le plafond de 50
     * (EMP-03-S6, décision du porteur du projet du 2026-12-10, G-Q82). Triés par métier, puis par niveau de territoire
     * (France, région, département).
     */
    public List<BarometreSuivi> barometresSuivis(Caller caller) {
        Map<String, BarometreSuivi> parValeur = new LinkedHashMap<>();
        for (SubscriptionService.Subscription abonnement : subscriptions.listFor(caller.accountId(), caller.espacesMembre())) {
            BarometreVue.EtatBarometre etat = abonnement.actif() ? BarometreVue.EtatBarometre.ACTIF
                    : BarometreVue.EtatBarometre.SUSPENDU;
            valeurSeule(abonnement, caller.accountId()).flatMap(IdentifiantBarometre::analyser)
                    .ifPresent(identifiant -> parValeur.merge(identifiant.texte(), new BarometreSuivi(abonnement.id(), identifiant,
                            etat), SuiviDesBarometres::prefererLActif));
        }
        return parValeur.values().stream().sorted(Comparator.comparing((BarometreSuivi suivi) -> suivi.identifiant().codeRome())
                .thenComparing(suivi -> niveau(suivi.identifiant().territoire()))
                .thenComparing(suivi -> suivi.identifiant().territoire())).toList();
    }

    /** Le premier suivi d'un même baromètre, sauf s'il est suspendu et que le suivant est actif. */
    private static BarometreSuivi prefererLActif(BarometreSuivi retenu, BarometreSuivi suivant) {
        return retenu.actif() || !suivant.actif() ? retenu : suivant;
    }

    /** Baromètres dont le suivi est actif, dans l'ordre de {@link #barometresSuivis} : ceux que restitue « Actualités ». */
    public List<BarometreSuivi> barometresActifs(Caller caller) {
        return barometresSuivis(caller).stream().filter(BarometreSuivi::actif).toList();
    }

    /** Page des baromètres que l'appelant suit, actifs et suspendus, dans l'ordre de {@link #barometresSuivis}. */
    public Page<BarometreVue> suivis(Caller caller, Pagination pagination) {
        Page<BarometreSuivi> page = Page.extraire(barometresSuivis(caller), pagination);
        return Page.depuis(vues(page.items()), pagination, page.total());
    }

    private int niveau(String territoire) {
        return territoires.trouver(territoire).map(trouve -> trouve.type().ordinal()).orElse(Territoire.Type.values().length);
    }

    /** Vignettes des baromètres, dans l'ordre donné, avec leur état et leur nombre de personnes quand il atteint le seuil. */
    private List<BarometreVue> vues(List<BarometreSuivi> suivis) {
        Map<String, String> intitules = metiers.intitules(suivis.stream().map(suivi -> suivi.identifiant().codeRome())
                .distinct().toList());
        Map<String, Integer> comptes = suiveurs.comptes(suivis.stream().map(suivi -> suivi.identifiant().texte()).toList());
        return suivis.stream().map(suivi -> {
            IdentifiantBarometre identifiant = suivi.identifiant();
            return new BarometreVue(identifiant.codeRome(), intitules.get(identifiant.codeRome()), identifiant.territoire(),
                    territoires.trouver(identifiant.territoire()).map(Territoire::libelle).orElse(null), suivi.etat(),
                    comptes.get(identifiant.texte()));
        }).toList();
    }

    /** Valeur du baromètre d'un abonnement personnel de ce compte dont c'est l'unique filtre ; vide sinon. */
    private static Optional<String> valeurSeule(SubscriptionService.Subscription abonnement, UUID compteId) {
        List<SubscriptionRequest.Filter> filtres = List.copyOf(abonnement.filters());
        if (PORTEE_PERSONNELLE.equals(abonnement.scope()) && compteId.equals(abonnement.ownerUserId()) && filtres.size() == 1
                && FILTRE_BAROMETRE.equals(filtres.get(0).type())) {
            return Optional.of(filtres.get(0).value());
        }
        return Optional.empty();
    }

    private static String exiger(String attribut, String valeur) {
        if (valeur == null || valeur.isBlank()) {
            throw new DonneeInvalide(DONNEE_INVALIDE, "Le champ « " + attribut + " » est obligatoire.", attribut);
        }
        return valeur.strip();
    }
}
