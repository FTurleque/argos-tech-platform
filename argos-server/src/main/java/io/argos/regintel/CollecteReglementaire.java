package io.argos.regintel;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.commun.Conversions;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.horloge.LectureHeure;
import io.argos.ingestion.SourceException;
import io.argos.ingestion.legi.ArchivesJorf;
import io.argos.ingestion.legi.TexteJorf;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.quarkus.scheduler.Scheduled;

/**
 * Collecte quotidienne des textes du Journal officiel (REG-01, DC-1) depuis les jeux de données JORF de
 * la DILA ({@link ArchivesJorf}), puis préparation des fiches des nouveaux textes
 * ({@link PreparationFiches}).
 *
 * <p>Chaque exécution lit l'index des archives une fois, puis parcourt les jours dans l'ordre : les
 * {@code argos.reglementaire.relecture-jours} derniers jours, jour courant compris, précédés des jours
 * manqués (premier jour en échec, ou lendemain du dernier jour collecté), dans la limite de
 * {@code argos.reglementaire.reprise-jours-max} jours. Seules les archives encore non lues sont
 * téléchargées ({@code reg_collecte_jour.archives_lues}) : une archive publiée après le passage de la
 * collecte de son jour est lue à l'exécution suivante, tant que ce jour reste dans la fenêtre de relecture.
 * Un texte déjà enregistré ne l'est pas une seconde fois (REG-01-S1).
 *
 * <p>Une source injoignable marque la source {@code DEGRADE} et le jour en échec ; les jours suivants ne
 * sont pas collectés avant le jour manqué, repris au retour de la source (REG-01-S2). Une archive en
 * erreur permanente (absente, trop volumineuse) est écartée sans bloquer son jour. Un jour dont les
 * archives échouent {@code argos.reglementaire.tentatives-max} fois de suite, ou resté en échec au-delà de
 * la fenêtre de reprise, est abandonné ({@code ABANDONNE}) : la collecte passe aux jours suivants, et
 * l'administrateur plateforme peut le rejouer ({@link #rejouer}).
 *
 * <p>Frontière d'erreur (arc42 §8.5) : une erreur imprévue sur un jour ou dans la préparation des fiches est journalisée
 * avec sa cause, retenue puis relancée en fin d'exécution ; le jour fautif suit la règle de reprise d'un jour en échec.
 */
@ApplicationScoped
public class CollecteReglementaire {

    private static final Logger LOG = Logger.getLogger(CollecteReglementaire.class);

    /** Bilan d'une collecte. */
    public record Rapport(List<LocalDate> joursCollectes, LocalDate jourEnEchec, String erreur, int textesNouveaux,
            int textesDejaConnus, int fichiersRefuses, int fichesPreparees, String etatSource,
            List<LocalDate> joursAbandonnes, List<String> archivesEcartees) {
        public Rapport {
            joursCollectes = List.copyOf(joursCollectes);
            joursAbandonnes = List.copyOf(joursAbandonnes);
            archivesEcartees = List.copyOf(archivesEcartees);
        }
    }

    /** État de la source et des jours collectés (observabilité, administrateur plateforme). */
    public record EtatSource(String source, String libelle, String etat, int echecsConsecutifs, Instant dernierSucces,
            Instant dernierEchec, String derniereErreur, LocalDate dernierJourCollecte, List<LocalDate> joursEnEchec,
            List<LocalDate> joursAbandonnes, String mentionSource) {
        public EtatSource {
            joursEnEchec = List.copyOf(joursEnEchec);
            joursAbandonnes = List.copyOf(joursAbandonnes);
        }
    }

    static final String SOURCE = "JORF";

    /** Motif enregistré pour un jour interrompu par une erreur imprévue : aucun message interne n'est montré. */
    private static final String MOTIF_ERREUR_INTERNE = "ERREUR_INTERNE : la collecte a été interrompue.";

    /** Longueur maximale d'une erreur ou d'une remarque enregistrée. */
    private static final int ERREUR_MAX = 1000;

    /** Suivi d'un jour : état, échecs consécutifs de ses archives et archives déjà lues. */
    record Jour(String etat, int echecs, Set<String> archivesLues) {
    }

    private static final Jour INCONNU = new Jour(null, 0, Set.of());

    @Inject
    Clock horloge;

    @Inject
    ArchivesJorf archives;

    @Inject
    TextesOfficiels textes;

    @Inject
    PreparationFiches preparation;

    @Inject
    Jdbc jdbc;

    @ConfigProperty(name = "argos.reglementaire.reprise-jours-max")
    int repriseJoursMax;

