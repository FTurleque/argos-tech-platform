package io.argos.inventory;

/**
 * Document refusé pour un plafond de lecture dépassé (INV-17) : trop de composants ou imbrication trop profonde. Le
 * refus porte sur l'import entier, inventaire en place conservé ; le motif cite le plafond.
 */
public class PlafondDepasse extends InvalidDocumentException {

    private static final long serialVersionUID = 1L;

    public PlafondDepasse(String motif) {
        super(motif);
    }

    public PlafondDepasse(String motif, Throwable cause) {
        super(motif, cause);
    }
}
