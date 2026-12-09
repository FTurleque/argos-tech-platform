package io.argos.aigateway;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.ContexteBase;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.commun.Jdbc;

/**
 * Résumés IA conservés dans {@code ia_resume} (IAG-06), clé : nature, élément et version du prompt.
 *
 * <p>La lecture se fait sous le rôle {@code argos_app} avec le compte de l'appelant : la politique de la table n'expose
 * un résumé que si l'élément est visible de ce compte. Elle porte sur les seuls éléments d'une page, en une requête. La
 * conservation se fait sous l'utilisateur de connexion, hors requête, et ne remplace jamais un résumé déjà conservé.
 */
@ApplicationScoped
public class ResumesConserves {

    @Inject
    ContexteBase base;

    @Inject
    DataSource dataSource;

    /** Résumés conservés des éléments désignés, visibles du compte, par identifiant d'élément ; en une requête. */
    public Map<UUID, String> lire(NatureResume nature, Collection<UUID> elements, int versionPrompt, UUID compteId) {
        if (elements.isEmpty()) {
            return Map.of();
        }
        return base.executer(new Contexte(compteId, null, null), connexion -> {
            Map<UUID, String> conserves = new HashMap<>();
            Jdbc.lister(connexion, "SELECT element_id, resume FROM ia_resume WHERE nature = ? AND version_prompt = ?"
                    + " AND element_id = ANY (?)", Jdbc.parametres(nature.name(), versionPrompt,
                    new Jdbc.Tableau("uuid", elements)), resultat -> Map.entry(resultat.getObject(1, UUID.class),
                    resultat.getString(2))).forEach(entree -> conserves.put(entree.getKey(), entree.getValue()));
            return conserves;
        });
    }

    /** Vrai si un résumé est conservé pour cette clé, quel que soit le compte (lecture technique). */
    boolean existe(NatureResume nature, UUID element, int versionPrompt) {
        return Jdbc.surConnexion(dataSource, "Lecture d'un résumé IA impossible", connexion -> Jdbc.unique(connexion,
                "SELECT 1 FROM ia_resume WHERE nature = ? AND element_id = ? AND version_prompt = ?",
                Jdbc.parametres(nature.name(), element, versionPrompt), resultat -> 1).isPresent());
    }

    /**
     * Conserve le résumé de la clé ; faux si la clé est déjà conservée, ce qui laisse le résumé existant intact : deux
     * productions simultanées conservent au plus un résumé.
     */
    public boolean conserver(NatureResume nature, UUID element, int versionPrompt, String resume, String modele,
            Instant instant) {
        return Jdbc.surConnexion(dataSource, "Conservation d'un résumé IA impossible", connexion -> Jdbc.modifier(connexion,
                "INSERT INTO ia_resume (nature, element_id, version_prompt, resume, modele, cree_le) VALUES (?, ?, ?, ?, ?, ?)"
                        + " ON CONFLICT DO NOTHING", Jdbc.parametres(nature.name(), element, versionPrompt, resume,
                        modele, Timestamp.from(instant))) > 0);
    }
}
