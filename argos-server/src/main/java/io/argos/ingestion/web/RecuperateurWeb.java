package io.argos.ingestion.web;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipException;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.ingestion.web.RecuperationRefusee.Motif;
import io.vertx.core.Vertx;

/**
 * Récupération bornée d'une adresse de veille (WEB-03, WEB-07, R-12) : chaque adresse, y compris chaque
 * destination de redirection, passe par {@link GardeAdresses} <em>avant</em> toute requête, et la requête
 * part vers une adresse IP issue de ce contrôle, sans nouvelle résolution du nom ({@link TransportEpingle}) ;
 * les redirections sont suivies une à une (au plus {@code argos.veille-web.redirections-max}) ; la durée
 * totale, la taille des en-têtes et celle du contenu sont bornées. Aucune adresse trouvée dans un contenu collecté n'est
 * jamais récupérée. L'échéance est une durée mesurée sur l'horloge monotone de la JVM
 * ({@code System.nanoTime()}) ; la coupure d'une lecture trop lente passe par la {@link MinuterieCoupure}.
 */
@ApplicationScoped
public class RecuperateurWeb {

    private static final Logger LOG = Logger.getLogger(RecuperateurWeb.class);

    /** Contenu récupéré : adresse finale après redirections, type déclaré et octets reçus. */
    public record Contenu(URI adresseFinale, String typeContenu, byte[] octets) {
    }

    /**
     * Réponse brute d'une requête unique, sans suivi de redirection ; {@code codage} est vide sans codage annoncé ;
     * {@code tronquee} est vrai quand le transport a coupé le corps à la taille maximale, que {@code corps} ne porte
     * alors qu'en partie.
     */
    record Reponse(int statut, Optional<String> location, Optional<String> typeContenu, String codage, InputStream corps,
            boolean tronquee) {
    }

    /**
     * Bornes d'une récupération.
     *
     * @param delai durée totale maximale
     * @param redirectionsMax nombre maximal de redirections suivies
     * @param tailleMax taille maximale du contenu, en octets
     * @param enTetesMax taille maximale des en-têtes d'une réponse, cumulés, en octets
     */
    record Bornes(Duration delai, int redirectionsMax, long tailleMax, int enTetesMax) {

        /** Produit les bornes depuis la configuration de la veille web. */
        @ApplicationScoped
        static class Producteur {

            @ConfigProperty(name = "argos.veille-web.delai", defaultValue = "PT10S")
            Duration delai;

            @ConfigProperty(name = "argos.veille-web.redirections-max", defaultValue = "5")
            int redirectionsMax;

            @ConfigProperty(name = "argos.veille-web.taille-max-octets", defaultValue = "8388608")
            long tailleMax;

            @ConfigProperty(name = "argos.veille-web.en-tetes-max-octets", defaultValue = "32768")
            int enTetesMax;

            @Produces
            @Dependent
            Bornes bornes() {
                return new Bornes(delai, redirectionsMax, tailleMax, enTetesMax);
            }
        }
    }

    /**
     * Envoi d'une requête GET unique vers une adresse IP de la destination contrôlée, sans résolution DNS ;
     * remplaçable dans les tests unitaires. Le corps rendu peut être un flux encore en cours de réception : sa
     * lecture reste bornée par l'échéance de la récupération. Le transport de production ({@link TransportEpingle})
     * le rend déjà reçu en entier dans ce délai.
     */
    @FunctionalInterface
    interface Transport {
        Reponse envoyer(DestinationControlee destination, Duration delai) throws IOException, InterruptedException;
    }

    static final String AGENT = "Argos-veille/1.0 (+collecteur RSS/Atom)";

    private static final int TAMPON_OCTETS = 8192;
    /** Plus grande taille de tableau que la JVM accorde sans risque. */
    private static final int TABLEAU_MAX_OCTETS = Integer.MAX_VALUE - 8;
    /** Bornes des statuts HTTP de succès (2xx) et de redirection (3xx), bornes hautes exclues. */
    private static final int STATUT_SUCCES_MIN = 200;
    private static final int STATUT_REDIRECTION_MIN = 300;
    private static final int STATUT_ERREUR_CLIENT_MIN = 400;
    /** « Non modifié » : réponse 3xx qui n'est pas une redirection. */
    private static final int STATUT_NON_MODIFIE = 304;

