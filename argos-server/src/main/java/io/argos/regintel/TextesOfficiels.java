package io.argos.regintel;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.ingestion.legi.TexteJorf;

/**
 * Textes officiels collectés (table {@code texte_officiel}, données publiques sans espace), sous
 * l'utilisateur de connexion. Un texte est enregistré une seule fois par identifiant officiel, même si
 * la collecte d'un jour est rejouée (REG-01-S1) : {@code INSERT … ON CONFLICT DO NOTHING}.
 */
@ApplicationScoped
public class TextesOfficiels {

    static final String COLONNES = """
            id, identifiant, nature, numero, nor, ministere, titre, date_publication, date_signature, date_effet,
            motif_date_effet, codes_ids, codes_libelles, articles_modifies, extrait""";

    @Inject
    Jdbc jdbc;

    /** Enregistre le texte s'il est inconnu ; renvoie son identifiant interne s'il vient d'être créé. */
    public Optional<UUID> enregistrer(TexteJorf texte, Instant maintenant) {
        Optional<DatesTexte.DateEffet> effet = DatesTexte.dateEffet(texte.datePublication(), texte.contenu());
        UUID id = UUID.randomUUID();
        Jdbc.Liaison liaison = Jdbc.parametres(id, texte.identifiant(), Conversions.couper(texte.nature(), 64),
                Conversions.couper(texte.numero(), 64), Conversions.couper(texte.nor(), 16),
                Conversions.couper(texte.ministere(), 500), Conversions.couper(texte.titre(), 2000), texte.datePublication(),
                texte.dateSignature(), effet.map(DatesTexte.DateEffet::date).orElse(null),
                effet.map(DatesTexte.DateEffet::motif).orElse(null),
                new Jdbc.Tableau("varchar", texte.codesModifies().stream().map(TexteJorf.CodeModifie::identifiant).toList()),
                new Jdbc.Tableau("varchar",
                        texte.codesModifies().stream().map(code -> Conversions.couper(code.libelle(), 300)).toList()),
                new Jdbc.Tableau("varchar",
                        texte.articlesModifies().stream().limit(200).map(article -> Conversions.couper(article, 300)).toList()),
                texte.contenu() == null ? "" : Conversions.couper(texte.contenu(), 20000),
                Conversions.couper(texte.archive(), 200), Conversions.utc(maintenant));
        int inseres = jdbc.modifier("""
                INSERT INTO texte_officiel (id, identifiant, source, nature, numero, nor, ministere, titre, date_publication,
                    date_signature, date_effet, motif_date_effet, codes_ids, codes_libelles, articles_modifies, extrait,
                    archive, collecte_le)
                VALUES (?, ?, 'JORF', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (identifiant) DO NOTHING
                """, liaison);
        return inseres == 1 ? Optional.of(id) : Optional.empty();
    }

    /** Textes désignés, dans l'ordre de publication. */
    public List<TexteOfficiel> lire(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }
        return jdbc.lister("SELECT " + COLONNES + " FROM texte_officiel WHERE id = ANY (?) ORDER BY date_publication, identifiant",
                Jdbc.parametres(new Jdbc.Tableau("uuid", ids)), resultat -> texte(resultat, 1));
    }

    /** Identifiants internes des textes enregistrés depuis les archives désignées (rejeu d'un jour). */
    public List<UUID> idsDesArchives(Collection<String> archives) {
        if (archives.isEmpty()) {
            return new ArrayList<>();
        }
        return jdbc.lister("SELECT id FROM texte_officiel WHERE archive = ANY (?) ORDER BY date_publication, identifiant",
                Jdbc.parametres(new Jdbc.Tableau("varchar", archives)), resultat -> resultat.getObject(1, UUID.class));
    }

    /** Lit un texte à partir de la colonne {@code debut} (ordre de {@link #COLONNES}). */
    static TexteOfficiel texte(ResultSet resultat, int debut) throws SQLException {
        int colonne = debut;
        UUID id = resultat.getObject(colonne++, UUID.class);
        String identifiant = resultat.getString(colonne++);
        String nature = resultat.getString(colonne++);
        String numero = resultat.getString(colonne++);
        String nor = resultat.getString(colonne++);
        String ministere = resultat.getString(colonne++);
        String titre = resultat.getString(colonne++);
        LocalDate publication = resultat.getObject(colonne++, LocalDate.class);
        LocalDate signature = resultat.getObject(colonne++, LocalDate.class);
        LocalDate effet = resultat.getObject(colonne++, LocalDate.class);
        String motif = resultat.getString(colonne++);
        List<String> codesIds = tableau(resultat.getArray(colonne++));
        List<String> codesLibelles = tableau(resultat.getArray(colonne++));
        List<String> articles = tableau(resultat.getArray(colonne++));
        String extrait = resultat.getString(colonne);
        List<TexteOfficiel.Code> codes = new ArrayList<>();
        for (int position = 0; position < codesIds.size() && position < codesLibelles.size(); position++) {
            codes.add(new TexteOfficiel.Code(codesIds.get(position), codesLibelles.get(position)));
        }
        return new TexteOfficiel(id, identifiant, nature, numero, nor, ministere, titre, publication, signature, effet, motif,
                codes, articles, extrait);
    }

    static List<String> tableau(Array tableauSql) throws SQLException {
        return tableauSql == null ? List.of() : Arrays.asList((String[]) tableauSql.getArray());
    }
}
