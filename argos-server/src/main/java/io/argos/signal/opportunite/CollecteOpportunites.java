package io.argos.signal.opportunite;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.catalog.profil.CatalogueProfils;
import io.argos.catalog.profil.ManifesteProfil;
import io.argos.commun.Conversions;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.ingestion.culture.LecteurDataCulture;
import io.argos.ingestion.web.LecteurFlux;
import io.argos.ingestion.web.LecteurPage;
import io.argos.ingestion.web.RecuperateurWeb;
import io.argos.ingestion.web.RecuperationRefusee;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.argos.signal.analyse.AnalysesOccupees;
import io.argos.signal.analyse.ContenusEnMemoire;
import io.argos.signal.analyse.PlacesAnalyse;
import io.quarkus.scheduler.Scheduled;

/**
 * Collecte des sources d'un profil de veille (ART-05, Q-1).
 *
 * <ul>
 *   <li>une source dont les conditions d'usage ne sont pas enregistrées n'est pas collectée : aucune
 *       requête n'est émise et son état reste {@code CONDITIONS_A_VERIFIER} (ART-05-S1) ;</li>
 *   <li>une source vérifiée est récupérée par le collecteur de la veille web ({@link RecuperateurWeb} :
 *       adresse publique, redirections vérifiées, durée et taille bornées) puis lue comme réponse de
 *       l'API data.culture.gouv.fr ({@link LecteurDataCulture}) ou comme flux RSS/Atom ({@link LecteurFlux}) ;</li>
 *   <li>les disciplines et territoires lus sont ramenés aux listes du profil ; à défaut, ceux déclarés
 *       pour la source s'appliquent ; un flux RSS ne porte pas de date limite structurée : ses éléments
 *       sont enregistrés « date à confirmer » ;</li>
 *   <li>une opportunité est dédupliquée par source et par empreinte de son identifiant : une seconde
 *       collecte met à jour l'existante.</li>
 * </ul>
 *
 * <p>Le contenu d'une source est récupéré hors de toute place d'analyse ; seule sa lecture occupe une place
 * ({@link PlacesAnalyse}, R-19). La récupération et la lecture tiennent un jeton de contenu commun à la veille web
 * ({@link ContenusEnMemoire}, WEB-12), pris sans attente avant la requête. Sans jeton libre, ou sans place après la
 * récupération, la source n'est pas collectée, son état reste inchangé et le rapport le dit.
 *
 * <p>Le motif enregistré pour un échec est le motif générique du refus ; le détail n'est écrit que dans
 * le journal applicatif.
 */
@ApplicationScoped
public class CollecteOpportunites {

    private static final Logger LOG = Logger.getLogger(CollecteOpportunites.class);

    private static final int ERREUR_MAX = 1000;

    /** Motif enregistré pour une collecte interrompue : aucun message interne n'est montré à l'utilisateur. */
    private static final String MOTIF_ERREUR_INTERNE = "ERREUR_INTERNE : la collecte a été interrompue.";

    /** Résultat de la collecte d'une source. */
    public record Rapport(UUID sourceId, String etat, int nouvelles, int misesAJour, String erreur) {
    }

    @Inject
    Clock horloge;

    @Inject
    Jdbc jdbc;

    @Inject
    SourcesProfil sources;

    @Inject
    CatalogueProfils catalogue;

    @Inject
    RecuperateurWeb recuperateur;

    @Inject
    LecteurFlux lecteurFlux;

    @Inject
    PlacesAnalyse places;

    @Inject
    ContenusEnMemoire contenus;

    @ConfigProperty(name = "argos.profil-artiste.elements-max", defaultValue = "500")
    int elementsMax;

    @ConfigProperty(name = "argos.profil-artiste.data-culture.champ.identifiant")
    String champIdentifiant;
    @ConfigProperty(name = "argos.profil-artiste.data-culture.champ.titre")
    String champTitre;
    @ConfigProperty(name = "argos.profil-artiste.data-culture.champ.organisme")
    String champOrganisme;
    @ConfigProperty(name = "argos.profil-artiste.data-culture.champ.criteres")
    String champCriteres;
    @ConfigProperty(name = "argos.profil-artiste.data-culture.champ.lien")
    String champLien;
    @ConfigProperty(name = "argos.profil-artiste.data-culture.champ.discipline")
    String champDiscipline;
    @ConfigProperty(name = "argos.profil-artiste.data-culture.champ.territoire")
    String champTerritoire;
    @ConfigProperty(name = "argos.profil-artiste.data-culture.champ.date-limite")
    String champDateLimite;

    @TacheObservee
    @Scheduled(identity = "collecte-profil-artiste", cron = "{argos.profil-artiste.collecte.cron}",
            timeZone = "{argos.alerting.fuseau}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void quotidien() {
        collecter("artiste", horloge.instant()).relancerErreurImprevue();
    }

