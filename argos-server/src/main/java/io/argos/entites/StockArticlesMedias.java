package io.argos.entites;

import java.time.Instant;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Articles collectés des médias spécialisés (ENT-08, table {@code media_article}) : écriture idempotente par média et
 * clé d'article, sous le rôle technique (aucune donnée de compte).
 */
@ApplicationScoped
class StockArticlesMedias {

    /**
     * Article d'un flux à enregistrer.
     *
     * @param cle         empreinte de l'identifiant, du lien ou du contenu de l'élément du flux
     * @param extrait     texte brut de {@value CollecteEntites#EXTRAIT_MAX} caractères au plus
     * @param rapportePar nom du média qui rapporte l'information ; {@code null} si une source de référence la confirme
     */
    record ArticleCollecte(String cle, String titre, String extrait, String lien, Instant publieLe, String rapportePar) {
    }

    /** Article en base : son identifiant, et vrai si cet enregistrement l'a créé. */
    record Enregistre(UUID id, boolean nouveau) {
    }

    @Inject
    Jdbc jdbc;

    /** Écrit l'article s'il est nouveau pour ce média ; sinon l'article déjà gardé est rendu, inchangé. */
    Enregistre enregistrer(String media, ArticleCollecte article, Instant collecteLe) {
        int ecrites = jdbc.modifier("""
                INSERT INTO media_article (id, media, cle, titre, extrait, lien, publie_le, rapporte_par, collecte_le)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (media, cle) DO NOTHING
                """, Jdbc.parametres(UUID.randomUUID(), media, article.cle(), article.titre(), article.extrait(),
                article.lien(), Conversions.utc(article.publieLe()), article.rapportePar(), Conversions.utc(collecteLe)));
        UUID id = jdbc.unique("SELECT id FROM media_article WHERE media = ? AND cle = ?",
                Jdbc.parametres(media, article.cle()), ligne -> ligne.getObject(1, UUID.class)).orElseThrow(
                () -> new IllegalStateException("article de média absent après écriture : " + media));
        return new Enregistre(id, ecrites == 1);
    }
}
