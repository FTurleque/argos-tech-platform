package io.argos.alerting;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.impact.RadarProjets;
import io.argos.impact.RapprochementOpportunites;
import io.argos.impact.SuggestionsRadar;
import io.argos.observabilite.BilanPassage;
import io.argos.regintel.EcheancesReglementaires;
import io.argos.testsupport.Pannes;
import io.argos.workspace.suivi.SuivisProfil;

/**
 * Frontières d'erreur des rappels réglementaires, des rappels du profil artiste et de l'actualisation quotidienne du
 * radar (EXP-24-S2, EXP-24-S4) : une unité en erreur imprévue ou en panne n'empêche pas les suivantes ; l'erreur
 * imprévue est retenue puis relancée. Les collaborateurs sont des doubles : aucun conteneur ni aucune base.
 */
class RappelsEnErreurTest {

    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T07:00:00Z");
    private static final int JOURS_RESTANTS = 7;

    /** Double des messages : un message créé par destinataire atteint, retenu dans {@code atteints}. */
    private static RappelsRadar messages(List<UUID> atteints) {
        // Classe anonyme : une sous-classe nommée hériterait la portée CDI et deviendrait un second bean.
        return new RappelsRadar() {
            @Override
            Optional<UUID> creer(Message message, UUID compte, String canal, Instant maintenant) {
                atteints.add(compte);
                return Optional.of(UUID.randomUUID());
            }
        };
    }

    private static EnvoiAlertes envoiMuet() {
        return new EnvoiAlertes() {
            @Override
            public Map<UUID, Issue> envoyer(Collection<UUID> ids, Instant maintenant) {
                return Map.of();
            }
        };
    }

    // ------------------------------------------------------------------ rappels réglementaires

    @Test
    void exp24S2EcheanceEnErreurImprevueNEmpechePasLaSuivante() {
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");
        List<UUID> atteints = new ArrayList<>();
        UUID expertSuivant = UUID.randomUUID();

        BilanPassage<UUID> bilan = reglementaires(messages(atteints), imprevue, expertSuivant).executer(JOUR, MAINTENANT);

        assertEquals(List.of(expertSuivant), atteints, "rappel de la seconde échéance créé");
        assertEquals(1, bilan.resultats().size());
        assertSame(imprevue, assertThrows(IllegalArgumentException.class, bilan::relancerErreurImprevue));
    }

    @Test
    void exp24S4EcheanceEnPanneCompteeSansRelance() {
        List<UUID> atteints = new ArrayList<>();
        UUID expertSuivant = UUID.randomUUID();

        BilanPassage<UUID> bilan = reglementaires(messages(atteints), Pannes.baseInjoignable(), expertSuivant).executer(JOUR, MAINTENANT);

        assertEquals(List.of(expertSuivant), atteints);
        assertDoesNotThrow(bilan::relancerErreurImprevue);
    }

    @Test
    void lectureDesEcheancesEnErreurImprevueRetenueEtRelancee() {
        IllegalArgumentException imprevue = new IllegalArgumentException("lecture impossible simulée");
        RappelsReglementaires rappels = new RappelsReglementaires();
        rappels.envoi = envoiMuet();
        rappels.echeances = new EcheancesReglementaires() {
            @Override
            public List<Echeance> echeancesDuJour(LocalDate aujourdhui) {
                throw imprevue;
            }
        };

        BilanPassage<UUID> bilan = rappels.executer(JOUR, MAINTENANT);

        assertEquals(List.of(), bilan.resultats());
        assertSame(imprevue, assertThrows(IllegalArgumentException.class, bilan::relancerErreurImprevue));
    }

    @Test
    void lectureDesEcheancesEnPanneSansRappelNiRelance() {
        RappelsReglementaires rappels = new RappelsReglementaires();
        rappels.envoi = envoiMuet();
        rappels.echeances = new EcheancesReglementaires() {
            @Override
            public List<Echeance> echeancesDuJour(LocalDate aujourdhui) {
                throw Pannes.baseInjoignable();
            }
        };

        BilanPassage<UUID> bilan = rappels.executer(JOUR, MAINTENANT);

        assertEquals(List.of(), bilan.resultats());
        assertDoesNotThrow(bilan::relancerErreurImprevue);
    }

    /** Deux échéances : la lecture des destinataires de la première lève {@code erreur}. */
    private static RappelsReglementaires reglementaires(RappelsRadar doubleMessages, RuntimeException erreur, UUID expertSuivant) {
        UUID espaceFautif = UUID.randomUUID();
        List<EcheancesReglementaires.Echeance> echeances = List.of(echeance(espaceFautif, UUID.randomUUID()),
                echeance(UUID.randomUUID(), expertSuivant));
        RappelsReglementaires rappels = new RappelsReglementaires();
        rappels.messages = doubleMessages;
        rappels.lienBase = "http://localhost";
        rappels.envoi = envoiMuet();
        rappels.echeances = new EcheancesReglementaires() {
            @Override
            public List<Echeance> echeancesDuJour(LocalDate aujourdhui) {
                return echeances;
            }
        };
        rappels.destinataires = new Destinataires() {
            @Override
            public List<Destinataire> membresAvecProfil(UUID espace, String profil) {
                if (espace.equals(espaceFautif)) {
                    throw erreur;
                }
                return List.of();
            }
        };
        return rappels;
    }