    @ConfigProperty(name = "argos.reglementaire.relecture-jours")
    int relectureJours;

    @ConfigProperty(name = "argos.reglementaire.tentatives-max")
    int tentativesMax;

    @ConfigProperty(name = "argos.alerting.fuseau")
    String fuseau;

    @TacheObservee
    @Scheduled(identity = "collecte-reglementaire", cron = "{argos.reglementaire.collecte.cron}",
            timeZone = "{argos.alerting.fuseau}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void quotidien() {
        collecter(LectureHeure.jour(horloge), horloge.instant());
    }

    /** Collecte la fenêtre de relecture et les jours manqués qui la précèdent. */
    public synchronized Rapport collecter(LocalDate aujourdhui, Instant maintenant) {
        abandonnerHorsFenetre(aujourdhui, maintenant);
        return executer(joursACollecter(aujourdhui), false, maintenant);
    }

    /**
     * Rejoue la collecte d'un seul jour, même abandonné (administrateur plateforme) : toutes ses archives
     * sont relues, les textes connus ignorés, et les fiches de ses textes préparées là où elles manquent
     * (préparation en échec, dictionnaire créé après la collecte).
     */
    public synchronized Rapport rejouer(LocalDate jour, Instant maintenant) {
        return executer(List.of(jour), true, maintenant);
    }

    private Rapport executer(List<LocalDate> jours, boolean rejeu, Instant maintenant) {
        if (jours.isEmpty()) {
            return new Rapport(List.of(), null, null, 0, 0, 0, 0, etat().etat(), List.of(), List.of());
        }
        Map<LocalDate, Jour> suivis = suivis(jours.get(0), jours.get(jours.size() - 1));
        List<String> index;
        try {
            index = archives.index();
        } catch (SourceException injoignable) {
            LOG.warnf(injoignable, "collecte réglementaire en échec, index injoignable : %s", injoignable.getMessage());
            return indexInjoignable(jours, suivis, injoignable, maintenant);
        }
        Execution execution = new Execution(index, rejeu, maintenant);
        Passage passage = new Passage();
        for (LocalDate jour : jours) {
            Jour suivi = suivis.getOrDefault(jour, INCONNU);
            if (!rejeu && "ABANDONNE".equals(suivi.etat())) {
                continue;
            }
            if (!collecterJourIsole(jour, suivi, execution, passage)) {
                break;
            }
        }
        if (passage.enEchec == null && passage.abandonnes.isEmpty() && !passage.collectes.isEmpty()) {
            marquerSucces(maintenant);
        }
        int fiches = preparerFiches(passage.aPreparer, maintenant, passage.imprevues);
        Rapport rapport = new Rapport(passage.collectes, passage.enEchec, passage.erreur, passage.nouveaux, passage.connus,
                passage.refuses, fiches, etat().etat(), passage.abandonnes, passage.ecartees);
        passage.imprevues.relancer();
        return rapport;
    }

    /** Paramètres communs aux jours d'une exécution : index des archives, rejeu et instant de l'exécution. */
    private record Execution(List<String> index, boolean rejeu, Instant maintenant) {
    }

    /** Bilan en cours d'une exécution. */
    private static final class Passage {
        private final List<LocalDate> collectes = new ArrayList<>();
        private final List<LocalDate> abandonnes = new ArrayList<>();
        private final List<String> ecartees = new ArrayList<>();
        private final Set<UUID> aPreparer = new LinkedHashSet<>();
        private final ErreursImprevues imprevues = new ErreursImprevues();
        private int nouveaux;
        private int connus;
        private int refuses;
        private LocalDate enEchec;
        private String erreur;
    }

    /** Source injoignable, déjà journalisée : le premier jour non encore collecté reste à collecter ; aucun échec propre au jour. */
    private Rapport indexInjoignable(List<LocalDate> jours, Map<LocalDate, Jour> suivis, SourceException injoignable,
            Instant maintenant) {
        LocalDate jour = jours.stream().filter(candidat -> !"COLLECTE".equals(suivis.getOrDefault(candidat, INCONNU).etat()))
                .findFirst().orElse(null);
        marquerEchec(jour, injoignable.getMessage(), false, maintenant);
        return new Rapport(List.of(), jour, injoignable.getMessage(), 0, 0, 0, 0, etat().etat(), List.of(), List.of());
    }

