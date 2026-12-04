package io.argos.api.veille;

/**
 * Bornes d'affichage des faits d'un élément de veille (PRF-11, décision du porteur du 2026-12-04).
 *
 * @param extrait  longueur maximale de l'extrait du texte de la source, en caractères
 * @param paquets  nombre maximal de paquets détaillés pour un avis
 * @param versions nombre maximal de versions énumérées quand la source ne donne pas d'intervalle
 */
record BornesFaits(int extrait, int paquets, int versions) {

    BornesFaits {
        if (extrait < 1 || paquets < 1 || versions < 1) {
            throw new IllegalArgumentException("les bornes argos.veille.faits.* doivent être positives");
        }
    }
}
