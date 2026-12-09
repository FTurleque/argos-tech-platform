package io.argos.api;

import java.util.UUID;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * Motif pour lequel un élément est restitué (SUJ-10) : un sujet suivi, une entité suivie, ou un abonnement qui ne passe
 * ni par un sujet ni par une entité.
 *
 * <p>Un élément retenu par plusieurs sujets ou abonnements de l'utilisateur est restitué une seule fois, avec tous ses
 * motifs. Le libellé d'un sujet est celui de sa fiche ; celui d'un abonnement énumère ses filtres, par exemple
 * {@code TECHNOLOGY=rust}. Les deux sont des données de l'utilisateur ou de l'exploitant, rendues comme texte.
 *
 * @param type    {@code SUJET}, {@code ENTITE} ou {@code ABONNEMENT}
 * @param id      identifiant du sujet, identifiant de l'entité ({@code <source>:<identifiant>}), ou identifiant de
 *                l'abonnement
 * @param libelle libellé affichable
 */
@Schema(name = "MotifVeille", description = "Sujet ou abonnement pour lequel un élément est restitué (SUJ-10)")
public record MotifVeille(Type type, String id, String libelle) {

    /** Nature d'un motif. */
    @Schema(name = "TypeMotifVeille")
    public enum Type { SUJET, ABONNEMENT, ENTITE }

    /** Motif tiré d'un sujet du catalogue. */
    public static MotifVeille sujet(String identifiant, String libelle) {
        return new MotifVeille(Type.SUJET, identifiant, libelle);
    }

    /** Motif tiré d'une entité suivie ({@code <source>:<identifiant>}, ABO-11). */
    public static MotifVeille entite(String identifiant, String libelle) {
        return new MotifVeille(Type.ENTITE, identifiant, libelle);
    }

    /** Motif tiré d'un abonnement dont un filtre, autre que {@code SUJET}, a retenu l'élément. */
    public static MotifVeille abonnement(UUID identifiant, String libelle) {
        return new MotifVeille(Type.ABONNEMENT, identifiant.toString(), libelle);
    }
}