    private final GardeAdresses garde;
    private final Transport transport;
    private final Duration delai;
    private final int redirectionsMax;
    private final long tailleMax;
    private final MinuterieCoupure minuterie;

    @Inject
    RecuperateurWeb(GardeAdresses garde, Vertx vertx, MinuterieCoupure minuterie, Bornes bornes) {
        this(garde, new TransportEpingle(vertx, bornes, Optional.empty()), bornes, minuterie);
    }

    RecuperateurWeb(GardeAdresses garde, Transport transport, Bornes bornes, MinuterieCoupure minuterie) {
        this.garde = garde;
        this.transport = transport;
        this.minuterie = minuterie;
        this.delai = bornes.delai();
        this.redirectionsMax = bornes.redirectionsMax();
        this.tailleMax = bornes.tailleMax();
    }

    /** Libère le client HTTP du transport de production à l'arrêt du serveur. */
    @PreDestroy
    void fermerTransport() {
        if (transport instanceof TransportEpingle epingle) {
            epingle.close();
        }
    }

    /** Vérifie puis récupère une adresse saisie par un utilisateur. */
    public Contenu recuperer(String adresse) {
        return recuperer(GardeAdresses.analyser(adresse));
    }

    /**
     * Récupère une adresse : elle est contrôlée (une seule résolution DNS), puis la connexion vise une adresse IP
     * de ce contrôle ; chaque redirection est contrôlée et suivie de la même façon.
     */
    public Contenu recuperer(URI adresse) {
        long echeance = System.nanoTime() + delai.toNanos();
        DestinationControlee courante = garde.verifier(GardeAdresses.analyser(adresse.toString()), Motif.ADRESSE_INTERDITE);
        for (int sauts = 0; ; sauts++) {
            Reponse reponse = envoyer(courante, restant(echeance, courante.uri()));
            int statut = reponse.statut();
            if (statut >= STATUT_REDIRECTION_MIN && statut < STATUT_ERREUR_CLIENT_MIN && statut != STATUT_NON_MODIFIE) {
                fermer(reponse.corps());
                if (sauts >= redirectionsMax) {
                    throw new RecuperationRefusee(Motif.TROP_DE_REDIRECTIONS,
                            "Plus de " + redirectionsMax + " redirections pour " + courante.hote() + ".");
                }
                URI suivante = GardeAdresses.redirection(courante.uri(), reponse.location().orElse(null));
                courante = garde.verifier(suivante, Motif.REDIRECTION_INTERDITE);
                continue;
            }
            if (statut < STATUT_SUCCES_MIN || statut >= STATUT_REDIRECTION_MIN) {
                fermer(reponse.corps());
                throw new RecuperationRefusee(Motif.REPONSE_HTTP, "Réponse HTTP " + statut + " de " + courante.hote() + ".");
            }
            if (reponse.tronquee()) {
                fermer(reponse.corps());
                throw contenuTropVolumineux(courante.uri());
            }
            byte[] octets = lire(reponse, echeance, courante.uri());
            return new Contenu(courante.uri(), reponse.typeContenu().orElse(""), octets);
        }
    }

    private Reponse envoyer(DestinationControlee destination, Duration restant) {
        String hote = destination.hote();
        try {
            return transport.envoyer(destination, restant);
        } catch (HttpTimeoutException erreur) {
            throw new RecuperationRefusee(Motif.DELAI_DEPASSE, "Délai dépassé pour " + hote + ".", erreur);
        } catch (IOException erreur) {
            throw new RecuperationRefusee(Motif.ERREUR_RESEAU, "Erreur réseau pour " + hote + ".", erreur);
        } catch (InterruptedException erreur) {
            Thread.currentThread().interrupt();
            throw new RecuperationRefusee(Motif.ERREUR_RESEAU, "Récupération interrompue pour " + hote + ".", erreur);
        }
    }

    private static Duration restant(long echeance, URI uri) {
        Duration reste = Duration.ofNanos(echeance - System.nanoTime());
        if (reste.isNegative() || reste.isZero()) {
            throw new RecuperationRefusee(Motif.DELAI_DEPASSE, "Délai dépassé pour " + uri.getHost() + ".");
        }
        return reste;
    }

