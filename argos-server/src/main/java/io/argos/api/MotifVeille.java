package io.argos.api;

import java.util.UUID;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * Motif pour lequel un élément est restitué (SUJ-10) : un sujet suivi, ou un abonnement qui ne passe pas par un sujet.
 *
 * <p>Un élément retenu par plusieurs sujets ou abonnements de l'utilisateur est restitué une seule fois, avec tous ses
 * motifs. Le libellé d'un sujet est celui de sa fiche ; celui d'un abonnement énumère ses filtres, par exemple
 * {@code TECHNOLOGY=rust}. Les deux sont des données de l'utilisateur ou de l'exploitant, rendues comme texte.
 *
 * @param type    {@code SUJET} ou {@code ABONNEMENT}
 * @param id      identifiant du sujet, ou identifiant de l'abonnement
 * @param libelle libellé affichable
 */
@Schema(name = "MotifVeille", description = "Sujet ou abonnement pour lequel un élément est restitué (SUJ-10)")
public record MotifVeille(Type type, String id, String libelle) {

    /** Nature d'un motif. */
    @Schema(name = "TypeMotifVeille")
    public enum Type { SUJET, ABONNEMENT }

    /** Motif tiré d'un sujet du catalogue. */
    public static MotifVeille sujet(String identifiant, String libelle) {
        return new MotifVeille(Type.SUJET, identifiant, libelle);
    }

    /** Motif tiré d'un abonnement dont un filtre, autre que {@code SUJET}, a retenu l'élément. */
    public static MotifVeille abonnement(UUID identifiant, String libelle) {
        return new MotifVeille(Type.ABONNEMENT, identifiant.toString(), libelle);
    }
}