    /**
     * Frontière d'erreur d'un jour (arc42 §8.5), hors transaction propre : le jour n'ouvre ni ne valide lui-même de
     * transaction. Une panne d'accès aux données est journalisée avec sa cause, une erreur imprévue l'est aussi et
     * retenue ; dans les deux cas le jour est consigné comme un échec de ses archives. Faux si cet échec arrête
     * l'exécution.
     */
    private boolean collecterJourIsole(LocalDate jour, Jour suivi, Execution execution, Passage passage) {
        return passage.imprevues.isolerHorsTransactionAvecRepli(LOG, "collecte réglementaire du " + jour,
                () -> collecterJour(jour, suivi, execution, passage),
                erreur -> consignerJourInterrompu(jour, suivi, execution, passage));
    }

    /** Consigne le jour interrompu ; si cette écriture échoue sur une panne, l'exécution s'arrête à ce jour. */
    private boolean consignerJourInterrompu(LocalDate jour, Jour suivi, Execution execution, Passage passage) {
        try {
            return echecDuJour(jour, aAbandonner(suivi, execution), MOTIF_ERREUR_INTERNE, execution, passage);
        } catch (ErreurBase panne) {
            LOG.errorf(panne, "échec du jour %s non enregistré", jour);
            passage.enEchec = jour;
            passage.erreur = MOTIF_ERREUR_INTERNE;
            return false;
        }
    }

    /** Vrai si cet échec est le dernier admis pour le jour, qui n'est pas déjà collecté ni rejoué. */
    private boolean aAbandonner(Jour suivi, Execution execution) {
        return !execution.rejeu() && !"COLLECTE".equals(suivi.etat()) && suivi.echecs() + 1 >= tentativesMax;
    }

    /** Collecte un jour ; faux si son échec arrête l'exécution (jour manqué, repris à l'exécution suivante). */
    private boolean collecterJour(LocalDate jour, Jour suivi, Execution execution, Passage passage) {
        ArchivesJorf.Lecture lecture;
        try {
            lecture = archives.lire(jour, execution.index(), execution.rejeu() ? Set.of() : suivi.archivesLues());
        } catch (SourceException echec) {
            boolean abandon = aAbandonner(suivi, execution);
            LOG.warnf(echec, "collecte réglementaire du %s en échec%s", jour, abandon ? ", jour abandonné" : "");
            return echecDuJour(jour, abandon, echec.getMessage(), execution, passage);
        }
        integrerLecture(jour, lecture, execution, passage);
        return true;
    }

    /**
     * Échec du jour, déjà journalisé : le jour est abandonné après {@code tentativesMax} échecs consécutifs
     * ({@code abandon}) et la collecte continue ; sinon il reste en échec et la collecte s'arrête (faux).
     */
    private boolean echecDuJour(LocalDate jour, boolean abandon, String motif, Execution execution, Passage passage) {
        marquerEchec(jour, motif, true, execution.maintenant());
        if (abandon) {
            abandonner(jour, "abandonné après " + tentativesMax + " échecs consécutifs : " + motif, execution.maintenant());
            passage.abandonnes.add(jour);
            return true;
        }
        passage.enEchec = jour;
        passage.erreur = motif;
        return false;
    }

    /** Enregistre les textes lus pour le jour et marque le jour collecté. */
    private void integrerLecture(LocalDate jour, ArchivesJorf.Lecture lecture, Execution execution, Passage passage) {
        int nouveauxDuJour = enregistrerTextes(lecture, execution.maintenant(), passage);
        passage.nouveaux += nouveauxDuJour;
        passage.refuses += lecture.fichiersRefuses();
        passage.ecartees.addAll(lecture.archivesEcartees());
        String remarque = lecture.archivesEcartees().isEmpty() ? null
                : "archives écartées : " + String.join(" ; ", lecture.archivesEcartees());
        marquerCollecte(jour, lecture.archives(), nouveauxDuJour, remarque, execution.maintenant());
        if (execution.rejeu()) {
            passage.aPreparer.addAll(textes.idsDesArchives(ArchivesJorf.archivesDu(execution.index(), jour)));
        }
        passage.collectes.add(jour);
    }

    /** Enregistre les textes lus ; renvoie le nombre de textes nouveaux, à préparer. */
    private int enregistrerTextes(ArchivesJorf.Lecture lecture, Instant maintenant, Passage passage) {
        int nouveauxDuJour = 0;
        for (TexteJorf texteJorf : lecture.textes()) {
            var id = textes.enregistrer(texteJorf, maintenant);
            if (id.isPresent()) {
                passage.aPreparer.add(id.get());
                nouveauxDuJour++;
            } else {
                passage.connus++;
            }
        }
        return nouveauxDuJour;
    }

