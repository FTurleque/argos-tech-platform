package io.argos.aigateway;

/**
 * Rejet d'une sortie de modèle par {@link ValidationSortie} (IAG-04) : le motif seul (IAG-09), jamais le texte ni les
 * entrées, et sans pile, le rejet étant un résultat attendu de la validation.
 */
final class SortieNonConforme extends Exception {

    /** Contrôle qui a rejeté la sortie, repris tel quel par le compteur et le journal de la passerelle. */
    enum Motif {
        /** Génération que le fournisseur signale arrêtée à la borne de jetons, JSON complet ou non (IAG-07). */
        COUPEE_A_LA_BORNE,
        /** Pas de JSON lisible : sortie vide, texte libre ou JSON incomplet. */
        JSON_ILLISIBLE,
        /** JSON hors du schéma : pas un objet, champ obligatoire absent ou vide, type ou date non conforme. */
        SCHEMA,
        /** Texte ou liste plus long que la borne du champ. */
        HORS_BORNE,
        /** Texte qui n'est pas du français en alphabet latin (IAG-08). */
        LANGUE,
        /** Résumé qui recopie une entrée (IAG-08). */
        COPIE_ENTREE,
        /** Résumé qui contient un lien absent des entrées (IAG-15). */
        LIEN_INCONNU
    }

    private static final long serialVersionUID = 1L;

    private final Motif motif;

    SortieNonConforme(Motif motif) {
        super(motif.name(), null, false, false);
        this.motif = motif;
    }

    Motif motif() {
        return motif;
    }
}
