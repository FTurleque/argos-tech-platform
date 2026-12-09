package io.argos.aigateway;

import java.sql.Timestamp;
import java.time.Instant;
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
 * Résumés IA conservés dans {@code ia_resume} (IAG-06), clé : nature, élément et version du prompt, avec l'empreinte du
 * contenu résumé : un résumé n'est rendu que pour le contenu courant de l'élément, un élément révisé est résumé de nouveau.
 *
 * <p>La lecture se fait sous le rôle {@code argos_app} avec le compte de l'appelant : la politique de la table n'expose
 * un résumé que si l'élément est visible de ce compte. Elle porte sur les seuls éléments d'une page, en une requête. La
 * conservation se fait sous l'utilisateur de connexion, hors requête, et ne remplace un résumé que si l'empreinte change.
 */
@ApplicationScoped
public class ResumesConserves {

    @Inject
    ContexteBase base;

    @Inject
    DataSource dataSource;

    /**
     * Résumés conservés des éléments désignés, visibles du compte, par identifiant d'élément ; en une requête. Un résumé
     * n'est rendu que si son empreinte est celle du contenu courant de l'élément (clé de {@code empreintes}).
     */
    public Map<UUID, String> lire(NatureResume nature, Map<UUID, String> empreintes, int versionPrompt, UUID compteId) {
        if (empreintes.isEmpty()) {
            return Map.of();
        }
        return base.executer(new Contexte(compteId, null, null), connexion -> {
            Map<UUID, String> conserves = new HashMap<>();
            Jdbc.lister(connexion, "SELECT element_id, resume, empreinte FROM ia_resume WHERE nature = ?"
                    + " AND version_prompt = ? AND element_id = ANY (?)", Jdbc.parametres(nature.name(), versionPrompt,
                    new Jdbc.Tableau("uuid", empreintes.keySet())), resultat -> new ResumeLu(
                    resultat.getObject(1, UUID.class), resultat.getString(2), resultat.getString(3)))
                    .stream().filter(resumeLu -> resumeLu.empreinte().equals(empreintes.get(resumeLu.element())))
                    .forEach(resumeLu -> conserves.put(resumeLu.element(), resumeLu.resume()));
            return conserves;
        });
    }

    private record ResumeLu(UUID element, String resume, String empreinte) {
    }

    /** Vrai si le résumé de cette clé est conservé pour ce contenu, quel que soit le compte (lecture technique). */
    boolean existe(NatureResume nature, UUID element, int versionPrompt, String empreinte) {
        return Jdbc.surConnexion(dataSource, "Lecture d'un résumé IA impossible", connexion -> Jdbc.unique(connexion,
                "SELECT 1 FROM ia_resume WHERE nature = ? AND element_id = ? AND version_prompt = ? AND empreinte = ?",
                Jdbc.parametres(nature.name(), element, versionPrompt, empreinte), resultat -> 1).isPresent());
    }

    /**
     * Conserve le résumé de la clé pour ce contenu ; faux si ce contenu est déjà résumé, ce qui laisse le résumé existant
     * intact : deux productions simultanées conservent au plus un résumé. Un contenu révisé remplace le résumé périmé.
     */
    public boolean conserver(NatureResume nature, UUID element, int versionPrompt, String empreinte, String resume,
            String modele, Instant instant) {
        return Jdbc.surConnexion(dataSource, "Conservation d'un résumé IA impossible", connexion -> Jdbc.modifier(connexion,
                "INSERT INTO ia_resume (nature, element_id, version_prompt, empreinte, resume, modele, cree_le)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (nature, element_id, version_prompt) DO UPDATE"
                        + " SET empreinte = EXCLUDED.empreinte, resume = EXCLUDED.resume, modele = EXCLUDED.modele,"
                        + " cree_le = EXCLUDED.cree_le WHERE ia_resume.empreinte <> EXCLUDED.empreinte",
                Jdbc.parametres(nature.name(), element, versionPrompt, empreinte, resume, modele,
                        Timestamp.from(instant))) > 0);
    }
}
