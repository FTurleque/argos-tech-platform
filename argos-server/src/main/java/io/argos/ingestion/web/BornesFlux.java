package io.argos.ingestion.web;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.xml.XMLConstants;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import com.rometools.rome.io.XmlReader;
import com.rometools.rome.io.impl.XmlFixerReader;

import io.argos.ingestion.web.RecuperationRefusee.Motif;

/**
 * Vérifie sans construire son arbre qu'un flux tient dans ses bornes (R-19) : son nombre d'éléments ({@code item} de
 * RSS, {@code entry} d'Atom) et l'imbrication de son balisage. ROME charge le document entier avant de rendre le
 * premier élément : un flux de 8 Mio d'éléments vides demande plus de tas que le serveur n'en a, et le temps de
 * construction d'un arbre croît plus vite que sa profondeur. La lecture s'arrête à la première borne dépassée.
 *
 * <p>Le contenu est lu comme ROME le lit ({@code XmlReader} pour le codage, {@code XmlFixerReader} pour le texte avant
 * le prologue et les entités HTML, DOCTYPE refusé) : un document que cette lecture ne sait pas faire est refusé.
 */
final class BornesFlux {

    private BornesFlux() {
    }

    /**
     * @param elementsMax   nombre d'éléments {@code item} ou {@code entry} admis
     * @param profondeurMax niveaux d'imbrication admis, la racine étant au niveau 1
     * @throws RecuperationRefusee {@code FLUX_TROP_LONG} au-delà de {@code elementsMax} éléments,
     *                             {@code FLUX_TROP_PROFOND} au-delà de {@code profondeurMax} niveaux,
     *                             {@code FLUX_INVALIDE} pour un document illisible
     */
    static void exiger(byte[] contenu, int elementsMax, int profondeurMax) {
        try (XmlReader lecteur = new XmlReader(new ByteArrayInputStream(contenu))) {
            analyseur().parse(new InputSource(new XmlFixerReader(lecteur)), new Mesure(elementsMax, profondeurMax));
        } catch (BorneDepassee depassement) {
            throw new RecuperationRefusee(depassement.motif, depassement.getMessage(), depassement);
        } catch (SAXException | IOException | IllegalArgumentException erreur) {
            throw LecteurFlux.fluxInvalide(erreur);
        }
    }

    /** Analyseur SAX sans DOCTYPE, donc sans entité interne ni externe. */
    private static SAXParser analyseur() {
        SAXParserFactory fabrique = SAXParserFactory.newInstance();
        fabrique.setNamespaceAware(true);
        try {
            fabrique.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            fabrique.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return fabrique.newSAXParser();
        } catch (ParserConfigurationException | SAXException erreur) {
            throw new IllegalStateException("analyseur XML du JDK indisponible", erreur);
        }
    }

    /** Arrêt de l'analyse à la première borne dépassée. */
    private static final class BorneDepassee extends SAXException {

        private static final long serialVersionUID = 1L;

        private final Motif motif;

        BorneDepassee(Motif motif, String detail) {
            super(detail);
            this.motif = motif;
        }
    }

    private static final class Mesure extends DefaultHandler {

        private final int elementsMax;
        private final int profondeurMax;
        private int elements;
        private int profondeur;

        Mesure(int elementsMax, int profondeurMax) {
            this.elementsMax = elementsMax;
            this.profondeurMax = profondeurMax;
        }

        @Override
        public void startElement(String espaceDeNoms, String nomLocal, String nomQualifie, Attributes attributs)
                throws SAXException {
            if (++profondeur > profondeurMax) {
                throw new BorneDepassee(Motif.FLUX_TROP_PROFOND, "Flux imbriqué sur plus de " + profondeurMax + " niveaux.");
            }
            if (("item".equals(nomLocal) || "entry".equals(nomLocal)) && ++elements > elementsMax) {
                throw new BorneDepassee(Motif.FLUX_TROP_LONG, "Flux de plus de " + elementsMax + " éléments.");
            }
        }

        @Override
        public void endElement(String espaceDeNoms, String nomLocal, String nomQualifie) {
            profondeur--;
        }
    }
}