    private static EcheancesReglementaires.Echeance echeance(UUID espace, UUID expert) {
        return new EcheancesReglementaires.Echeance(UUID.randomUUID(), espace, List.of("paie"), "JORFTEXT1", "Décret",
                JOUR.plusDays(JOURS_RESTANTS), JOURS_RESTANTS, JOURS_RESTANTS, "https://exemple.test/jorf",
                List.of(new EcheancesReglementaires.Expert(expert, "expert@exemple.test")));
    }

    // ------------------------------------------------------------------ tâche quotidienne du radar

    @Test
    void actualisationDuRadarEnErreurImprevueRetenueSansEmpecherLaSuite() {
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");
        List<LocalDate> suggestionsProduites = new ArrayList<>();
        RappelsRadar rappels = new RappelsRadar();
        rappels.envoi = envoiMuet();
        rappels.radar = new RadarProjets() {
            @Override
            public Bilan actualiser(LocalDate aujourdhui, Instant maintenant) {
                throw imprevue;
            }

            @Override
            public List<UUID> espacesSuivis() {
                return List.of();
            }
        };
        rappels.suggestions = new SuggestionsRadar() {
            @Override
            public Bilan produire(LocalDate aujourdhui) {
                suggestionsProduites.add(aujourdhui);
                return new Bilan(0, List.of());
            }
        };

        RappelsRadar.Bilan bilan = rappels.executer(JOUR, MAINTENANT);

        assertEquals(List.of(JOUR), suggestionsProduites, "les étapes suivantes sont menées");
        assertEquals(new RadarProjets.Bilan(Map.of(), 0), bilan.radar());
        assertSame(imprevue, assertThrows(IllegalArgumentException.class, bilan::relancerErreurImprevue));
    }

    // ------------------------------------------------------------------ rappels du profil artiste

    @Test
    void exp24S2SuiveurEnErreurImprevueNEmpechePasLeSuivant() {
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");
        List<UUID> atteints = new ArrayList<>();
        UUID suivant = UUID.randomUUID();

        BilanPassage<UUID> bilan = opportunites(messages(atteints), imprevue, suivant).executer(JOUR, MAINTENANT);

        assertEquals(List.of(suivant), atteints, "rappel du second compte créé");
        assertSame(imprevue, assertThrows(IllegalArgumentException.class, bilan::relancerErreurImprevue));
    }

    @Test
    void exp24S4SuiveurEnPanneCompteSansRelance() {
        List<UUID> atteints = new ArrayList<>();
        UUID suivant = UUID.randomUUID();

        BilanPassage<UUID> bilan = opportunites(messages(atteints), Pannes.baseInjoignable(), suivant).executer(JOUR, MAINTENANT);

        assertEquals(List.of(suivant), atteints);
        assertDoesNotThrow(bilan::relancerErreurImprevue);
    }

    @Test
    void lectureDesSuiveursEnErreurImprevueRetenueEtRelancee() {
        IllegalArgumentException imprevue = new IllegalArgumentException("lecture impossible simulée");
        RappelsOpportunites rappels = opportunites(messages(new ArrayList<>()), imprevue, UUID.randomUUID());
        rappels.suivis = new SuivisProfil() {
            @Override
            public List<Suiveur> suiveurs(String profil) {
                throw imprevue;
            }
        };

        BilanPassage<UUID> bilan = rappels.executer(JOUR, MAINTENANT);

        assertSame(imprevue, assertThrows(IllegalArgumentException.class, bilan::relancerErreurImprevue));
    }

    /** Deux suiveurs d'une même opportunité : la restitution du premier lève {@code erreur}. */
    private static RappelsOpportunites opportunites(RappelsRadar doubleMessages, RuntimeException erreur, UUID suivant) {
        List<SuivisProfil.Suiveur> suiveurs = List.of(suiveur(UUID.randomUUID(), "theatre"), suiveur(suivant, "arts-visuels"));
        RappelsOpportunites rappels = new RappelsOpportunites();
        rappels.messages = doubleMessages;
        rappels.envoi = envoiMuet();
        rappels.rappelsParDefaut = List.of(JOURS_RESTANTS);
        rappels.lienBase = "http://localhost";
        rappels.suivis = new SuivisProfil() {
            @Override
            public List<Suiveur> suiveurs(String profil) {
                return suiveurs;
            }
        };
        rappels.rapprochement = new RapprochementOpportunites() {
            @Override
            public boolean actif() {
                return true;
            }

            @Override
            public List<Restitution> restituer(Set<String> disciplines, Set<String> territoires, LocalDate aujourdhui) {
                if (disciplines.contains("theatre")) {
                    throw erreur;
                }
                return List.of(new Restitution(UUID.randomUUID(), "appels", "Résidence", "Région", "data.culture",
                        "https://exemple.test/appel", List.of(), List.of(), JOUR.plusDays(JOURS_RESTANTS), null, null));
            }
        };
        return rappels;
    }

    private static SuivisProfil.Suiveur suiveur(UUID compte, String discipline) {
        return new SuivisProfil.Suiveur(compte, "compte@exemple.test",
                new SuivisProfil.Suivis(Map.of("discipline", List.of(discipline)), Optional.empty()));
    }
}