    /**
     * Collecte chaque source du profil ; une source en échec n'interrompt pas les autres. Le bilan porte les erreurs
     * imprévues retenues.
     */
    public BilanPassage<Rapport> collecter(String profil, Instant maintenant) {
        List<Rapport> rapports = new ArrayList<>();
        ErreursImprevues imprevues = new ErreursImprevues();
        for (SourceProfil source : sources.lister(profil)) {
            rapports.add(collecterOuMarquer(source, maintenant, imprevues));
        }
        return new BilanPassage<>(rapports, imprevues.retenues());
    }

    /**
     * Frontière d'erreur d'une source (arc42 §8.5), hors transaction propre : la source n'ouvre ni ne valide elle-même
     * de transaction. Une panne d'accès aux données est journalisée avec sa cause, une erreur imprévue l'est aussi et
     * retenue ; dans les deux cas la source passe {@code EN_ERREUR} avec le motif générique.
     */
    private Rapport collecterOuMarquer(SourceProfil source, Instant maintenant, ErreursImprevues imprevues) {
        return imprevues.isolerHorsTransactionAvecRepli(LOG, "collecte de la source " + source.id(),
                () -> collecter(source, maintenant), erreur -> {
                    marquerInterrompue(source.id(), maintenant);
                    return new Rapport(source.id(), SourceProfil.EN_ERREUR, 0, 0, MOTIF_ERREUR_INTERNE);
                });
    }

    /** Passe la source {@code EN_ERREUR} ; une panne d'accès aux données de cette écriture est journalisée à son tour. */
    private void marquerInterrompue(UUID source, Instant maintenant) {
        try {
            etat(source, SourceProfil.EN_ERREUR, MOTIF_ERREUR_INTERNE, maintenant);
        } catch (ErreurBase panne) {
            LOG.errorf(panne, "état de la source %s non enregistré", source);
        }
    }

    /** Collecte une source ; une source non vérifiée n'est pas collectée (ART-05-S1). */
    public Rapport collecter(SourceProfil source, Instant maintenant) {
        if (!source.conditionsVerifiees()) {
            LOG.infof("source %s du profil %s non collectée : conditions d'usage à vérifier", source.id(), source.profil());
            return new Rapport(source.id(), SourceProfil.CONDITIONS_A_VERIFIER, 0, 0, null);
        }
        ManifesteProfil profil = catalogue.trouver(source.profil()).orElse(null);
        if (profil == null) {
            return new Rapport(source.id(), source.etat(), 0, 0, "Profil absent du catalogue : source non collectée.");
        }
        try {
            return recupererEtEnregistrer(source, profil, maintenant);
        } catch (AnalysesOccupees occupees) {
            LOG.warnf(occupees, "source %s non collectée : aucun contenu web ou aucune place d'analyse libre", source.id());
            return new Rapport(source.id(), source.etat(), 0, 0, occupees.motifPublic());
        } catch (RecuperationRefusee refus) {
            LOG.infof(refus, "collecte de la source %s en échec : %s (%s)", source.id(), refus.motif(), refus.getMessage());
            etat(source.id(), SourceProfil.EN_ERREUR, refus.motifPublic(), maintenant);
            return new Rapport(source.id(), SourceProfil.EN_ERREUR, 0, 0, refus.motifPublic());
        } catch (LecteurDataCulture.ReponseInvalide erreur) {
            String motif = "REPONSE_INVALIDE : la réponse n'est pas celle attendue de l'API data.culture.gouv.fr.";
            LOG.infof(erreur, "collecte de la source %s en échec : %s", source.id(), erreur.getMessage());
            etat(source.id(), SourceProfil.EN_ERREUR, motif, maintenant);
            return new Rapport(source.id(), SourceProfil.EN_ERREUR, 0, 0, motif);
        } catch (ErreurBase erreur) {
            LOG.errorf(erreur, "collecte de la source %s interrompue", source.id());
            etat(source.id(), SourceProfil.EN_ERREUR, MOTIF_ERREUR_INTERNE, maintenant);
            return new Rapport(source.id(), SourceProfil.EN_ERREUR, 0, 0, MOTIF_ERREUR_INTERNE);
        }
    }

    private Rapport recupererEtEnregistrer(SourceProfil source, ManifesteProfil profil, Instant maintenant) {
        if (SourceProfil.DATA_CULTURE.equals(source.type()) && !sources.hoteDataCulture(URI.create(source.adresse()))) {
            throw new RecuperationRefusee(RecuperationRefusee.Motif.ADRESSE_INTERDITE, "hôte non admis");
        }
        List<OpportuniteLue> lus = contenus.tenir("collecte de la source " + source.id() + " du profil " + source.profil(),
                () -> recupererEtLire(source, profil));
        int[] bilan = enregistrer(source, lus, maintenant);
        etat(source.id(), SourceProfil.ACTIVE, null, maintenant);
        return new Rapport(source.id(), SourceProfil.ACTIVE, bilan[0], bilan[1], null);
    }

