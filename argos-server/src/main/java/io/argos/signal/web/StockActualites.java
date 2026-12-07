package io.argos.signal.web;

import java.sql.Connection;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.transaction.Transactional.TxType;

import org.jboss.logging.Logger;

import io.argos.commun.Conversions;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.ingestion.web.LecteurFlux.ElementFlux;
import io.argos.ingestion.web.LecteurPage;
import io.argos.ingestion.web.LecteurPage.Instantane;

/**
 * Écritures techniques de la collecte web, sous l'utilisateur de connexion comme les autres
 * collectes (protocole de la migration V2) : actualités dédupliquées par empreinte (WEB-05),
 * citations par source, instantané des pages surveillées (WEB-02) et état des sources (WEB-03-S2).
 *
 * <p>Une actualité appartient au périmètre de la source qui la reçoit : l'espace d'une source
 * d'espace, le propriétaire d'une source personnelle. La déduplication se fait dans ce périmètre
 * seulement : une source ne fixe jamais le titre, le texte ni le lien vus dans un autre périmètre,
 * et l'insertion d'une actualité ne révèle rien de ceux-ci. L'insertion conditionnelle sur
 * (périmètre, empreinte) laisse la base arbitrer deux collectes concurrentes du même article ; la
 * citation (actualité, source) est elle aussi unique.
 *
 * <p>La collecte d'une source est sérialisée par un verrou consultatif de session PostgreSQL
 * ({@link #verrouiller(UUID)}) : la collecte à la demande, la première collecte et le planificateur
 * ne traitent jamais la même source en même temps.
 */
@ApplicationScoped
public class StockActualites {

    /** Ce dont la collecte a besoin pour une source. */
    public record SourceACollecter(UUID id, String type, String adresse, String libelle, UUID espaceId,
            UUID proprietaireId, String pageEmpreinte, String pageTexte) {
    }

    /**
     * Verrou consultatif de session sur une source, tenu par une connexion dédiée hors transaction ;
     * sa fermeture libère le verrou et rend la connexion.
     */
    public static final class Verrou implements AutoCloseable {

        private final Connection connexion;
        private final UUID sourceId;

        private Verrou(Connection connexion, UUID sourceId) {
            this.connexion = connexion;
            this.sourceId = sourceId;
        }

        @Override
        public void close() {
            try {
                try {
                    Jdbc.unique(connexion, DEVERROUILLER, Jdbc.parametres(sourceId.toString()),
                            resultat -> resultat.getBoolean(1));
                } finally {
                    Jdbc.fermer(connexion, "fermeture de la connexion de verrouillage impossible");
                }
            } catch (ErreurBase erreur) {
                LOG.errorf(erreur, "libération du verrou de collecte de la source %s impossible", sourceId);
            }
        }
    }

    private static final Logger LOG = Logger.getLogger(StockActualites.class);

    private static final int TITRE_MAX = 1000;
    private static final int MOTIF_MAX = 1000;

    // Clé du verrou consultatif d'une source : espace de clés propre à la collecte web, identifiant lié.
    private static final String VERROUILLER = "SELECT pg_try_advisory_lock(hashtext('collecte_web'), hashtext(?))";
    private static final String DEVERROUILLER = "SELECT pg_advisory_unlock(hashtext('collecte_web'), hashtext(?))";

    // Requêtes par périmètre : l'index unique partiel visé dépend du périmètre de la source.
    private static final String INSERER_ACTUALITE = """
            INSERT INTO actualite (id, espace_id, proprietaire_id, empreinte, type, titre, lien, texte, publie_le, recu_le)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, now())
            """;
    private static final String CONFLIT_ESPACE = "ON CONFLICT (espace_id, empreinte) WHERE espace_id IS NOT NULL DO NOTHING";
    private static final String CONFLIT_PROPRIETAIRE =
            "ON CONFLICT (proprietaire_id, empreinte) WHERE proprietaire_id IS NOT NULL DO NOTHING";
    private static final String ACTUALITE_ESPACE = "SELECT id FROM actualite WHERE espace_id = ? AND empreinte = ?";
    private static final String ACTUALITE_PROPRIETAIRE = "SELECT id FROM actualite WHERE proprietaire_id = ? AND empreinte = ?";

    @Inject
    Clock horloge;

    @Inject
    DataSource dataSource;

    @Inject
    Jdbc jdbc;

    @Inject
    Event<ActualiteRecue> evenements;

    @Transactional
    public Optional<SourceACollecter> source(UUID id) {
        return jdbc.unique(
                "SELECT id, type, adresse, libelle, espace_id, proprietaire_id, page_empreinte, page_texte FROM source_web WHERE id = ?",
                Jdbc.parametres(id), resultat -> new SourceACollecter(resultat.getObject(1, UUID.class), resultat.getString(2),
                        resultat.getString(3), resultat.getString(4), resultat.getObject(5, UUID.class),
                        resultat.getObject(6, UUID.class), resultat.getString(7), resultat.getString(8)));
    }

