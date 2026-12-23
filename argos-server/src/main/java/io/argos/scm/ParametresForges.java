package io.argos.scm;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Produces;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.quarkus.runtime.StartupEvent;

/**
 * Accès configuré aux forges GitLab et GitHub, commun aux lecteurs de dépôts, d'activité et de demandes d'évolution.
 *
 * @param timeout délai de connexion, d'attente des en-têtes, puis de lecture du corps ({@code argos.sources.http-timeout})
 * @param gitlabUrl adresse de base de GitLab ({@code argos.scm.gitlab.url})
 * @param githubUrl adresse de base de l'API GitHub ({@code argos.scm.github.url})
 * @param gitlabToken jeton GitLab, absent s'il n'est pas configuré ({@code argos.scm.gitlab.token})
 * @param githubToken jeton GitHub, absent s'il n'est pas configuré ({@code argos.scm.github.token})
 * @param gitlabProprietairesAdmis groupes GitLab dont le serveur lit les dépôts avec son jeton
 *        ({@code argos.scm.gitlab.proprietaires-admis}, {@link ProprietairesAdmis})
 * @param githubProprietairesAdmis propriétaires GitHub dont le serveur lit les dépôts avec son jeton
 *        ({@code argos.scm.github.proprietaires-admis}, {@link ProprietairesAdmis})
 */
public record ParametresForges(Duration timeout, String gitlabUrl, String githubUrl, Optional<String> gitlabToken,
        Optional<String> githubToken, List<String> gitlabProprietairesAdmis, List<String> githubProprietairesAdmis) {

    /** Listes de propriétaires recopiées en listes immuables, vides si elles sont absentes. */
    public ParametresForges {
        gitlabProprietairesAdmis = gitlabProprietairesAdmis == null ? List.of() : List.copyOf(gitlabProprietairesAdmis);
        githubProprietairesAdmis = githubProprietairesAdmis == null ? List.of() : List.copyOf(githubProprietairesAdmis);
    }

    /** Produit les paramètres des forges et les propriétaires admis depuis la configuration. */
    @ApplicationScoped
    static class Producteur {

        private static final Logger LOG = Logger.getLogger(ParametresForges.class);

        @ConfigProperty(name = "argos.sources.http-timeout")
        Duration timeout;

        @ConfigProperty(name = "argos.scm.gitlab.url")
        String gitlabUrl;

        @ConfigProperty(name = "argos.scm.github.url")
        String githubUrl;

        @ConfigProperty(name = "argos.scm.gitlab.token")
        Optional<String> gitlabToken;

        @ConfigProperty(name = "argos.scm.github.token")
        Optional<String> githubToken;

        @ConfigProperty(name = "argos.scm.gitlab.proprietaires-admis")
        Optional<List<String>> gitlabProprietairesAdmis;

        @ConfigProperty(name = "argos.scm.github.proprietaires-admis")
        Optional<List<String>> githubProprietairesAdmis;

        @Produces
        @Dependent
        ParametresForges parametres() {
            return new ParametresForges(timeout, gitlabUrl, githubUrl, gitlabToken, githubToken,
                    gitlabProprietairesAdmis.orElse(List.of()), githubProprietairesAdmis.orElse(List.of()));
        }

        @Produces
        @Dependent
        ProprietairesAdmis proprietairesAdmis() {
            return ProprietairesAdmis.depuis(parametres());
        }

        /** Signale au démarrage une forge dotée d'un jeton sans propriétaire admis : aucun de ses dépôts n'est lu. */
        void signalerForgesFermees(@Observes StartupEvent demarrage) {
            ProprietairesAdmis admis = proprietairesAdmis();
            for (String forge : List.of("GITHUB", "GITLAB")) {
                if (admis.refuseTout(forge)) {
                    LOG.warnf("Jeton %s configuré sans propriétaire admis (ARGOS_%s_PROPRIETAIRES_ADMIS) : aucun dépôt ni "
                            + "aucune demande d'évolution de cette forge ne sera lu.", forge, forge);
                }
            }
        }
    }
}
