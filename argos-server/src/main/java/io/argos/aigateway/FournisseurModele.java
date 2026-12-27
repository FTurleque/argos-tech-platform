package io.argos.aigateway;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;

/**
 * Fournisseur de modèles, connu de la seule passerelle (arc42 §5.5 règle 3). Les implémentations livrées sont
 * {@code io.argos.aigateway.ollama.FournisseurOllama} (fournisseur local, coût nul) et
 * {@code io.argos.aigateway.heimdall.FournisseurHeimdall} (passerelle locale HEIMDALL, désactivée par défaut, réservée
 * aux tâches de résumé) ; {@link FournisseurModeleParTache} choisit entre elles. Le contrat reste indépendant du
 * fournisseur (R-08).
 */
public interface FournisseurModele {

    /**
     * Requête : tâche, modèle, consignes système, message utilisateur (données balisées), schéma JSON de sortie et nombre
     * maximal de jetons que le modèle peut produire (IAG-07) ; la passerelle rejette une sortie coupée à cette borne.
     * La tâche permet au fournisseur de reconnaître les demandes qu'il sert.
     */
    record Requete(String tache, String modele, String consignes, String message, Map<String, Object> schema,
            int jetonsSortieMax) {
    }

    /**
     * Réponse brute : texte produit, modèle effectif, jetons d'entrée et de sortie, coût en euros, et arrêt de la
     * génération à la borne de jetons quand le fournisseur le signale (IAG-07).
     */
    record Reponse(String texte, String modele, int jetonsEntree, int jetonsSortie, BigDecimal coutEur,
            boolean coupeeALaBorne) {

        /** Réponse d'une génération que le fournisseur ne signale pas arrêtée à la borne. */
        public Reponse(String texte, String modele, int jetonsEntree, int jetonsSortie, BigDecimal coutEur) {
            this(texte, modele, jetonsEntree, jetonsSortie, coutEur, false);
        }
    }

    /**
     * Refus du fournisseur prononcé avant toute inférence : la demande n'a consommé aucune ressource du modèle et la
     * passerelle rend le quota réservé. Un refus qui n'a pas cette nature (réponse en erreur après admission, délai
     * dépassé, réponse illisible) lève une {@link IOException} ordinaire : son issue est inconnue et le quota reste compté.
     */
    class RefusAvantInference extends IOException {

        private static final long serialVersionUID = 1L;

        public RefusAvantInference(String message) {
            super(message);
        }
    }

    /**
     * Panne dont le quota réservé reste compté, quelle qu'en soit la cause, connexion impossible comprise. Un fournisseur
     * qui ne rend le quota que pour ses refus antérieurs à l'inférence la lève à la place de l'erreur du client HTTP,
     * gardée en cause.
     */
    class PanneComptee extends IOException {

        private static final long serialVersionUID = 1L;

        public PanneComptee(String message, IOException cause) {
            super(message, cause);
        }
    }

    /** Nom court du fournisseur qui traite cette tâche, tracé avec chaque appel. */
    String nom(String tache);

    /**
     * Exécute la requête. Lève {@link RefusAvantInference} si le fournisseur refuse la demande avant toute inférence,
     * {@link PanneComptee} pour une panne dont le quota reste compté même si la connexion n'a pas abouti,
     * une autre {@link IOException} s'il est injoignable, répond en erreur, renvoie une réponse illisible ou dépasse le
     * délai configuré, et {@link InterruptedException} si l'attente de la réponse est interrompue.
     */
    Reponse executer(Requete requete) throws IOException, InterruptedException;
}
