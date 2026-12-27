package io.argos.aigateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Données remises au modèle, hors du conteneur : classes RESTRICTED et INTERNAL (IAG-02-S3, -S4), secrets refusés
 * (IAG-16), données personnelles masquées (IAG-17). Les motifs reconnus sont vérifiés un à un par
 * {@code FiltreDonneesTest}.
 */
class PasserelleIaDonneesTest extends MontagePasserelleIa {

    @BeforeEach
    void programmerUneSortieConforme() {
        fournisseur.sortie = "{\"resume\": \"Résumé.\"}";
    }

    private long masquees(int nombre) {
        return journal.entrees.stream().filter(entree -> entree.issue().equals("PRODUIT")
                && entree.donneesMasquees() == nombre).count();
    }

    /** Le même montage transmet une demande publique et réserve un appel : les absences qui précèdent ont un sens. */
    private void verifierDemandePubliqueTransmise() {
        assertTrue(passerelle.demander(resume(null, EntreeIa.publique("titre", "Avis public"))).produit());
        assertEquals(1, fournisseur.requetes.size());
        assertEquals(1, quotas.reservations);
    }

    /** IAG-02-S3 : une seule entrée RESTRICTED est refusée sans envoi, le refus est journalisé et ne réserve rien. */
    @Test
    void iag02S3DonneeRestreinteRefuseeSansQuota() {
        UUID espace = UUID.randomUUID();

        ReponseIa reponse = passerelle.demander(resume(espace, new EntreeIa("texte", "Rapport d'audit", ClasseDonnee.RESTRICTED)));

        assertEquals(ReponseIa.Issue.REFUS_CLASSE, reponse.issue());
        assertTrue(fournisseur.requetes.isEmpty(), "aucune donnée envoyée au fournisseur");
        assertEquals(1, journal.entrees.stream().filter(entree -> entree.issue().equals("REFUS_CLASSE")
                && espace.equals(entree.espaceId()) && entree.jetonsEntree() == 0).count());
        assertEquals(0, quotas.reservations, "un refus ne consomme aucun quota");
        verifierDemandePubliqueTransmise();
    }

    /** IAG-02-S4 : une entrée INTERNAL, avec une entrée PUBLIC, parvient au fournisseur. */
    @Test
    void iag02S4DonneeInterneTransmise() {
        ReponseIa reponse = passerelle.demander(resume(null, EntreeIa.publique("titre", "Avis"),
                new EntreeIa("projets", "service-paiement", ClasseDonnee.INTERNAL)));

        assertTrue(reponse.produit());
        assertEquals(1, fournisseur.requetes.size());
        String message = derniereRequete().message();
        assertTrue(message.contains("<donnee nom=\"projets\" classe=\"INTERNAL\">service-paiement</donnee>"), message);
        assertTrue(message.contains("<donnee nom=\"titre\" classe=\"PUBLIC\">Avis</donnee>"), message);
    }

    /** IAG-16-S1 : un jeton de forge dans une entrée publique fait refuser la demande, sans envoi ni réservation. */
    @Test
    void iag16S1JetonDeForgeRefuseSansEnvoiNiQuota() {
        ReponseIa reponse = passerelle.demander(resume(null,
                EntreeIa.publique("texte", "Configuration : token=" + PasserelleIaRefusTest.JETON_D_ESSAI)));

        assertEquals(ReponseIa.Issue.REFUS_DONNEE_SENSIBLE, reponse.issue());
        assertTrue(fournisseur.requetes.isEmpty(), "aucun secret envoyé au fournisseur");
        assertEquals(1, journal.issues("REFUS_DONNEE_SENSIBLE"));
        assertFalse(journal.entrees.toString().contains(PasserelleIaRefusTest.JETON_D_ESSAI), "le journal ne recopie pas le jeton");
        assertEquals(0, quotas.reservations, "un refus ne consomme aucun quota");
        verifierDemandePubliqueTransmise();
    }

    /** IAG-16-S2 : identifiant d'avis, coordonnées de paquet, version et adresse IP parviennent inchangés. */
    @Test
    void iag16S2IdentifiantsPublicsTransmisInchanges() {
        String texte = "CVE-2026-12345 touche org.exemple:lib 1.2.3 (GHSA-abcd-efgh-ijkl) ; hôte 192.168.10.20.";

        assertTrue(passerelle.demander(resume(null, EntreeIa.publique("texte", texte))).produit());

        assertTrue(derniereRequete().message().contains(texte), derniereRequete().message());
    }

    /** IAG-17-S1 : une adresse électronique est masquée avant l'envoi et comptée au journal, sans sa valeur. */
    @Test
    void iag17S1AdresseElectroniqueMasqueeEtComptee() {
        ReponseIa reponse = passerelle.demander(resume(null,
                EntreeIa.publique("texte", "Écrire à alice.martin@exemple.fr pour signaler la faille.")));

        assertTrue(reponse.produit());
        String envoye = derniereRequete().message();
        assertFalse(envoye.contains("alice.martin"), envoye);
        assertTrue(envoye.contains("Écrire à [courriel masqué] pour signaler la faille."), envoye);
        assertEquals(1, masquees(1));
        assertFalse(journal.entrees.toString().contains("alice.martin"), "le journal ne porte pas l'adresse");
    }

    /** IAG-17-S2 : une entrée sans donnée personnelle est transmise telle quelle, zéro valeur masquée au journal. */
    @Test
    void iag17S2EntreeSansDonneePersonnelleTransmiseTelleQuelle() {
        String texte = "Une faille touche glob avant la version 10.4.5, qui la corrige.";

        assertTrue(passerelle.demander(resume(null, EntreeIa.publique("texte", texte))).produit());

        assertTrue(derniereRequete().message().contains("classe=\"PUBLIC\">" + texte + "</donnee>"), derniereRequete().message());
        assertEquals(1, masquees(0));
    }
}