    private List<OpportuniteLue> recupererEtLire(SourceProfil source, ManifesteProfil profil) {
        RecuperateurWeb.Contenu contenu = recuperateur.recuperer(URI.create(source.adresse()));
        return places.occuper(() -> lire(source, profil, contenu));
    }

    /** Élément lu et ramené aux listes du profil. */
    record OpportuniteLue(String identifiant, String titre, String organisme, String criteres, String lien,
            List<String> disciplines, List<String> territoires, LocalDate dateLimite) {
    }

    List<OpportuniteLue> lire(SourceProfil source, ManifesteProfil profil, RecuperateurWeb.Contenu contenu) {
        List<OpportuniteLue> lus = new ArrayList<>();
        if (SourceProfil.DATA_CULTURE.equals(source.type())) {
            LecteurDataCulture.Champs champs = new LecteurDataCulture.Champs(champIdentifiant, champTitre,
                    champOrganisme, champCriteres, champLien, champDiscipline, champTerritoire, champDateLimite);
            for (LecteurDataCulture.Enregistrement enregistrement : LecteurDataCulture.lire(contenu.octets(), champs, elementsMax)) {
                lus.add(new OpportuniteLue(enregistrement.identifiant(), enregistrement.titre(), enregistrement.organisme(),
                        enregistrement.criteres(), CorrespondanceListes.lienSur(enregistrement.lien()),
                        ouDeclarees(CorrespondanceListes.identifiants(enregistrement.disciplines(), profil.liste("discipline")),
                                source.disciplines()),
                        ouDeclarees(CorrespondanceListes.identifiants(enregistrement.territoires(), profil.liste("territoire")),
                                source.territoires()),
                        enregistrement.dateLimite()));
            }
            return lus;
        }
        List<LecteurFlux.ElementFlux> elements = lecteurFlux.lire(contenu.octets()).elements();
        for (LecteurFlux.ElementFlux element : elements.size() > elementsMax ? elements.subList(0, elementsMax) : elements) {
            String lien = CorrespondanceListes.lienSur(element.lien());
            String identifiant = lien != null ? lien : element.identifiant() != null ? element.identifiant() : element.titre();
            lus.add(new OpportuniteLue(identifiant, element.titre(), source.libelle(), element.texte() == null ? "" : element.texte(), lien,
                    source.disciplines(), source.territoires(), null));
        }
        return lus;
    }

    private static List<String> ouDeclarees(List<String> lues, List<String> declarees) {
        return lues.isEmpty() ? declarees : lues;
    }

    /** Insère ou met à jour les opportunités ; renvoie {nouvelles, mises à jour}. */
    private int[] enregistrer(SourceProfil source, List<OpportuniteLue> lus, Instant maintenant) {
        int nouvelles = 0;
        int misesAJour = 0;
        String sql = """
                INSERT INTO opportunite (id, source_id, empreinte, rubrique, titre, organisme, criteres, lien,
                    disciplines, territoires, date_limite, recu_le, modifie_le)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (source_id, empreinte) DO UPDATE SET rubrique = excluded.rubrique, titre = excluded.titre,
                    organisme = excluded.organisme, criteres = excluded.criteres, lien = excluded.lien,
                    disciplines = excluded.disciplines, territoires = excluded.territoires,
                    date_limite = excluded.date_limite, modifie_le = excluded.modifie_le
                RETURNING (xmax = 0)
                """;
        for (OpportuniteLue element : lus) {
            boolean insertion = jdbc.unique(sql, Jdbc.parametres(UUID.randomUUID(), source.id(),
                    LecteurPage.empreinte("opportunite:" + element.identifiant()), source.rubrique(), element.titre(),
                    element.organisme(), element.criteres(), element.lien(),
                    new Jdbc.Tableau("varchar", element.disciplines()), new Jdbc.Tableau("varchar", element.territoires()),
                    element.dateLimite(), Conversions.utc(maintenant), Conversions.utc(maintenant)),
                    resultat -> resultat.getBoolean(1)).orElse(false);
            if (insertion) {
                nouvelles++;
            } else {
                misesAJour++;
            }
        }
        return new int[] {nouvelles, misesAJour};
    }

    private void etat(UUID source, String etat, String erreur, Instant maintenant) {
        jdbc.modifier("""
                UPDATE source_profil SET etat = ?, derniere_erreur = ?, derniere_collecte_le = ?
                WHERE id = ? AND conditions_verifiees_le IS NOT NULL
                """, Jdbc.parametres(etat, Conversions.couper(erreur, ERREUR_MAX), Conversions.utc(maintenant), source));
    }
}
