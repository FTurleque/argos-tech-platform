package io.argos.ingestion;

import java.time.Duration;

/** Source factice des tests du socle commun : un motif par nature, son erreur et son état. */
final class SourceFactice {

    /** Motifs factices, un ou plusieurs par nature. */
    enum Motif implements MotifSource {
        NON_CONFIGUREE(NatureEchec.LOCAL),
        INTROUVABLE(NatureEchec.ABSENCE),
        DELAI(NatureEchec.ECHEC),
        INJOIGNABLE(NatureEchec.ECHEC),
        REPONSE_INVALIDE(NatureEchec.ECHEC),
        REPONSE_TROP_VOLUMINEUSE(NatureEchec.ECHEC);

        private final NatureEchec nature;

        Motif(NatureEchec nature) {
            this.nature = nature;
        }

        @Override
        public NatureEchec nature() {
            return nature;
        }
    }

    /** Erreur de la source factice. */
    static final class Erreur extends ErreurSource {

        private static final long serialVersionUID = 1L;

        private final Motif motif;

        Erreur(Motif motif, String message, Throwable cause, Duration reessayerApres) {
            super(message, cause, reessayerApres);
            this.motif = motif;
        }

        @Override
        public Motif motif() {
            return motif;
        }
    }

    /** État de la source factice. */
    static final class Etat extends EtatSource<Motif> {

        Etat() {
            super(Motif.class);
        }
    }

    private SourceFactice() {
    }

    /** Traduction des défaillances d'un appel borné en motifs factices. */
    static Erreur traduire(AppelBorne.Defaillance defaillance, String message, Throwable cause) {
        Motif motif = switch (defaillance) {
            case TROP_VOLUMINEUSE -> Motif.REPONSE_TROP_VOLUMINEUSE;
            case DELAI -> Motif.DELAI;
            case INJOIGNABLE, INTERROMPU -> Motif.INJOIGNABLE;
            case ILLISIBLE -> Motif.REPONSE_INVALIDE;
        };
        return new Erreur(motif, message, cause, null);
    }
}