    /**
     * Frontière d'erreur de la préparation des fiches des textes nouveaux : une panne d'accès aux données ou une erreur
     * imprévue est journalisée et ne compte aucune fiche ; l'erreur imprévue est retenue.
     */
    private int preparerFiches(Set<UUID> aPreparer, Instant maintenant, ErreursImprevues imprevues) {
        try {
            return preparation.preparer(aPreparer, maintenant);
        } catch (ErreurBase echecPreparation) {
            LOG.errorf(echecPreparation, "préparation des fiches réglementaires en échec");
            return 0;
        } catch (RuntimeException imprevue) {
            ErreursImprevues.journaliser(LOG, imprevue, "préparation des fiches réglementaires interrompue par une erreur imprévue");
            imprevues.retenir(imprevue);
            return 0;
        }
    }

    /** Premier jour resté en échec et dernier jour collecté, absents tant qu'aucun jour n'est dans l'état. */
    private record Bornes(LocalDate premierEchec, LocalDate dernierCollecte) {
    }

    /**
     * Jours à collecter, dans l'ordre : la fenêtre de relecture, précédée des jours manqués depuis le premier
     * jour en échec ou le lendemain du dernier jour collecté, au plus {@code repriseJoursMax} jours.
     */
    List<LocalDate> joursACollecter(LocalDate aujourdhui) {
        LocalDate debut = aujourdhui.minusDays(Math.max(0, relectureJours - 1L));
        Bornes bornes = jdbc.unique("""
                SELECT (SELECT min(jour) FROM reg_collecte_jour WHERE etat = 'EN_ECHEC'),
                       (SELECT max(jour) FROM reg_collecte_jour WHERE etat = 'COLLECTE')
                """, Jdbc.sansParametre(), resultat -> new Bornes(resultat.getObject(1, LocalDate.class),
                        resultat.getObject(2, LocalDate.class))).orElseThrow();
        if (bornes.dernierCollecte() != null && bornes.dernierCollecte().plusDays(1).isBefore(debut)) {
            debut = bornes.dernierCollecte().plusDays(1);
        }
        if (bornes.premierEchec() != null && bornes.premierEchec().isBefore(debut)) {
            debut = bornes.premierEchec();
        }
        LocalDate borne = borneReprise(aujourdhui);
        if (debut.isBefore(borne)) {
            debut = borne;
        }
        List<LocalDate> jours = new ArrayList<>();
        for (LocalDate jour = debut; !jour.isAfter(aujourdhui); jour = jour.plusDays(1)) {
            jours.add(jour);
        }
        return jours;
    }

    private LocalDate borneReprise(LocalDate aujourdhui) {
        return aujourdhui.minusDays(Math.max(0, repriseJoursMax - 1L));
    }

    /** Abandonne les jours en échec sortis de la fenêtre de reprise : ils ne sont plus repris automatiquement. */
    private void abandonnerHorsFenetre(LocalDate aujourdhui, Instant maintenant) {
        jdbc.modifier("""
                UPDATE reg_collecte_jour SET etat = 'ABANDONNE', modifie_le = ?,
                    derniere_erreur = left('hors de la fenêtre de reprise : ' || coalesce(derniere_erreur, ''), 1000)
                WHERE etat = 'EN_ECHEC' AND jour < ?
                """, Jdbc.parametres(Conversions.utc(maintenant), borneReprise(aujourdhui)));
    }

    private Map<LocalDate, Jour> suivis(LocalDate depuis, LocalDate jusqua) {
        Map<LocalDate, Jour> suivis = new HashMap<>();
        jdbc.lister("SELECT jour, etat, echecs, archives_lues FROM reg_collecte_jour WHERE jour BETWEEN ? AND ?",
                Jdbc.parametres(depuis, jusqua), resultat -> Map.entry(resultat.getObject(1, LocalDate.class),
                        new Jour(resultat.getString(2), resultat.getInt(3),
                                Set.copyOf(TextesOfficiels.tableau(resultat.getArray(4))))))
                .forEach(suivi -> suivis.put(suivi.getKey(), suivi.getValue()));
        return suivis;
    }

    /** État de la source (administrateur plateforme). */
    public EtatSource etat() {
        List<LocalDate> echecs = new ArrayList<>();
        List<LocalDate> abandonnes = new ArrayList<>();
        jdbc.lister("SELECT jour, etat FROM reg_collecte_jour WHERE etat IN ('EN_ECHEC', 'ABANDONNE') ORDER BY jour",
                Jdbc.sansParametre(), resultat -> Map.entry(resultat.getObject(1, LocalDate.class), resultat.getString(2)))
                .forEach(jour -> ("EN_ECHEC".equals(jour.getValue()) ? echecs : abandonnes).add(jour.getKey()));
        LocalDate dernier = jdbc.unique("SELECT max(jour) FROM reg_collecte_jour WHERE etat = 'COLLECTE'", Jdbc.sansParametre(),
                resultat -> resultat.getObject(1, LocalDate.class)).orElse(null);
        return jdbc.unique("""
                SELECT libelle, etat, echecs_consecutifs, dernier_succes_le, dernier_echec_le, derniere_erreur
                FROM reg_source WHERE id = ?
                """, Jdbc.parametres(SOURCE), resultat -> etatSource(resultat, dernier, echecs, abandonnes))
                .orElseThrow(() -> new IllegalStateException("source " + SOURCE + " absente"));
    }

