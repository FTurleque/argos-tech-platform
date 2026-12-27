package io.argos.aigateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.audit.JournalAppelsIa;

/**
 * Trace des demandes refusées par la passerelle, hors du conteneur (IAG-01-S2, IAG-01-S3) : quel refus laisse une ligne au
 * journal des appels, laquelle, et quel refus n'en laisse aucune.
 */
class PasserelleIaRefusTest extends MontagePasserelleIa {

    private static final String SORTIE_CONFORME = "{\"resume\": \"Quarkus 3.40 est une version LTS.\"}";
    /** Valeur d'essai, sans émetteur : seule sa forme est celle d'un jeton de forge. */
    static final String JETON_D_ESSAI = "ghp_abcdefghijklmnopqrstuvwxyz0123456789";

    private static DemandeIa actualite() {
        return resume(null, EntreeIa.publique("titre", "Quarkus 3.40 LTS"));
    }

    /** Dernière ligne du journal : tâche, version du prompt et issue attendues, sans jeton ni coût. */
    private void verifierRefusTrace(ReponseIa reponse, ReponseIa.Issue issue, int lignes) {
        assertEquals(issue, reponse.issue());
        assertEquals(lignes, journal.entrees.size(), "une ligne par refus : " + issue);
        JournalAppelsIa.Entree entree = journal.entrees.get(lignes - 1);
        assertEquals(RegistrePrompts.RESUME_ACTUALITE, entree.tache());
        assertEquals(passerelle.registre.prompt(RegistrePrompts.RESUME_ACTUALITE).orElseThrow().version(),
                entree.versionPrompt());
        assertEquals(issue.name(), entree.issue());
        assertEquals(0, entree.jetonsEntree());
        assertEquals(0, entree.jetonsSortie());
        assertEquals(0, BigDecimal.ZERO.compareTo(entree.coutEur()));
        assertTrue(fournisseur.requetes.isEmpty(), "aucune requête au fournisseur : " + issue);
    }

    /** IAG-01-S2 : classe interdite, secret, plafond ou quota, chaque refus laisse sa ligne, sans jeton ni requête. */
    @Test
    void iag01S2RefusTraceSansJeton() {
        fournisseur.sortie = SORTIE_CONFORME;
        UUID espace = UUID.randomUUID();
        UUID compte = UUID.randomUUID();
        quotas.espacesEpuises.add(espace);
        quotas.comptesEpuises.add(compte);

        int lignes = 0;
        verifierRefusTrace(passerelle.demander(resume(null, new EntreeIa("texte", "Plan interne", ClasseDonnee.CONFIDENTIAL))),
                ReponseIa.Issue.REFUS_CLASSE, ++lignes);
        verifierRefusTrace(passerelle.demander(resume(null, EntreeIa.publique("texte", "Réglage : " + JETON_D_ESSAI))),
                ReponseIa.Issue.REFUS_DONNEE_SENSIBLE, ++lignes);
        verifierRefusTrace(passerelle.demander(resume(espace, EntreeIa.publique("titre", "Avis"))),
                ReponseIa.Issue.QUOTA_ESPACE, ++lignes);
        verifierRefusTrace(passerelle.demander(resumePourLeCompte(compte)), ReponseIa.Issue.QUOTA_COMPTE, ++lignes);
        quotas.instanceEpuisee = true;
        verifierRefusTrace(passerelle.demander(actualite()), ReponseIa.Issue.PLAFOND_INSTANCE, ++lignes);

        quotas.instanceEpuisee = false;
        verifierDemandeServie(lignes + 1);
    }

    /** Le même montage sert une demande admise : une requête part et une ligne PRODUIT porte ses jetons. */
    private void verifierDemandeServie(int lignes) {
        assertTrue(passerelle.demander(actualite()).produit());
        assertEquals(1, fournisseur.requetes.size());
        assertEquals(lignes, journal.entrees.size());
        JournalAppelsIa.Entree servie = journal.entrees.get(lignes - 1);
        assertEquals("PRODUIT", servie.issue());
        assertEquals(JETONS_ENTREE, servie.jetonsEntree());
        assertEquals(JETONS_SORTIE, servie.jetonsSortie());
    }

    /** IAG-01-S3 : IA désactivée ou compteurs de quota illisibles, la demande est refusée sans ligne ni requête. */
    @Test
    void iag01S3DemandeRefuseeSansLigneAuJournal() {
        fournisseur.sortie = SORTIE_CONFORME;
        DemandeIa alerte = new DemandeIa(RegistrePrompts.RESUME_ALERTE, null,
                List.of(EntreeIa.publique("titre", "Vulnérabilité critique dans org.exemple:lib")), List.of());

        passerelle.active = false;
        assertEquals(ReponseIa.Issue.DESACTIVEE, passerelle.demander(alerte).issue());
        assertEquals(0, quotas.reservations, "refus antérieur à la lecture des quotas");

        passerelle.active = true;
        quotas.illisibles = true;
        assertEquals(ReponseIa.Issue.INDISPONIBLE, passerelle.demander(alerte).issue());
        assertEquals(1, quotas.reservations, "la panne vient de la réservation");

        assertTrue(journal.entrees.isEmpty(), "aucune ligne au journal des appels");
        assertTrue(fournisseur.requetes.isEmpty(), "aucune requête au fournisseur");

        quotas.illisibles = false;
        verifierDemandeServie(1);
    }
}
