package io.argos.scm;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Propriétaires de dépôts que le serveur accepte de lire avec ses jetons de forge, réglés par l'exploitant
 * ({@code argos.scm.github.proprietaires-admis}, {@code argos.scm.gitlab.proprietaires-admis}).
 *
 * <ul>
 *   <li>Le propriétaire d'un dépôt GitHub est le premier segment de {@code owner/repo} ; celui d'un dépôt GitLab est
 *       son espace de noms ({@code groupe} ou {@code groupe/sous-groupe}). Comparaison insensible à la casse.</li>
 *   <li>Un groupe GitLab admis couvre ses sous-groupes, par segments entiers : {@code groupe} admet
 *       {@code groupe/sous/projet}, pas {@code groupe-bis/projet}.</li>
 *   <li>Un identifiant GitLab numérique n'a pas de propriétaire déductible sans interroger la forge : il est refusé
 *       quand la liste s'applique.</li>
 *   <li>La liste ne s'applique qu'à une forge dotée d'un jeton non blanc ; avec un jeton, une liste vide n'admet
 *       aucun propriétaire. Une forge sans jeton ne sert que des dépôts publics et n'est pas restreinte.</li>
 * </ul>
 *
 * <p>Fonction pure de la configuration : aucun appel réseau, aucun état modifiable.
 */
public final class ProprietairesAdmis {

    private static final String GITHUB = "GITHUB";
    private static final String GITLAB = "GITLAB";
    private static final Pattern NUMERIQUE = Pattern.compile("\\d+");

    private final boolean listeGithubAppliquee;
    private final boolean listeGitlabAppliquee;
    private final List<String> proprietairesGithub;
    private final List<String> groupesGitlab;

    private ProprietairesAdmis(boolean listeGithubAppliquee, boolean listeGitlabAppliquee, List<String> proprietairesGithub,
            List<String> groupesGitlab) {
        this.listeGithubAppliquee = listeGithubAppliquee;
        this.listeGitlabAppliquee = listeGitlabAppliquee;
        this.proprietairesGithub = proprietairesGithub;
        this.groupesGitlab = groupesGitlab;
    }

    /** Propriétaires admis lus dans les paramètres des forges. */
    public static ProprietairesAdmis depuis(ParametresForges parametres) {
        return new ProprietairesAdmis(jetonRenseigne(parametres.githubToken()), jetonRenseigne(parametres.gitlabToken()),
                normalises(parametres.githubProprietairesAdmis()), normalises(parametres.gitlabProprietairesAdmis()));
    }

    /** Vrai si la liste s'applique à la forge, c'est-à-dire si un jeton y est configuré. */
    public boolean listeAppliquee(String forge) {
        return switch (forgeNormalisee(forge)) {
            case GITHUB -> listeGithubAppliquee;
            case GITLAB -> listeGitlabAppliquee;
            default -> false;
        };
    }

    /** Vrai si la forge est dotée d'un jeton mais d'aucun propriétaire admis : elle ne lit alors aucun dépôt. */
    public boolean refuseTout(String forge) {
        String forgeNormalisee = forgeNormalisee(forge);
        return listeAppliquee(forgeNormalisee) && (GITHUB.equals(forgeNormalisee) ? proprietairesGithub : groupesGitlab).isEmpty();
    }

    /**
     * Vrai si le serveur peut lire ce dépôt : forge sans jeton, ou propriétaire inscrit dans la liste. Une forge
     * inconnue est admise ici et refusée par le lecteur qui ne sait pas la lire.
     */
    public boolean admis(String forge, String identifiant) {
        String forgeNormalisee = forgeNormalisee(forge);
        if (!listeAppliquee(forgeNormalisee)) {
            return true;
        }
        return proprietaire(forgeNormalisee, identifiant)
                .map(proprietaire -> estInscrit(forgeNormalisee, proprietaire))
                .orElse(false);
    }

