package io.argos.aigateway;

/**
 * Nature de l'élément de veille qu'un résumé IA conservé décrit (IAG-06). Les valeurs sont celles de la colonne
 * {@code ia_resume.nature} (contrainte {@code ia_resume_nature_ck}) ; la nature et l'élément identifient le résumé avec la
 * version du prompt.
 */
public enum NatureResume {
    /** Actualité d'une source web (page « Actualités »). */
    ACTUALITE,
    /** Avis de sécurité de « Ma veille ». */
    AVIS_SECURITE
}
