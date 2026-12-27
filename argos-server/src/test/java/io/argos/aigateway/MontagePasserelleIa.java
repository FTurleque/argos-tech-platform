package io.argos.aigateway;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.eclipse.microprofile.config.Config;
import org.junit.jupiter.api.BeforeEach;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.audit.JournalAppelsIa;
import io.argos.commun.ErreurBase;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;

/**
 * Passerelle IA montée hors du conteneur, commune aux classes {@code PasserelleIa*Test} sans base : fournisseur de
 * modèles, quotas et journal des appels simulés en mémoire, remis à neuf avant chaque test.
 */
abstract class MontagePasserelleIa {

    static final String MODELE_PAR_DEFAUT = "qwen2.5:1.5b";
    static final String MODELE_FICHE = "qwen2.5:0.5b";
    static final int JETONS_ENTREE = 42;
    static final int JETONS_SORTIE = 17;
    static final int JETONS_SORTIE_MAX = 400;
    static final int JETONS_SORTIE_MAX_AVIS = 200;
    static final String COMPTEUR_REJETS = "argos.ia.sorties.rejetees";
    private static final int TAILLE_MAX_ENTREE = 8000;
    private static final int ORDINAL_SOURCE = 100;

    FournisseurProgramme fournisseur;
    QuotasEnMemoire quotas;
    JournalEnMemoire journal;
    PasserelleIa passerelle;
    BornesSortieIa bornes;

    @BeforeEach
    void preparer() {
        fournisseur = new FournisseurProgramme();
        quotas = new QuotasEnMemoire();
        journal = new JournalEnMemoire();
        passerelle = new PasserelleIa();
        passerelle.registre = new RegistrePrompts();
        passerelle.quotas = quotas;
        passerelle.fournisseur = fournisseur;
        passerelle.journal = journal;
        passerelle.json = new ObjectMapper();
        passerelle.config = configuration(Map.of("argos.ia.modeles." + RegistrePrompts.FICHE_REGLEMENTAIRE, MODELE_FICHE));
        bornes = new BornesSortieIa();
        bornes.registre = passerelle.registre;
        bornes.config = configuration(Map.of("argos.ia.jetons-sortie-max." + RegistrePrompts.RESUME_AVIS,
                Integer.toString(JETONS_SORTIE_MAX_AVIS)));
        bornes.jetonsSortieMaxParDefaut = JETONS_SORTIE_MAX;
        passerelle.bornes = bornes;
        passerelle.active = true;
        passerelle.modeleParDefaut = MODELE_PAR_DEFAUT;
        passerelle.tailleMaxEntree = TAILLE_MAX_ENTREE;
        passerelle.metriques = new SimpleMeterRegistry();
    }

    static Config configuration(Map<String, String> proprietes) {
        return new SmallRyeConfigBuilder().withSources(new PropertiesConfigSource(proprietes, "essai", ORDINAL_SOURCE)).build();
    }

    /** Fournisseur de modèles simulé : requêtes reçues, sortie ou panne programmée. */
    static final class FournisseurProgramme implements FournisseurModele {

        final List<Requete> requetes = new ArrayList<>();
        String sortie;
        boolean coupeeALaBorne;
        IOException panne;

        @Override
        public String nom(String tache) {
            return "OLLAMA";
        }

        @Override
        public Reponse executer(Requete requete) throws IOException {
            requetes.add(requete);
            if (panne != null) {
                throw panne;
            }
            return new Reponse(sortie, requete.modele(), JETONS_ENTREE, JETONS_SORTIE, BigDecimal.ZERO, coupeeALaBorne);
        }
    }

    /**
     * Quotas simulés : compteurs illisibles, plafond de l'instance, espaces et comptes épuisés, réservations et
     * restitutions comptées.
     */
    static final class QuotasEnMemoire extends QuotasIa {

        final Set<UUID> espacesEpuises = new HashSet<>();
        final Set<UUID> comptesEpuises = new HashSet<>();
        boolean instanceEpuisee;
        boolean illisibles;
        int reservations;
        int restitutions;

        @Override
        public boolean disponible(UUID espaceId) {
            return !instanceEpuisee && (espaceId == null || !espacesEpuises.contains(espaceId));
        }

        @Override
        Reservation reserver(UUID espaceId, UUID compteId, DemandeIa.SousBudget sousBudget) {
            reservations++;
            if (illisibles) {
                throw new ErreurBase("réservation d'un appel IA impossible", new SQLException("base injoignable simulée"));
            }
            if (instanceEpuisee) {
                return Reservation.PLAFOND_INSTANCE;
            }
            if (espaceId != null && espacesEpuises.contains(espaceId)) {
                return Reservation.QUOTA_ESPACE;
            }
            if (compteId != null && comptesEpuises.contains(compteId)) {
                return Reservation.QUOTA_COMPTE;
            }
            return Reservation.ACCORDEE;
        }

        @Override
        void liberer(UUID espaceId, UUID compteId, DemandeIa.SousBudget sousBudget) {
            restitutions++;
        }
    }

    /** Journal des appels simulé : garde les entrées en mémoire. */
    static final class JournalEnMemoire extends JournalAppelsIa {

        final List<Entree> entrees = new ArrayList<>();

        @Override
        public void enregistrer(Entree entree) {
            entrees.add(entree);
        }

        long issues(String issue) {
            return entrees.stream().filter(entree -> entree.issue().equals(issue)).count();
        }
    }

    FournisseurModele.Requete derniereRequete() {
        assertFalse(fournisseur.requetes.isEmpty(), "une requête doit avoir été transmise au fournisseur");
        return fournisseur.requetes.get(fournisseur.requetes.size() - 1);
    }

    /** Sorties rejetées comptées sous cette tâche et ce motif. */
    double rejets(String tache, String motif) {
        Counter compteur = passerelle.metriques.find(COMPTEUR_REJETS).tags("tache", tache, "motif", motif).counter();
        return compteur == null ? 0 : compteur.count();
    }

    static DemandeIa resume(UUID espace, EntreeIa... entrees) {
        return new DemandeIa(RegistrePrompts.RESUME_ACTUALITE, espace, List.of(entrees), List.of("https://exemple.test/a"));
    }

    /** Résumé d'actualité demandé par un compte, imputé à son quota (IAG-18). */
    static DemandeIa resumePourLeCompte(UUID compte) {
        return new DemandeIa(RegistrePrompts.RESUME_ACTUALITE, null, List.of(EntreeIa.publique("titre", "Avis")), List.of(),
                compte);
    }

    static DemandeIa avis(String titre) {
        return new DemandeIa(RegistrePrompts.RESUME_AVIS, null, List.of(EntreeIa.publique("titre", titre)),
                List.of("https://osv.dev/"));
    }
}
