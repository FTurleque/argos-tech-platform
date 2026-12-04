package io.argos.api.veille;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.argos.api.SignauxAbonnements;
import io.argos.api.veille.VeilleProfilsResource.ElementVue;
import io.argos.api.veille.VeilleProfilsResource.FaitsVue;
import io.argos.api.veille.VeilleProfilsResource.ProjetVue;
import io.argos.api.veille.VeilleProfilsResource.RubriqueVue;
import io.argos.catalog.PackageKey;
import io.argos.catalog.profil.ManifesteProfil;
import io.argos.catalog.profil.Rubrique;
import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;
import io.argos.impact.AvisImpactants;
import io.argos.impact.ImpactQueries;
import io.argos.regintel.FicheAnalyse;
import io.argos.regintel.FichesReglementaires;
import io.argos.signal.SignalQueries;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Composition d'une page de « Ma veille » (PRF-02, PRF-09, PRF-10) à partir de trois sources triées selon
 * {@link VeilleProfilsResource#ORDRE} : les avis impactant un projet des espaces de l'appelant, lus jusqu'à la fin de la
 * page demandée ; les avis de ses abonnements {@code PERSONAL}, bornés par abonnement ; les fiches réglementaires
 * validées de ses espaces.
 *
 * <p>La page demandée est contenue dans la fusion de ces préfixes. Le total vient d'un décompte par la base des avis
 * impactants hors abonnements, ajouté aux avis des abonnements et aux fiches retenus. Le titre, la gravité, les faits
 * de la source et les projets concernés d'un avis ne sont lus que pour les éléments de la page.
 */
@ApplicationScoped
class CompositionVeille {

    @Inject
    AvisImpactants avisImpactants;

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

    @ConfigProperty(name = "argos.veille.faits.extrait-max", defaultValue = "400")
    int extraitMax;

    @ConfigProperty(name = "argos.veille.faits.paquets-max", defaultValue = "5")
    int paquetsMax;

    @ConfigProperty(name = "argos.veille.faits.versions-max", defaultValue = "10")
    int versionsMax;

    private BornesFaits bornes;

    @PostConstruct
    void initialiser() {
        bornes = new BornesFaits(extraitMax, paquetsMax, versionsMax);
    }

    /** Avis des abonnements {@code PERSONAL} : signaux lus et candidats à l'union. */
    private record Abonnes(Map<UUID, SignalQueries.SignalView> signaux,
            List<UnionProfils.CandidatAbonnement<ElementVue>> candidats) {
    }

    /** Page de la veille de l'appelant pour ses profils actifs. */
    Page<ElementVue> page(List<ManifesteProfil> actifs, Caller caller, Pagination pagination) {
        Set<String> categories = categories(actifs);
        List<AvisImpactants.Avis> premiers = categories.contains(VeilleProfilsResource.CATEGORIE_AVIS)
                ? avisImpactants.premiers(caller.accountId(), caller.espacesMembre(),
                        pagination.decalage() + pagination.taille())
                : List.of();
        List<UnionProfils.Candidat<ElementVue>> candidats = new ArrayList<>();
        premiers.forEach(avis -> candidats.add(candidatAvis(esquisse(avis))));
        if (categories.contains(VeilleProfilsResource.CATEGORIE_TEXTES)) {
            candidats.addAll(fichesValidees(caller));
        }
        Abonnes abonnes = avisDesAbonnementsPersonnels(caller);
        List<ElementVue> tries = UnionProfils.unir(actifs, candidats, abonnes.candidats()).stream()
                .map(CompositionVeille::habiller)
                .sorted(VeilleProfilsResource.ORDRE)
                .toList();
        Page<ElementVue> tranche = Page.extraire(tries, pagination);
        return Page.depuis(completer(tranche.items(), abonnes, caller), pagination,
                total(tries, premiers, abonnes, caller));
    }

    /**
     * Nombre d'éléments de l'union. Les avis impactants hors abonnements sont comptés par la base quand les profils en
     * retiennent : leur filtre est le même pour tous les avis, retenus ou bloqués ensemble.
     */
    private long total(List<ElementVue> tries, List<AvisImpactants.Avis> premiers, Abonnes abonnes, Caller caller) {
        Set<UUID> impactants = premiers.stream().map(AvisImpactants.Avis::signalId).collect(Collectors.toSet());
        long horsImpacts = tries.stream()
                .filter(element -> !estAvis(element) || abonnes.signaux().containsKey(element.id()))
                .count();
        boolean impactantsRetenus = tries.stream()
                .anyMatch(element -> estAvis(element) && impactants.contains(element.id()));
        return impactantsRetenus
                ? horsImpacts + avisImpactants.compterHors(caller.accountId(), caller.espacesMembre(),
                        abonnes.signaux().keySet())
                : horsImpacts;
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

    private static boolean estAvis(ElementVue element) {
        return VeilleProfilsResource.AVIS_SECURITE.equals(element.type());
    }

    /** Avis réduit à son identité et à sa date, qui suffisent à le filtrer et à le trier. */
    private static ElementVue esquisse(AvisImpactants.Avis avis) {
        return new ElementVue(VeilleProfilsResource.AVIS_SECURITE, avis.signalId(), null, null, null, null, null,
                avis.date(), null, null, List.of(), List.of(), List.of(), null, List.of(), List.of(), null, null, null);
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
    private Abonnes avisDesAbonnementsPersonnels(Caller caller) {
        List<SubscriptionService.Subscription> personnels = subscriptions
                .activeFor(caller.accountId(), caller.espacesMembre()).stream()
                .filter(abonnement -> "PERSONAL".equals(abonnement.scope())
                        && caller.accountId().equals(abonnement.ownerUserId()))
                .toList();
        if (personnels.isEmpty()) {
            return new Abonnes(Map.of(), List.of());
        }
        SignauxAbonnements.Correspondances retenus = signauxAbonnements.pour(personnels, caller);
        List<UnionProfils.CandidatAbonnement<ElementVue>> candidats = new ArrayList<>();
        for (SignalQueries.SignalView signal : retenus.signaux().values()) {
            ElementVue element = esquisse(new AvisImpactants.Avis(signal.id(),
                    signal.publishedAt() != null ? signal.publishedAt() : signal.modifiedAt()));
            candidats.add(new UnionProfils.CandidatAbonnement<>(candidatAvis(element),
                    retenus.retenusPar().getOrDefault(signal.id(), Set.of())));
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
                retenu.abonnements(), element.mentionIa(), element.mentionSource(), element.faits());
    }

    /**
     * Contenu des éléments de la page. Avis : signaux lus en une requête (jamais un signal par avis), puis projets
     * concernés et paquets utilisés d'après leurs impacts actifs dans les espaces de l'appelant. Fiches réglementaires :
     * extraits de leurs textes officiels, lus en une requête.
     */
    private List<ElementVue> completer(List<ElementVue> elements, Abonnes abonnes, Caller caller) {
        List<UUID> avis = elements.stream().filter(CompositionVeille::estAvis).map(ElementVue::id).toList();
        Map<UUID, SignalQueries.SignalView> lus = new LinkedHashMap<>(abonnes.signaux());
        lus.putAll(signaux.findAll(avis.stream().filter(id -> !lus.containsKey(id)).toList()));
        Map<UUID, List<ImpactQueries.ImpactView>> impactsParAvis = impactsDesMembres(avis, caller);
        Map<String, String> extraits = fiches.extraitsDesTextes(
                elements.stream().filter(element -> !estAvis(element)).map(ElementVue::identifiant).toList());
        return elements.stream()
                .map(element -> estAvis(element)
                        ? completerAvis(element, lus.get(element.id()), impactsParAvis.getOrDefault(element.id(), List.of()))
                        : avecFaits(element, FaitsSource.texte(extraits.get(element.identifiant()), bornes)))
                .toList();
    }

    private static ElementVue avecFaits(ElementVue element, FaitsVue faits) {
        return new ElementVue(element.type(), element.id(), element.source(), element.identifiant(), element.titre(),
                element.resume(), element.gravite(), element.date(), element.dateEffet(), element.lien(), element.profils(),
                element.rubriques(), element.gardeFous(), element.mentionValidation(), element.projets(),
                element.abonnements(), element.mentionIa(), element.mentionSource(), faits);
    }

    private Map<UUID, List<ImpactQueries.ImpactView>> impactsDesMembres(List<UUID> avis, Caller caller) {
        return impacts.forSignals(avis, caller.accountId(), caller.espacesMembre()).stream()
                .filter(impact -> caller.memberOf(impact.espaceId()))
                .collect(Collectors.groupingBy(ImpactQueries.ImpactView::signalId));
    }

    private ElementVue completerAvis(ElementVue element, SignalQueries.SignalView signal,
            List<ImpactQueries.ImpactView> impactsDeLAvis) {
        List<ProjetVue> projets = impactsDeLAvis.stream()
                .map(impact -> new ProjetVue(impact.projectId(), impact.projectName(), impact.level()))
                .distinct()
                .toList();
        return new ElementVue(element.type(), element.id(), signal.source(), signal.externalId(), signal.title(), null,
                signal.severity(), element.date(), null, null, element.profils(), element.rubriques(),
                element.gardeFous(), null, projets, element.abonnements(), null, null,
                FaitsSource.avis(signal.summary(), signal.affected(), versionsUtilisees(impactsDeLAvis), bornes));
    }

    /** Paquets des composants impactés, chacun avec les versions de ces composants ; une version inconnue y est vide. */
    private static Map<String, Set<String>> versionsUtilisees(List<ImpactQueries.ImpactView> impactsDeLAvis) {
        Map<String, Set<String>> versions = new HashMap<>();
        for (ImpactQueries.ImpactView impact : impactsDeLAvis) {
            PackageKey.parse(impact.componentPurl()).map(PackageKey.Purl::key).ifPresent(cle -> versions
                    .computeIfAbsent(cle, absente -> new HashSet<>())
                    .add(Objects.toString(impact.componentVersion(), "")));
        }
        return versions;
    }

    /** Fiches réglementaires validées des espaces de l'appelant (lecture sous la RLS). */
    private List<UnionProfils.Candidat<ElementVue>> fichesValidees(Caller caller) {
        List<UnionProfils.Candidat<ElementVue>> candidats = new ArrayList<>();
        for (FichesReglementaires.Fiche fiche : fiches.fiches(caller.accountId(), caller.espacesMembre(),
                Optional.empty())) {
            // Garde-fou de la source (ADR-0018) : une fiche non validée n'est jamais candidate, quel que soit le profil.
            if (fiche.etat() != FichesReglementaires.Etat.VALIDEE || !caller.memberOf(fiche.espaceId())) {
                continue;
            }
            ElementVue element = new ElementVue(VeilleProfilsResource.FICHE_REGLEMENTAIRE, fiche.id(), fiche.source(),
                    fiche.referenceOfficielle(), fiche.titreOfficiel(), fiche.resume(), null,
                    fiche.publication() == null ? null : fiche.publication().atStartOfDay(ZoneOffset.UTC).toInstant(),
                    fiche.effet(), lienHttp(fiche.lienOfficiel()).orElse(null), List.of(), List.of(), List.of(),
                    FicheAnalyse.MENTION_VALIDEE, List.of(), List.of(),
                    fiche.resume() == null ? null : fiche.mentionIa(), fiche.mentionSource(), null);
            candidats.add(new UnionProfils.Candidat<>(VeilleProfilsResource.FICHE_REGLEMENTAIRE + ":" + fiche.id(),
                    Set.of(VeilleProfilsResource.CATEGORIE_TEXTES), true, element));
        }
        return candidats;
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
