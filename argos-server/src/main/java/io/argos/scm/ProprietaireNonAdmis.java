package io.argos.scm;

/**
 * Lecture refusée avant toute requête : le propriétaire du dépôt n'est pas inscrit dans la liste des propriétaires
 * admis de sa forge, réglée par l'exploitant (INV-15, PIN-07, REG-10). Le message nomme la forge et le propriétaire
 * saisi, jamais la liste admise ni le jeton.
 */
public class ProprietaireNonAdmis extends ScmException {

    private static final long serialVersionUID = 1L;

    private final String forge;
    private final String proprietaire;

    /**
     * @param forge forge du dépôt ({@code GITHUB} ou {@code GITLAB})
     * @param proprietaire propriétaire extrait de l'identifiant, ou identifiant entier si aucun ne s'en déduit
     */
    public ProprietaireNonAdmis(String forge, String proprietaire) {
        super("propriétaire non admis pour " + forge + " : " + proprietaire, null);
        this.forge = forge;
        this.proprietaire = proprietaire;
    }

    /** Forge du dépôt refusé. */
    public String forge() {
        return forge;
    }

    /** Propriétaire saisi, ou identifiant entier si aucun propriétaire ne s'en déduit. */
    public String proprietaire() {
        return proprietaire;
    }
}
