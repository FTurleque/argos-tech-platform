package io.argos.signal.web;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.aigateway.DemandeResume;
import io.argos.aigateway.EntreeIa;
import io.argos.aigateway.NatureResume;
import io.argos.aigateway.ProductionResumes;
import io.argos.aigateway.RegistrePrompts;
import io.argos.aigateway.ReponseIa;
import io.argos.aigateway.ResumesConserves;

/**
 * Résumés en français des éléments d'une page de veille, pour l'utilisateur qui a choisi « faits et résumé » (IAG-06).
 *
 * <p>La lecture ne fait jamais d'appel au modèle : elle lit en une requête les résumés déjà conservés des éléments de la
 * page, sous la RLS avec le compte de l'appelant, et demande en arrière-plan ceux qui manquent
 * ({@link ProductionResumes}, idempotente par sa clé). Le résumé d'un élément paraît à une consultation suivante. Seuls le
 * titre et le texte de la source, contenu externe non fiable de classe publique, sont transmis au modèle ; un élément sans
 * texte n'a rien à résumer au-delà de son titre et n'est pas demandé. Cette classe n'est appelée que pour le contenu
 * {@code FAITS_ET_RESUME} : avec les faits seuls, aucune lecture ni aucune demande n'a lieu (IAG-06-S4).
 */
@ApplicationScoped
public class ResumesVeille {

    /** Mention qui accompagne tout résumé produit par l'IA (IAG-05), reprise telle quelle par l'API. */
    public static final String MENTION = ReponseIa.MENTION;

    /**
     * Avis de sécurité de « Ma veille » à résumer.
     *
     * @param id identifiant de l'avis
     * @param titre titre de l'avis, donnée externe
     * @param extrait extrait borné du texte de la source, donnée externe ; blanc : rien à résumer
     * @param espaceId espace auquel l'appel est imputé, {@code null} pour l'instance seule
     */
    public record AvisAResumer(UUID id, String titre, String extrait, UUID espaceId) {
    }

    @Inject
    ResumesConserves conserves;

    @Inject
    ProductionResumes production;

    @Inject
    ActualitesWeb actualites;

    /** Résumés disponibles des actualités de la page, par identifiant ; les absentes sont demandées en arrière-plan. */
    public Map<UUID, String> pourActualites(List<ActualitesWeb.Actualite> page, UUID compteId) {
        List<ElementAResumer> elements = page.stream().map(actualite -> new ElementAResumer(actualite.id(),
                actualite.titre(), actualite.contenu().texte(), ResumesIaActualites.sources(actualite),
                () -> actualites.espaceImpute(actualite.id(), compteId).orElse(null))).toList();
        return resumes(NatureResume.ACTUALITE, RegistrePrompts.RESUME_ACTUALITE, elements, compteId);
    }

    /** Résumés disponibles des avis de la page, par identifiant ; les absents sont demandés en arrière-plan. */
    public Map<UUID, String> pourAvis(List<AvisAResumer> page, UUID compteId) {
        List<ElementAResumer> elements = page.stream().map(avis -> new ElementAResumer(avis.id(), avis.titre(),
                avis.extrait(), List.of(), avis::espaceId)).toList();
        return resumes(NatureResume.AVIS_SECURITE, RegistrePrompts.RESUME_AVIS, elements, compteId);
    }

    /** Élément de la page : contenu à transmettre et imputation de l'appel. */
    private record ElementAResumer(UUID id, String titre, String texte, List<String> sources, Supplier<UUID> espace) {

        /** Contenu transmis au modèle : titre et texte de la source, données externes. */
        List<EntreeIa> entrees() {
            return List.of(EntreeIa.publique("titre", titre), EntreeIa.publique("texte", texte));
        }
    }

    private Map<UUID, String> resumes(NatureResume nature, String tache, List<ElementAResumer> elements, UUID compteId) {
        if (elements.isEmpty()) {
            return Map.of();
        }
        int version = production.version(tache);
        List<ElementAResumer> resumables = elements.stream()
                .filter(element -> element.texte() != null && !element.texte().isBlank()).toList();
        Map<UUID, String> empreintes = new HashMap<>();
        resumables.forEach(element -> empreintes.put(element.id(), DemandeResume.empreinte(element.entrees())));
        Map<UUID, String> disponibles = conserves.lire(nature, empreintes, version, compteId);
        for (ElementAResumer element : resumables) {
            if (!disponibles.containsKey(element.id())) {
                production.demander(new DemandeResume(nature, element.id(), tache, element.entrees(), element.sources(),
                        element.espace()));
            }
        }
        return disponibles;
    }
}