    /**
     * Propriétaire refusé d'un dépôt : celui extrait de l'identifiant, ou l'identifiant entier s'il ne s'en déduit pas
     * (identifiant GitLab numérique) ; vide si le dépôt est admis.
     */
    public Optional<String> proprietaireRefuse(String forge, String identifiant) {
        if (admis(forge, identifiant)) {
            return Optional.empty();
        }
        String saisi = identifiant == null ? "" : identifiant.strip();
        return Optional.of(proprietaire(forgeNormalisee(forge), identifiant).orElse(saisi));
    }

    /**
     * Refuse un dépôt dont le propriétaire n'est pas admis, avant toute requête vers la forge.
     *
     * @throws ProprietaireNonAdmis si la liste s'applique et que le propriétaire n'y figure pas ou ne se déduit pas
     */
    public void verifier(String forge, String identifiant) {
        Optional<String> refuse = proprietaireRefuse(forge, identifiant);
        if (refuse.isPresent()) {
            throw new ProprietaireNonAdmis(forgeNormalisee(forge), refuse.get());
        }
    }

    /** Refuse un dépôt rattaché dont le propriétaire n'est pas admis, avant toute requête vers la forge. */
    public void verifier(RepositoryRef ref) {
        verifier(ref.provider(), ref.repository());
    }

    /**
     * Propriétaire déduit de l'identifiant, en minuscules : premier segment pour GitHub, espace de noms pour GitLab.
     * Vide s'il ne se déduit pas (identifiant GitLab numérique ou sans espace de noms, forme GitHub invalide).
     */
    static Optional<String> proprietaire(String forge, String identifiant) {
        if (identifiant == null || identifiant.isBlank()) {
            return Optional.empty();
        }
        String texte = identifiant.strip().toLowerCase(Locale.ROOT);
        int derniereBarre = texte.lastIndexOf('/');
        return switch (forgeNormalisee(forge)) {
            case GITHUB -> ForgeHttp.depotGithubValide(texte) ? Optional.of(texte.substring(0, texte.indexOf('/')))
                    : Optional.empty();
            case GITLAB -> NUMERIQUE.matcher(texte).matches() || derniereBarre <= 0 ? Optional.empty()
                    : Optional.of(texte.substring(0, derniereBarre));
            default -> Optional.empty();
        };
    }

    private boolean estInscrit(String forge, String proprietaire) {
        if (GITHUB.equals(forge)) {
            return proprietairesGithub.contains(proprietaire);
        }
        return groupesGitlab.stream().anyMatch(groupe -> proprietaire.equals(groupe) || proprietaire.startsWith(groupe + "/"));
    }

    private static String forgeNormalisee(String forge) {
        return forge == null ? "" : forge.strip().toUpperCase(Locale.ROOT);
    }

    private static boolean jetonRenseigne(Optional<String> jeton) {
        return jeton.filter(valeur -> !valeur.isBlank()).isPresent();
    }

    /** Entrées en minuscules, sans espaces ni « / » de tête ou de fin ; les entrées vides sont ignorées. */
    private static List<String> normalises(List<String> entrees) {
        if (entrees == null) {
            return List.of();
        }
        return entrees.stream()
                .map(entree -> entree == null ? "" : sansBarresExtremes(entree.strip().toLowerCase(Locale.ROOT)))
                .filter(entree -> !entree.isEmpty())
                .distinct()
                .toList();
    }

    private static String sansBarresExtremes(String entree) {
        int debut = 0;
        int fin = entree.length();
        while (debut < fin && entree.charAt(debut) == '/') {
            debut++;
        }
        while (fin > debut && entree.charAt(fin - 1) == '/') {
            fin--;
        }
        return entree.substring(debut, fin);
    }

    /** Description sans les propriétaires admis : seule l'application de la liste par forge est indiquée. */
    @Override
    public String toString() {
        return "ProprietairesAdmis[listeGithub=" + listeGithubAppliquee + ", listeGitlab=" + listeGitlabAppliquee + "]";
    }
}
