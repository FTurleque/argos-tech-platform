package io.argos.catalog.dictionnaire;

import java.sql.Connection;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.commun.Jdbc;

/**
 * Lectures des domaines métier publiées par {@code catalog}, propriétaire de {@code domaine_metier} (ARCH-0053). Chaque
 * lecture se fait sur la connexion de l'appelant : son contexte RLS s'applique.
 */
@ApplicationScoped
public class LectureDomaines {

    /** Domaine d'un espace, désigné par son code. */
    public record CodeDomaine(UUID espaceId, String code) {
    }

    private record Libelle(CodeDomaine domaine, String texte) {
    }

    /** Libellés des domaines des espaces donnés. */
    public Map<CodeDomaine, String> libelles(Connection connexion, Collection<UUID> espaces) {
        Map<CodeDomaine, String> libelles = new LinkedHashMap<>();
        Jdbc.lister(connexion, "SELECT espace_id, code, libelle FROM domaine_metier WHERE espace_id = ANY (?)",
                Jdbc.parametres(new Jdbc.Tableau("uuid", espaces)),
                resultat -> new Libelle(new CodeDomaine(resultat.getObject(1, UUID.class), resultat.getString(2)),
                        resultat.getString(3)))
                .forEach(ligne -> libelles.put(ligne.domaine(), ligne.texte()));
        return libelles;
    }

    /** Vrai si l'espace a un domaine de ce code. */
    public boolean existe(Connection connexion, UUID espaceId, String code) {
        return Jdbc.unique(connexion, "SELECT 1 FROM domaine_metier WHERE espace_id = ? AND code = ?",
                Jdbc.parametres(espaceId, code), resultat -> resultat.getInt(1)).isPresent();
    }
}
