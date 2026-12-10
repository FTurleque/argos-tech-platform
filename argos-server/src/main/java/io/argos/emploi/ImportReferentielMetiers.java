package io.argos.emploi;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.commun.ErreurBase;
import io.quarkus.runtime.StartupEvent;

/**
 * Import du référentiel des métiers au démarrage (EMP-02) : l'exploitant place le fichier du ROME (format de
 * {@link ReferentielMetiers}) sur le serveur et en règle le chemin et la version ; le serveur l'importe quand la version réglée
 * diffère de celle de la copie en place, et ne le relit pas sinon. Un fichier absent, illisible ou refusé ne bloque pas le
 * démarrage : la copie en place est gardée et l'échec est journalisé sans le chemin du fichier. L'obtention du fichier et sa
 * licence relèvent de l'exploitant (questions G-Q67 et G-Q69).
 */
@ApplicationScoped
public class ImportReferentielMetiers {

    /** Issue d'une tentative d'import. */
    public enum Resultat {
        /** Chemin ou version non réglés : rien n'est lu. */
        NON_CONFIGURE,
        /** La copie en place est déjà de la version réglée : le fichier n'est pas relu. */
        A_JOUR,
        /** Le fichier a remplacé la copie. */
        IMPORTE,
        /** Le fichier est absent, illisible ou refusé : la copie en place est gardée. */
        ECHEC
    }

    private static final Logger LOG = Logger.getLogger(ImportReferentielMetiers.class);

    /** Chemin du fichier du ROME sur le serveur ; absent : aucun import. */
    @ConfigProperty(name = "argos.emploi.rome.fichier")
    Optional<String> fichier;

    /** Version du fichier, par exemple le millésime publié par France Travail ; absente : aucun import. */
    @ConfigProperty(name = "argos.emploi.rome.version")
    Optional<String> version;

    @Inject
    ReferentielMetiers referentiel;

    void auDemarrage(@Observes StartupEvent demarrage) {
        importerSiNouveau();
    }

    /** Importe le fichier réglé si sa version n'est pas celle de la copie en place. */
    public Resultat importerSiNouveau() {
        if (fichier.isEmpty() || fichier.get().isBlank() || version.isEmpty() || version.get().isBlank()) {
            return Resultat.NON_CONFIGURE;
        }
        String versionReglee = version.get().strip();
        try {
            if (referentiel.versionImportee().filter(versionReglee::equals).isPresent()) {
                return Resultat.A_JOUR;
            }
            try (InputStream csv = Files.newInputStream(Path.of(fichier.get().strip()))) {
                ReferentielMetiers.BilanImport bilan = referentiel.importer(csv, versionReglee);
                LOG.infof("référentiel des métiers importé : %d métiers, %d appellations, %d lignes écartées", bilan.metiers(),
                        bilan.appellations(), bilan.rejetees());
            }
            return Resultat.IMPORTE;
        } catch (IllegalArgumentException refuse) {
            LOG.warnf("import du référentiel des métiers refusé : %s", refuse.getMessage());
        } catch (IOException | UncheckedIOException illisible) {
            LOG.warnf("import du référentiel des métiers impossible : fichier illisible (%s)", illisible.getClass().getSimpleName());
        } catch (ErreurBase panne) {
            LOG.errorf(panne, "import du référentiel des métiers impossible : base indisponible");
        }
        return Resultat.ECHEC;
    }
}