    private static EtatSource etatSource(ResultSet resultat, LocalDate dernier, List<LocalDate> echecs,
            List<LocalDate> abandonnes) throws SQLException {
        return new EtatSource(SOURCE, resultat.getString(1), resultat.getString(2), resultat.getInt(3),
                Conversions.instant(resultat, 4), Conversions.instant(resultat, 5), resultat.getString(6), dernier, echecs,
                abandonnes, FicheAnalyse.SOURCE);
    }

    private void marquerCollecte(LocalDate jour, List<String> lues, int nbTextes, String remarque, Instant maintenant) {
        jdbc.modifier("""
                INSERT INTO reg_collecte_jour (jour, etat, tentatives, echecs, archives_lues, textes, derniere_erreur, modifie_le)
                VALUES (?, 'COLLECTE', 1, 0, ?, ?, ?, ?)
                ON CONFLICT (jour) DO UPDATE SET etat = 'COLLECTE', tentatives = reg_collecte_jour.tentatives + 1, echecs = 0,
                    archives_lues = ARRAY(SELECT DISTINCT a FROM unnest(reg_collecte_jour.archives_lues || excluded.archives_lues) a
                                          ORDER BY a),
                    textes = reg_collecte_jour.textes + excluded.textes,
                    derniere_erreur = excluded.derniere_erreur, modifie_le = excluded.modifie_le
                """, Jdbc.parametres(jour, new Jdbc.Tableau("varchar", lues), nbTextes, Conversions.couper(remarque, ERREUR_MAX),
                Conversions.utc(maintenant)));
    }

    /**
     * Enregistre un échec : la source passe {@code DEGRADE} ; le jour, s'il est connu, reste {@code COLLECTE}
     * s'il l'était déjà (relecture), passe {@code EN_ECHEC} sinon. Un échec propre aux archives du jour
     * ({@code compter}) incrémente ses échecs consécutifs ; une source injoignable ne les incrémente pas.
     */
    private void marquerEchec(LocalDate jour, String erreur, boolean compter, Instant maintenant) {
        String erreurBornee = Conversions.couper(erreur, ERREUR_MAX);
        if (jour != null) {
            jdbc.modifier("""
                    INSERT INTO reg_collecte_jour (jour, etat, tentatives, echecs, derniere_erreur, modifie_le)
                    VALUES (?, 'EN_ECHEC', 1, ?, ?, ?)
                    ON CONFLICT (jour) DO UPDATE SET
                        etat = CASE WHEN reg_collecte_jour.etat = 'COLLECTE' THEN 'COLLECTE' ELSE 'EN_ECHEC' END,
                        tentatives = reg_collecte_jour.tentatives + 1, echecs = reg_collecte_jour.echecs + excluded.echecs,
                        derniere_erreur = excluded.derniere_erreur, modifie_le = excluded.modifie_le
                    """, Jdbc.parametres(jour, compter ? 1 : 0, erreurBornee, Conversions.utc(maintenant)));
        }
        jdbc.modifier("""
                UPDATE reg_source SET etat = 'DEGRADE', echecs_consecutifs = echecs_consecutifs + 1,
                    dernier_echec_le = ?, derniere_erreur = ? WHERE id = ?
                """, Jdbc.parametres(Conversions.utc(maintenant), erreurBornee, SOURCE));
    }

    private void abandonner(LocalDate jour, String motif, Instant maintenant) {
        jdbc.modifier("UPDATE reg_collecte_jour SET etat = 'ABANDONNE', derniere_erreur = ?, modifie_le = ? WHERE jour = ?",
                Jdbc.parametres(Conversions.couper(motif, ERREUR_MAX), Conversions.utc(maintenant), jour));
    }

    private void marquerSucces(Instant maintenant) {
        jdbc.modifier("""
                UPDATE reg_source SET etat = 'NOMINAL', echecs_consecutifs = 0, dernier_succes_le = ?, derniere_erreur = NULL
                WHERE id = ?
                """, Jdbc.parametres(Conversions.utc(maintenant), SOURCE));
    }
}