    /**
     * Prend sans attendre le verrou de collecte d'une source. La connexion qui le porte est obtenue
     * hors de toute transaction JTA et reste ouverte jusqu'à {@link Verrou#close()}.
     *
     * @return le verrou, ou vide si une autre collecte de cette source est en cours
     */
    @Transactional(TxType.NOT_SUPPORTED)
    public Optional<Verrou> verrouiller(UUID sourceId) {
        Connection connexion = Jdbc.ouvrir(dataSource, "verrouillage de la source " + sourceId + " impossible");
        boolean transmise = false;
        try {
            boolean obtenu = Jdbc.unique(connexion, VERROUILLER, Jdbc.parametres(sourceId.toString()),
                    resultat -> resultat.getBoolean(1)).orElse(false);
            if (!obtenu) {
                return Optional.empty();
            }
            transmise = true;
            return Optional.of(new Verrou(connexion, sourceId));
        } finally {
            if (!transmise) {
                rendreSansVerrou(connexion, sourceId);
            }
        }
    }

    private static void rendreSansVerrou(Connection connexion, UUID sourceId) {
        try {
            Jdbc.fermer(connexion, "fermeture de la connexion de verrouillage impossible");
        } catch (ErreurBase erreur) {
            // Échec de fermeture d'une connexion sans verrou : rien à libérer, seule la trace compte.
            LOG.debugf(erreur, "fermeture de la connexion de verrouillage de la source %s impossible", sourceId);
        }
    }

    /** Vrai si la prochaine collecte de la source est échue. */
    @Transactional
    public boolean echue(UUID sourceId) {
        return jdbc.unique("SELECT 1 FROM source_web WHERE id = ? AND prochaine_collecte_le <= ?",
                Jdbc.parametres(sourceId, Conversions.utc(horloge.instant())), resultat -> resultat.getInt(1)).isPresent();
    }

    /**
     * Avance la prochaine collecte d'une fréquence, avant de collecter la source (R-19).
     *
     * @return la prochaine collecte posée, à la précision de la base
     */
    @Transactional
    public Instant reporter(UUID sourceId, Duration frequence) {
        Instant reportee = horloge.instant().plus(frequence).truncatedTo(ChronoUnit.MICROS);
        jdbc.modifier("UPDATE source_web SET prochaine_collecte_le = ? WHERE id = ?",
                Jdbc.parametres(Conversions.utc(reportee), sourceId));
        return reportee;
    }

    /** Prochaine collecte de la source, vide si elle n'existe plus. */
    @Transactional
    public Optional<Instant> prochaineCollecte(UUID sourceId) {
        return jdbc.unique("SELECT prochaine_collecte_le FROM source_web WHERE id = ?", Jdbc.parametres(sourceId),
                resultat -> Conversions.instant(resultat, 1));
    }

    /**
     * Rétablit la prochaine collecte lue avant son report : la collecte n'a pas pu lire son contenu, faute de place
     * d'analyse, et la source garde son rang. Sans effet si la prochaine collecte n'est plus celle posée par le report :
     * une collecte ou une reprogrammation concurrente l'a changée.
     *
     * @return vrai si la prochaine collecte a été rétablie
     */
    @Transactional
    public boolean retablir(UUID sourceId, Instant prochaineCollecte, Instant reportee) {
        return jdbc.modifier("UPDATE source_web SET prochaine_collecte_le = ? WHERE id = ? AND prochaine_collecte_le = ?",
                Jdbc.parametres(Conversions.utc(prochaineCollecte), sourceId, Conversions.utc(reportee))) > 0;
    }

    /** Sources dont la prochaine collecte est échue, les plus anciennes d'abord. */
    @Transactional
    public List<UUID> echues(int limite) {
        return jdbc.lister("SELECT id FROM source_web WHERE prochaine_collecte_le <= ? ORDER BY prochaine_collecte_le, id LIMIT ?",
                Jdbc.parametres(Conversions.utc(horloge.instant()), limite), resultat -> resultat.getObject(1, UUID.class));
    }

    /** Enregistre les éléments d'un flux ; renvoie le nombre de citations nouvelles pour cette source. */
    @Transactional
    public int integrerFlux(SourceACollecter source, List<ElementFlux> elements) {
        int nouvelles = 0;
        for (ElementFlux element : elements) {
            UUID actualite = actualite(source, Deduplication.article(element), "ARTICLE", element.titre(), element.lien(),
                    element.texte(), element.publieLe());
            if (citer(actualite, source.id(), element.lien())) {
                nouvelles++;
                evenements.fire(new ActualiteRecue(actualite, source.id(), source.espaceId()));
            }
        }
        return nouvelles;
    }

