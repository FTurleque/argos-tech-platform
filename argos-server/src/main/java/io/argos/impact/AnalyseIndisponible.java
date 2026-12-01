package io.argos.impact;

/**
 * L'analyse complémentaire ne peut pas être produite, le fournisseur étant indisponible : erreur prévue, qui ne change
 * pas les impacts enregistrés (COR-05).
 */
public class AnalyseIndisponible extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AnalyseIndisponible(String message) {
        super(message);
    }
}