    /** Lit le corps décodé d'une réponse de succès, sous la taille maximale et l'échéance. */
    private byte[] lire(Reponse reponse, long echeance, URI uri) {
        InputStream corps = reponse.corps();
        if (corps == null) {
            return new byte[0];
        }
        // Un corps transmis en flux qui cesse d'arriver bloquerait la lecture : le flux est fermé à l'échéance, ce
        // qui interrompt la lecture en cours. La minuterie, au millième de seconde, peut fermer le flux un peu avant
        // l'instant d'échéance : la coupure est marquée avant la fermeture, et une lecture interrompue par elle est un
        // délai dépassé.
        AtomicBoolean coupeeALEcheance = new AtomicBoolean();
        ScheduledFuture<?> coupure = minuterie.programmer(() -> {
            coupeeALEcheance.set(true);
            fermer(corps);
        }, Duration.ofNanos(echeance - System.nanoTime()));
        try (InputStream brut = corps;
                InputStream flux = DecodageContenu.decoder(brut, reponse.codage(), uri.getHost())) {
            return lireBorne(flux, brut.available(), echeance, uri);
        } catch (HttpTimeoutException erreur) {
            throw new RecuperationRefusee(Motif.DELAI_DEPASSE, "Délai dépassé pour " + uri.getHost() + ".", erreur);
        } catch (ZipException erreur) {
            throw new RecuperationRefusee(Motif.REPONSE_HTTP, "Contenu gzip illisible de " + uri.getHost() + ".", erreur);
        } catch (IOException erreur) {
            if (coupeeALEcheance.get() || System.nanoTime() - echeance >= 0) {
                throw new RecuperationRefusee(Motif.DELAI_DEPASSE, "Délai dépassé pour " + uri.getHost() + ".", erreur);
            }
            throw new RecuperationRefusee(Motif.ERREUR_RESEAU, "Lecture interrompue pour " + uri.getHost() + ".", erreur);
        } finally {
            coupure.cancel(false);
        }
    }

    /**
     * Copie le flux en mémoire, dans un tableau dimensionné sur la taille annoncée par la source du flux : un corps
     * non codé n'est copié qu'une fois. Refuse un contenu au-delà de la taille maximale ou lu après l'échéance.
     *
     * @param tailleAnnoncee octets que la source du flux dit pouvoir rendre sans attendre ; indice de dimensionnement
     */
    private byte[] lireBorne(InputStream flux, int tailleAnnoncee, long echeance, URI uri) throws IOException {
        int capaciteMax = (int) Math.min(TABLEAU_MAX_OCTETS, tailleMax + 1);
        byte[] octets = new byte[Math.min(Math.max(tailleAnnoncee, TAMPON_OCTETS), capaciteMax)];
        int longueur = 0;
        while (true) {
            if (longueur == octets.length) {
                int suivant = flux.read();
                if (suivant == -1) {
                    return octets;
                }
                octets = agrandir(octets, capaciteMax, uri);
                octets[longueur++] = (byte) suivant;
            } else {
                int octetsLus = flux.read(octets, longueur, octets.length - longueur);
                if (octetsLus == -1) {
                    return Arrays.copyOf(octets, longueur);
                }
                longueur += octetsLus;
            }
            verifier(longueur, echeance, uri);
        }
    }

    /** Tableau de capacité doublée, au plus {@code capaciteMax} ; refus si le contenu atteint cette capacité. */
    private byte[] agrandir(byte[] octets, int capaciteMax, URI uri) {
        if (octets.length >= capaciteMax) {
            throw contenuTropVolumineux(uri);
        }
        return Arrays.copyOf(octets, (int) Math.min(capaciteMax, 2L * octets.length));
    }

    private void verifier(int longueur, long echeance, URI uri) {
        if (longueur > tailleMax) {
            throw contenuTropVolumineux(uri);
        }
        if (System.nanoTime() - echeance > 0) {
            throw new RecuperationRefusee(Motif.DELAI_DEPASSE, "Délai dépassé pour " + uri.getHost() + ".");
        }
    }

    private RecuperationRefusee contenuTropVolumineux(URI uri) {
        return new RecuperationRefusee(Motif.CONTENU_TROP_VOLUMINEUX,
                "Contenu de " + uri.getHost() + " supérieur à " + tailleMax + " octets.");
    }

    private static void fermer(InputStream corps) {
        if (corps != null) {
            try {
                corps.close();
            } catch (IOException erreur) {
                LOG.debugf(erreur, "veille web : fermeture d'un corps de réponse abandonné en échec");
            }
        }
    }
}
