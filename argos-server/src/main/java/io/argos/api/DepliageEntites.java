package io.argos.api;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.entites.ElementEntite;
import io.argos.entites.EvenementsEntites;
import io.argos.entites.IdentifiantEntite;
import io.argos.entites.OptionInvalideException;
import io.argos.entites.OptionsSuivi;
import io.argos.entites.RegistreEntites;
import io.argos.workspace.subscription.SubscriptionRequest;

/**
 * Dépliage d'un filtre {@code ENTITE} en éléments (ABO-11) : les entités que désigne l'identifiant suivi, puis leurs
 * événements et articles qui respectent les options du filtre, chacun avec le motif de l'entité suivie (SUJ-10). Un
 * identifiant ou des options illisibles en base ne retiennent rien : le refus a eu lieu à la création de l'abonnement.
 */
@ApplicationScoped
class DepliageEntites {

    private static final Logger LOG = Logger.getLogger(DepliageEntites.class);

    /** Élément retenu par un filtre, avec le motif de l'entité suivie. */
    record Retenu(ElementEntite element, MotifVeille motif) {
    }

    @Inject
    RegistreEntites registre;

    @Inject
    EvenementsEntites evenements;

    /** Éléments que retient le filtre ; vide s'il est illisible ou si l'entité n'a aucun élément. */
    List<Retenu> deplier(SubscriptionRequest.Filter filtre) {
        Optional<IdentifiantEntite> suivie = IdentifiantEntite.analyser(filtre.value());
        if (suivie.isEmpty()) {
            LOG.warnf("filtre ENTITE sans identifiant lisible, aucun élément retenu : %s", filtre.value());
            return List.of();
        }
        Optional<OptionsSuivi> options = options(suivie.get(), filtre.options());
        if (options.isEmpty()) {
            return List.of();
        }
        List<ElementEntite> elements = evenements.lire(registre.deplier(suivie.get(), options.get().fonctions()), options.get());
        if (elements.isEmpty()) {
            return List.of();
        }
        String nom = elements.stream().filter(element -> element.entite().equals(suivie.get()))
                .map(ElementEntite::nom).findFirst()
                .orElseGet(() -> registre.noms(List.of(suivie.get())).getOrDefault(suivie.get(), suivie.get().texte()));
        return elements.stream().map(element -> new Retenu(element, motif(suivie.get(), nom, element))).toList();
    }

    private static Optional<OptionsSuivi> options(IdentifiantEntite suivie, SubscriptionRequest.Options choisies) {
        try {
            return Optional.of(choisies == null ? OptionsSuivi.lire(suivie.source().type(), null, null, null, null)
                    : OptionsSuivi.lire(suivie.source().type(), choisies.evenements(), choisies.territoire(),
                            choisies.fonctions(), choisies.formats()));
        } catch (OptionInvalideException illisibles) {
            LOG.warnf(illisibles, "filtre ENTITE %s : options illisibles, aucun élément retenu", suivie.texte());
            return Optional.empty();
        }
    }

    /** Motif d'un élément : l'entité suivie ; pour un article, les indices de son rattachement s'y ajoutent. */
    private static MotifVeille motif(IdentifiantEntite suivie, String nom, ElementEntite element) {
        if (element.indices().isEmpty()) {
            return MotifVeille.entite(suivie.texte(), nom);
        }
        return MotifVeille.entite(suivie.texte(), nom + " : "
                + element.indices().stream().map(indice -> "« " + indice + " »").collect(Collectors.joining(", ")));
    }
}
