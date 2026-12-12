package io.argos.signal.web;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Sources web de portée {@value SourceWeb#CATALOGUE} : sources éditoriales des sujets du catalogue (SUJ-12, ADR-0050).
 *
 * <p>Chaque source déclarée devient une ligne de {@code source_web} sans espace, sans propriétaire et sans créateur,
 * identifiée par sa clé du catalogue et portant les sujets publiés qui la désignent. Le collecteur web la collecte comme
 * les autres sources ; en base, elle n'est lisible que des comptes qu'un abonnement actif fait suivre l'un de ses sujets
 * (migration V55). Les écritures se font hors contexte utilisateur : {@code argos_app} ne crée, ne modifie ni ne supprime
 * une source du catalogue. Son thème est le libellé du premier de ses sujets (WEB-11), réécrit à chaque synchronisation.
 */
@ApplicationScoped
public class SourcesDuCatalogue {

    private static final Logger LOG = Logger.getLogger(SourcesDuCatalogue.class);

    /**
     * Source éditoriale à tenir collectée.
     *
     * @param cle     identifiant de la source au catalogue
     * @param libelle nom cité avec chaque actualité (éditeur et licence)
     * @param adresse adresse du flux
     * @param sujets  sujets publiés qui la désignent, non vide
     */
    public record Declaration(String cle, String libelle, String adresse, List<String> sujets) {

        public Declaration {
            sujets = List.copyOf(sujets);
        }
    }

    /** Bilan d'une synchronisation : sources créées ou mises à jour, et sources supprimées. */
    public record Bilan(int tenues, int supprimees) {
    }

    @Inject
    Jdbc jdbc;

    @Inject
    RangementAutomatique rangement;

    /** Horloge commune du serveur (producteur {@code io.argos.horloge}), remplaçable par les tests. */
    @Inject
    Clock horloge;

    /**
     * Aligne les sources du catalogue en base sur les déclarations : une source nouvelle est créée, échue tout de suite ;
     * une source connue reçoit son adresse, son libellé et ses sujets ; une source qui n'est plus déclarée est supprimée
     * avec ses citations. Une adresse changée remet la source, un flux, en attente de collecte immédiate, sans état d'erreur.
     */
    @Transactional
    public Bilan synchroniser(List<Declaration> declarations) {
        OffsetDateTime maintenant = Conversions.utc(horloge.instant());
        int tenues = 0;
        for (Declaration declaration : declarations) {
            tenues += jdbc.modifier("""
                    INSERT INTO source_web (id, portee, type, adresse, libelle, cle_catalogue, sujets, prochaine_collecte_le,
                                            theme, theme_provenance)
                    VALUES (?, 'CATALOGUE', 'FLUX', ?, ?, ?, ?, ?, ?, 'AUTOMATIQUE')
                    ON CONFLICT (cle_catalogue) WHERE cle_catalogue IS NOT NULL DO UPDATE
                        SET libelle = EXCLUDED.libelle, sujets = EXCLUDED.sujets, adresse = EXCLUDED.adresse,
                            theme = EXCLUDED.theme, theme_provenance = EXCLUDED.theme_provenance,
                            etat = CASE WHEN source_web.adresse = EXCLUDED.adresse THEN source_web.etat ELSE 'ACTIVE' END,
                            echecs_consecutifs = CASE WHEN source_web.adresse = EXCLUDED.adresse
                                THEN source_web.echecs_consecutifs ELSE 0 END,
                            derniere_erreur = CASE WHEN source_web.adresse = EXCLUDED.adresse
                                THEN source_web.derniere_erreur END,
                            prochaine_collecte_le = CASE WHEN source_web.adresse = EXCLUDED.adresse
                                THEN source_web.prochaine_collecte_le ELSE EXCLUDED.prochaine_collecte_le END
                    WHERE source_web.portee = 'CATALOGUE'
                    """, Jdbc.parametres(UUID.randomUUID(), declaration.adresse(),
                    Conversions.couper(declaration.libelle(), SourcesWeb.LIBELLE_MAX), declaration.cle(),
                    new Jdbc.Tableau("text", declaration.sujets()), maintenant,
                    rangement.themeDesSujets(declaration.sujets())));
        }
        int supprimees = jdbc.modifier("DELETE FROM source_web WHERE portee = 'CATALOGUE' AND cle_catalogue <> ALL (?)",
                Jdbc.parametres(new Jdbc.Tableau("text", declarations.stream().map(Declaration::cle).toList())));
        LOG.infof("sources éditoriales du catalogue : %d tenue(s), %d supprimée(s)", tenues, supprimees);
        return new Bilan(tenues, supprimees);
    }
}
