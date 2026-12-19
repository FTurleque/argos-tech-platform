package io.argos.api.veille;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.api.SignauxAbonnements;
import io.argos.api.veille.VeilleProfilsResource.ElementVue;
import io.argos.api.veille.VeilleProfilsResource.ProjetVue;
import io.argos.api.veille.VeilleProfilsResource.RubriqueComptee;
import io.argos.api.veille.VeilleProfilsResource.RubriqueVue;
import io.argos.catalog.PackageKey;
import io.argos.catalog.profil.ManifesteProfil;
import io.argos.catalog.profil.Rubrique;
import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;
import io.argos.impact.ActionMiseAJour;
import io.argos.impact.AvisImpactants;
import io.argos.impact.ImpactQueries;
import io.argos.regintel.FicheAnalyse;
import io.argos.regintel.FichesReglementaires;
import io.argos.releaseradar.CyclesDeVie;
import io.argos.signal.SignalQueries;
import io.argos.signal.web.ResumesVeille;
import io.argos.workspace.preference.ContenuVeille;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Composition d'une page de « Ma veille » (PRF-02, PRF-09, PRF-10, PRF-17) à partir de trois sources triées selon
 * {@link VeilleProfilsResource#ORDRE} : les avis impactant un projet des espaces de l'appelant et les fiches
 * réglementaires validées de ses espaces, chacun lu par la base jusqu'à la fin de la page demandée ; les avis de ses
 * abonnements {@code PERSONAL}, bornés par abonnement ; les échéances des produits de ses sujets suivis, bornées par la
 * fenêtre de restitution ({@link EcheancesDesSujets}).
 *
 * <p>La page demandée est contenue dans la fusion de ces préfixes. Le total et le sommaire viennent des décomptes par la
 * base des avis impactants et des fiches validées, complétés par les avis des abonnements ({@link DecompteVeille}). Le
 * contenu d'un élément (titre, gravité, résumé, faits de la source, projets concernés) n'est lu que pour les éléments de
 * la page, par lectures groupées : le nombre de requêtes d'une page ne dépend pas du nombre de ses éléments.
 */
@ApplicationScoped
class CompositionVeille {

    @Inject
    AvisImpactants avisImpactants;

    @Inject
    DecompteVeille decomptes;

    @Inject
    ImpactQueries impacts;

    @Inject
    SignalQueries signaux;

    @Inject
    FichesReglementaires fiches;

    @Inject
    SubscriptionService subscriptions;

    @Inject
    SignauxAbonnements signauxAbonnements;

    @Inject
    EcheancesDesSujets echeancesDesSujets;

    @Inject
    BornesFaits bornes;

    @Inject
    ResumesVeille resumesVeille;

    /** Avis des abonnements {@code PERSONAL} : signaux lus et candidats à l'union. */
    private record Abonnes(Map<UUID, SignalQueries.SignalView> signaux,
            List<UnionProfils.CandidatAbonnement<ElementVue>> candidats) {
    }

    /** Page de la veille et sommaire de toute la veille. */
    record Composee(Page<ElementVue> page, List<RubriqueComptee> sommaire,
            List<CyclesDeVie.EtatProduit> calendrier) {
    }

    /**
     * Page de la veille de l'appelant pour le profil demandé, ou pour l'union de ses profils actifs. Avec le contenu
     * {@code FAITS_ET_RESUME}, les avis de la page portent leur résumé conservé et les absents sont demandés en arrière-plan ;
     * avec les faits seuls, rien n'est lu ni demandé.
     */
    Composee page(PerimetreVeille perimetre, Caller caller, Pagination pagination, OrdreVeille ordre,
            ContenuVeille contenu) {
        List<ManifesteProfil> affiches = perimetre.affiches();
        Set<String> categories = categories(affiches);
        List<AvisImpactants.Avis> premiers = categories.contains(VeilleProfilsResource.CATEGORIE_AVIS)
                ? avisImpactants.premiers(caller.accountId(), caller.espacesMembre(),
                        pagination.decalage() + pagination.taille(), ordre.triDesAvis())
                : List.of();
        List<FichesReglementaires.FicheDatee> premieresFiches = categories.contains(VeilleProfilsResource.CATEGORIE_TEXTES)
                ? fiches.premieres(caller.accountId(), caller.espacesMembre(), pagination.decalage() + pagination.taille())
                : List.of();
        List<UnionProfils.Candidat<ElementVue>> candidats = new ArrayList<>();
        premiers.forEach(avis -> candidats.add(candidatAvis(esquisse(avis))));
        candidats.addAll(fichesValidees(premieresFiches, caller));
        List<SubscriptionService.Subscription> abonnements = perimetre.retenir(
                subscriptions.activeFor(caller.accountId(), caller.espacesMembre()));
        Abonnes abonnes = avisDesAbonnementsPersonnels(abonnements, caller);
        EcheancesDesSujets.Echeances echeances = echeancesDesSujets.pour(
                abonnementsDesEcheances(perimetre, abonnements, categories), caller.accountId());
        // Une échéance est candidate des profils, qui la rangent par leurs rubriques, et d'un abonnement, qui porte ses motifs.
        echeances.candidats().forEach(echeance -> candidats.add(echeance.candidat()));
        List<UnionProfils.CandidatAbonnement<ElementVue>> candidatsAbonnements = new ArrayList<>(abonnes.candidats());
        candidatsAbonnements.addAll(echeances.candidats());
        // Le garde-fou d'un profil actif vaut aussi quand un autre profil est affiché (PRF-06).
        List<ManifesteProfil> masques = perimetre.masques();
        candidats.removeIf(candidat -> UnionProfils.bloque(masques, candidat));
        candidatsAbonnements.removeIf(retenu -> UnionProfils.bloque(masques, retenu.candidat()));
        List<ElementVue> tries = UnionProfils.unir(affiches, candidats, candidatsAbonnements).stream()
                .map(CompositionVeille::habiller)
                .sorted(ordre.comparateur(premiers))
                .toList();
        Page<ElementVue> tranche = Page.extraire(tries, pagination);
        DecompteVeille.Decompte decompte = decomptes.decompter(affiches,
                new DecompteVeille.Lus(tries, premiers, premieresFiches, abonnes.signaux().keySet()), caller);
        return new Composee(
                Page.depuis(completer(tranche.items(), abonnes, caller, contenu), pagination, decompte.total()),
                decompte.sommaire(), echeances.etats());
    }

    /**
     * Abonnements dont les sujets apportent des échéances : ceux de l'équipe n'en apportent à un profil demandé que s'il
     * range les échéances dans ses rubriques (PRF-15-S4, PRF-02-S7) ; l'union des profils les garde tous.
     */
    private static List<SubscriptionService.Subscription> abonnementsDesEcheances(PerimetreVeille perimetre,
            List<SubscriptionService.Subscription> abonnements, Set<String> categories) {
        if (perimetre.profil().isEmpty() || EcheancesDesSujets.CATEGORIES.stream().anyMatch(categories::contains)) {
            return abonnements;
        }
        return abonnements.stream().filter(abonnement -> PerimetreVeille.PORTEE_PERSONNELLE.equals(abonnement.scope())).toList();
    }

    private static Set<String> categories(List<ManifesteProfil> actifs) {
        Set<String> categories = new LinkedHashSet<>();
        for (ManifesteProfil manifeste : actifs) {
            for (Rubrique rubrique : manifeste.rubriques()) {
                categories.addAll(rubrique.categories());
            }
        }
        return categories;
    }

    static boolean estAvis(ElementVue element) {
        return VeilleProfilsResource.AVIS_SECURITE.equals(element.type());
    }

    static boolean estEcheance(ElementVue element) {
        return EcheancesDesSujets.TYPE.equals(element.type());
    }

    static boolean estFiche(ElementVue element) {
        return VeilleProfilsResource.FICHE_REGLEMENTAIRE.equals(element.type());
    }

    /** Avis réduit à son identité et à sa date, qui suffisent à le filtrer et à le trier. */
    private static ElementVue esquisse(AvisImpactants.Avis avis) {
        return esquisse(VeilleProfilsResource.AVIS_SECURITE, avis.signalId(), avis.date());
    }

    /** Élément réduit à son type, son identité et sa date ; son contenu n'est lu que s'il est dans la page. */
    private static ElementVue esquisse(String type, UUID id, Instant date) {
        return new ElementVue(type, id, null, null, null, null, null, date, null, null, List.of(), List.of(), List.of(),
                null, List.of(), List.of(), List.of(), null, null, null, null);
    }

    private static UnionProfils.Candidat<ElementVue> candidatAvis(ElementVue element) {
        return new UnionProfils.Candidat<>(VeilleProfilsResource.AVIS_SECURITE + ":" + element.id(),
                Set.of(VeilleProfilsResource.CATEGORIE_AVIS), false, element);
    }

    /**
     * Avis de sécurité retenus par les abonnements {@code PERSONAL} actifs de l'appelant (décision Q-3, ABO-04). Les avis
     * sont des données publiques ; leurs projets concernés sont lus sous la RLS et limités aux espaces dont l'appelant est
     * membre (ABO-05, PRF-05). Le socle {@code TEAM} reste restitué par {@code GET /api/v1/me/watch}.
     */
    private Abonnes avisDesAbonnementsPersonnels(List<SubscriptionService.Subscription> abonnements, Caller caller) {
        List<SubscriptionService.Subscription> personnels = abonnements.stream()
                .filter(abonnement -> "PERSONAL".equals(abonnement.scope())
                        && caller.accountId().equals(abonnement.ownerUserId()))
                .toList();
        if (personnels.isEmpty()) {
            return new Abonnes(Map.of(), List.of());
        }
        SignauxAbonnements.Correspondances retenus = signauxAbonnements.pour(personnels, caller, SignalQueries.Resume.OMIS);
        List<UnionProfils.CandidatAbonnement<ElementVue>> candidats = new ArrayList<>();
        for (SignalQueries.SignalView signal : retenus.signaux().values()) {
            ElementVue element = esquisse(new AvisImpactants.Avis(signal.id(),
                    signal.publishedAt() != null ? signal.publishedAt() : signal.modifiedAt(), 0));
            candidats.add(new UnionProfils.CandidatAbonnement<>(candidatAvis(element),
                    retenus.retenusPar().getOrDefault(signal.id(), Set.of()),
                    retenus.motifs().getOrDefault(signal.id(), List.of())));
        }
        return new Abonnes(retenus.signaux(), candidats);
    }

    /** Élément retenu par l'union, avec ses profils, rubriques, garde-fous et abonnements. */
    private static ElementVue habiller(UnionProfils.Retenu<ElementVue> retenu) {
        ElementVue element = retenu.contenu();
        List<RubriqueVue> rubriques = retenu.rubriques().stream()
                .map(rubrique -> new RubriqueVue(rubrique.profil(), rubrique.identifiant(), rubrique.libelle()))
                .toList();
        return new ElementVue(element.type(), element.id(), element.source(), element.identifiant(), element.titre(),
                element.resume(), element.gravite(), element.date(), element.dateEffet(), element.lien(),
                retenu.profils(), rubriques, retenu.gardeFous(), element.mentionValidation(), element.projets(),
                retenu.abonnements(), retenu.motifs(), element.mentionIa(), element.mentionSource(), element.faits(),
                element.echeance());
    }

    /**
     * Contenu des éléments de la page. Avis : signaux sans résumé et débuts des textes réduits, à la longueur de
     * l'extrait, lus en une requête chacun (jamais un signal par avis), puis projets concernés et paquets utilisés
     * d'après leurs impacts actifs dans les espaces de l'appelant.
     * Fiches réglementaires : fiches puis extraits de leurs textes officiels, lus ensemble ; une fiche qui n'est plus
     * validée ni visible entre le tri et la lecture est retirée de la page.
     */
    private List<ElementVue> completer(List<ElementVue> elements, Abonnes abonnes, Caller caller, ContenuVeille contenu) {
        Lectures lectures = lire(elements, abonnes, caller);
        List<ElementVue> completes = elements.stream().map(element -> completerElement(element, lectures, caller))
                .flatMap(Optional::stream).toList();
        return contenu == ContenuVeille.FAITS_ET_RESUME ? avecResumes(completes, lectures, caller) : completes;
    }

    /**
     * Résumés IA conservés des avis de la page, en une lecture, et demande des absents en arrière-plan (IAG-06) : jamais
     * d'appel au modèle ici. L'appel est imputé au premier espace de l'appelant touché par l'avis, à défaut à l'instance.
     */
    private List<ElementVue> avecResumes(List<ElementVue> elements, Lectures lectures, Caller caller) {
        List<ResumesVeille.AvisAResumer> avis = elements.stream().filter(CompositionVeille::estAvis)
                .map(element -> new ResumesVeille.AvisAResumer(element.id(), element.titre(),
                        element.faits() == null ? null : element.faits().extrait(),
                        espaceImpute(lectures.impactsParAvis().getOrDefault(element.id(), List.of()))))
                .toList();
        Map<UUID, String> resumes = resumesVeille.pourAvis(avis, caller.accountId());
        return elements.stream().map(element -> estAvis(element) && resumes.containsKey(element.id())
                ? avecResume(element, resumes.get(element.id())) : element).toList();
    }

    /** Espace imputé à l'appel d'un avis : le premier, dans l'ordre des identifiants, des espaces de ses impacts ; sinon aucun. */
    private static UUID espaceImpute(List<ImpactQueries.ImpactView> impactsDeLAvis) {
        return impactsDeLAvis.stream().map(ImpactQueries.ImpactView::espaceId).filter(Objects::nonNull)
                .min(Comparator.comparing(UUID::toString)).orElse(null);
    }

    /** Élément avec le résumé IA conservé et sa mention (ARCH-0023) ; les faits restent inchangés (INV-3). */
    private static ElementVue avecResume(ElementVue element, String resume) {
        return new ElementVue(element.type(), element.id(), element.source(), element.identifiant(), element.titre(),
                resume, element.gravite(), element.date(), element.dateEffet(), element.lien(), element.profils(),
                element.rubriques(), element.gardeFous(), element.mentionValidation(), element.projets(),
                element.abonnements(), element.motifs(), ResumesVeille.MENTION, element.mentionSource(), element.faits(),
                element.echeance());
    }

    /** Contenus lus en une fois pour tous les éléments de la page. */
    private Lectures lire(List<ElementVue> elements, Abonnes abonnes, Caller caller) {
        List<UUID> avis = elements.stream().filter(CompositionVeille::estAvis).map(ElementVue::id).toList();
        Map<UUID, SignalQueries.SignalView> lus = new LinkedHashMap<>(abonnes.signaux());
        lus.putAll(signaux.findAll(avis.stream().filter(id -> !lus.containsKey(id)).toList(), SignalQueries.Resume.OMIS));
        Map<UUID, String> textesReduits = signaux.debutsDesTextesReduits(avis, bornes.extrait());
        Map<UUID, List<ImpactQueries.ImpactView>> impactsParAvis = impactsDesMembres(avis, caller);
        Map<UUID, FichesReglementaires.Fiche> fichesLues = fiches.designees(caller.accountId(),
                elements.stream().filter(CompositionVeille::estFiche).map(ElementVue::id).toList());
        Map<String, String> extraits = fiches.extraitsDesTextes(
                fichesLues.values().stream().map(FichesReglementaires.Fiche::referenceOfficielle).toList());
        return new Lectures(lus, textesReduits, impactsParAvis, fichesLues, extraits);
    }

    /** Élément complété avec ce qui a été lu ; vide pour une fiche qui n'est plus visible de l'appelant. */
    private Optional<ElementVue> completerElement(ElementVue element, Lectures lectures, Caller caller) {
        if (estAvis(element)) {
            return Optional.of(completerAvis(element, lectures.signaux().get(element.id()),
                    lectures.textesReduits().getOrDefault(element.id(), ""),
                    lectures.impactsParAvis().getOrDefault(element.id(), List.of())));
        }
        if (estEcheance(element)) {
            return Optional.of(element);
        }
        return ficheVisible(lectures.fichesLues().get(element.id()), caller)
                .map(fiche -> completerFiche(element, fiche, lectures.extraits().get(fiche.referenceOfficielle())));
    }

    /**
     * Ce que la page lit pour se compléter.
     *
     * @param signaux        signaux des avis, sans résumé
     * @param textesReduits  débuts des textes des avis, par avis
     * @param impactsParAvis impacts actifs des avis dans les espaces de l'appelant
     * @param fichesLues     fiches réglementaires désignées par la page
     * @param extraits       extraits des textes officiels, par référence officielle
     */
    private record Lectures(Map<UUID, SignalQueries.SignalView> signaux, Map<UUID, String> textesReduits,
            Map<UUID, List<ImpactQueries.ImpactView>> impactsParAvis, Map<UUID, FichesReglementaires.Fiche> fichesLues,
            Map<String, String> extraits) {
    }

    /** Fiche lue, si elle l'est encore et appartient à un espace dont l'appelant est membre. */
    private static Optional<FichesReglementaires.Fiche> ficheVisible(FichesReglementaires.Fiche fiche, Caller caller) {
        return Optional.ofNullable(fiche).filter(lue -> caller.memberOf(lue.espaceId()));
    }

    /** Fiche réglementaire de la page, avec ses profils, rubriques et garde-fous, et les faits de son texte officiel. */
    private ElementVue completerFiche(ElementVue element, FichesReglementaires.Fiche fiche, String texteOfficiel) {
        return new ElementVue(element.type(), element.id(), fiche.source(), fiche.referenceOfficielle(),
                fiche.titreOfficiel(), fiche.resume(), null, element.date(), fiche.effet(),
                lienHttp(fiche.lienOfficiel()).orElse(null), element.profils(), element.rubriques(), element.gardeFous(),
                FicheAnalyse.MENTION_VALIDEE, List.of(), element.abonnements(), element.motifs(),
                fiche.resume() == null ? null : fiche.mentionIa(), fiche.mentionSource(),
                FaitsSource.texte(texteOfficiel, bornes), null);
    }

    private Map<UUID, List<ImpactQueries.ImpactView>> impactsDesMembres(List<UUID> avis, Caller caller) {
        return impacts.forSignals(avis, caller.accountId(), caller.espacesMembre()).stream()
                .filter(impact -> caller.memberOf(impact.espaceId()))
                .collect(Collectors.groupingBy(ImpactQueries.ImpactView::signalId));
    }

    private ElementVue completerAvis(ElementVue element, SignalQueries.SignalView signal, String texteReduit,
            List<ImpactQueries.ImpactView> impactsDeLAvis) {
        List<ProjetVue> projets = impactsDeLAvis.stream()
                .map(impact -> new ProjetVue(impact.projectId(), impact.projectName(), impact.level()))
                .distinct()
                .toList();
        return new ElementVue(element.type(), element.id(), signal.source(), signal.externalId(), signal.title(), null,
                signal.severity(), element.date(), null, null, element.profils(), element.rubriques(),
                element.gardeFous(), null, projets, element.abonnements(), element.motifs(), null, null,
                FaitsSource.avis(texteReduit, signal.affected(), utilisations(impactsDeLAvis), bornes), null);
    }

    /** Paquets des composants impactés, chacun avec le niveau et la version de ces impacts ; une version inconnue y est vide. */
    private static Map<String, List<ActionMiseAJour.Utilisation>> utilisations(
            List<ImpactQueries.ImpactView> impactsDeLAvis) {
        Map<String, List<ActionMiseAJour.Utilisation>> parPaquet = new HashMap<>();
        for (ImpactQueries.ImpactView impact : impactsDeLAvis) {
            PackageKey.parse(impact.componentPurl()).map(PackageKey.Purl::key).ifPresent(cle -> parPaquet
                    .computeIfAbsent(cle, absente -> new ArrayList<>())
                    .add(new ActionMiseAJour.Utilisation(impact.level(), Objects.toString(impact.componentVersion(), ""))));
        }
        return parPaquet;
    }

    /**
     * Premières fiches réglementaires validées des espaces de l'appelant (lecture sous la RLS), candidates à l'union.
     * Garde-fou de la source (ADR-0018) : la lecture ne renvoie que des fiches validées, jamais une fiche en attente,
     * quel que soit le profil.
     */
    private static List<UnionProfils.Candidat<ElementVue>> fichesValidees(List<FichesReglementaires.FicheDatee> premieres,
            Caller caller) {
        return premieres.stream()
                .filter(fiche -> caller.memberOf(fiche.espaceId()))
                .map(fiche -> new UnionProfils.Candidat<>(VeilleProfilsResource.FICHE_REGLEMENTAIRE + ":" + fiche.id(),
                        Set.of(VeilleProfilsResource.CATEGORIE_TEXTES), true,
                        esquisse(VeilleProfilsResource.FICHE_REGLEMENTAIRE, fiche.id(),
                                fiche.publication().atStartOfDay(ZoneOffset.UTC).toInstant())))
                .toList();
    }

    /** Lien restituable : seules les adresses absolues http et https le sont (XSS). */
    static Optional<String> lienHttp(String lien) {
        return Optional.ofNullable(lien).map(String::strip)
                .filter(adresse -> commencePar(adresse, "https://") || commencePar(adresse, "http://"));
    }

    private static boolean commencePar(String texte, String prefixe) {
        return texte.regionMatches(true, 0, prefixe, 0, prefixe.length());
    }
}