    /**
     * Compare l'instantané d'une page au précédent ; un contenu différent crée une actualité datée
     * avec l'aperçu du changement (WEB-02-S1). Le premier instantané sert de référence, sans actualité.
     *
     * @return vrai si une actualité de changement a été citée
     */
    @Transactional
    public boolean integrerPage(SourceACollecter source, Instantane instantane) {
        boolean change = source.pageEmpreinte() != null && !source.pageEmpreinte().equals(instantane.empreinte());
        boolean citee = false;
        if (change) {
            String titre = "Modification de la page « " + source.libelle() + " »";
            String apercu = LecteurPage.apercu(source.pageTexte(), instantane.texte());
            UUID actualite = actualite(source, Deduplication.changementPage(source.adresse(), instantane.empreinte()),
                    "CHANGEMENT_PAGE", titre, source.adresse(), apercu, horloge.instant());
            citee = citer(actualite, source.id(), source.adresse());
            if (citee) {
                evenements.fire(new ActualiteRecue(actualite, source.id(), source.espaceId()));
            }
        }
        if (source.pageEmpreinte() == null || change) {
            jdbc.modifier("UPDATE source_web SET page_empreinte = ?, page_texte = ? WHERE id = ?",
                    Jdbc.parametres(instantane.empreinte(), instantane.texte(), source.id()));
        }
        return citee;
    }

    /** Collecte réussie : source active, prochaine collecte après la fréquence. */
    @Transactional
    public void succes(UUID sourceId, Duration frequence) {
        OffsetDateTime maintenant = Conversions.utc(horloge.instant());
        executer("""
                UPDATE source_web SET etat = 'ACTIVE', echecs_consecutifs = 0, derniere_erreur = NULL,
                       derniere_collecte_le = ?, dernier_succes_le = ?, prochaine_collecte_le = ?
                WHERE id = ?
                """, maintenant, maintenant, maintenant.plus(frequence), sourceId);
    }

    /**
     * Collecte en échec : source {@code EN_ERREUR} avec le motif ; la prochaine tentative est
     * espacée (fréquence × 2^(échecs − 1), au plus × 8).
     */
    @Transactional
    public void echec(UUID sourceId, String motif, Duration frequence) {
        Optional<Integer> echecsConsecutifs = jdbc.unique(
                "UPDATE source_web SET echecs_consecutifs = echecs_consecutifs + 1 WHERE id = ? RETURNING echecs_consecutifs",
                Jdbc.parametres(sourceId), resultat -> resultat.getInt(1));
        if (echecsConsecutifs.isEmpty()) {
            return;
        }
        int echecs = echecsConsecutifs.get();
        Duration attente = frequence.multipliedBy(1L << Math.min(echecs - 1, 3));
        OffsetDateTime maintenant = Conversions.utc(horloge.instant());
        executer("""
                UPDATE source_web SET etat = 'EN_ERREUR', derniere_erreur = ?, derniere_collecte_le = ?,
                       prochaine_collecte_le = ?
                WHERE id = ?
                """, Conversions.couper(motif, MOTIF_MAX), maintenant, maintenant.plus(attente), sourceId);
    }

    /**
     * Actualité du périmètre de la source pour cette empreinte, créée si elle n'existe pas. Le contenu
     * d'une actualité existante n'est jamais modifié ; seules les actualités de ce périmètre sont lues.
     */
    private UUID actualite(SourceACollecter source, String empreinte, String type, String titre, String lien, String texte,
            Instant publieLe) {
        boolean espace = source.espaceId() != null;
        UUID perimetre = espace ? source.espaceId() : source.proprietaireId();
        jdbc.modifier(INSERER_ACTUALITE + (espace ? CONFLIT_ESPACE : CONFLIT_PROPRIETAIRE),
                Jdbc.parametres(UUID.randomUUID(), espace ? perimetre : null, espace ? null : perimetre, empreinte, type,
                        Conversions.couper(titre, TITRE_MAX), lien, texte == null ? "" : texte, Conversions.utc(publieLe)));
        return jdbc.unique(espace ? ACTUALITE_ESPACE : ACTUALITE_PROPRIETAIRE, Jdbc.parametres(perimetre, empreinte),
                resultat -> resultat.getObject(1, UUID.class))
                .orElseThrow(() -> new IllegalStateException("actualité " + empreinte + " introuvable après son insertion"));
    }

    private boolean citer(UUID actualite, UUID source, String lien) {
        return jdbc.modifier("""
                INSERT INTO actualite_source (actualite_id, source_id, lien, recu_le) VALUES (?, ?, ?, now())
                ON CONFLICT DO NOTHING
                """, Jdbc.parametres(actualite, source, lien)) == 1;
    }

    private void executer(String sql, Object... parametres) {
        jdbc.modifier(sql, Jdbc.parametres(parametres));
    }
}
