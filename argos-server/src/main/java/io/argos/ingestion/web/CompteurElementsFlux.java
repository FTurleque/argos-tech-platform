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
 * Compte les éléments d'un flux ({@code item} de RSS, {@code entry} d'Atom) sans construire son arbre (R-19) : ROME
 * charge le document entier avant de rendre le premier élément, et un flux de 8 Mio d'éléments vides demande plus de
 * tas que le serveur n'en a. La lecture s'arrête au premier élément de trop.
 *
 * <p>Le contenu est lu comme ROME le lit ({@code XmlReader} pour le codage, {@code XmlFixerReader} pour le texte avant
 * le prologue et les entités HTML, DOCTYPE refusé) : un document que ce compteur ne sait pas lire est refusé.
 */
final class CompteurElementsFlux {

    private CompteurElementsFlux() {
    }

    /**
     * @throws RecuperationRefusee {@code FLUX_TROP_LONG} au-delà de {@code maximum} éléments, {@code FLUX_INVALIDE}
     *                             pour un document illisible
     */
    static void exigerAuPlus(byte[] contenu, int maximum) {
        try (XmlReader lecteur = new XmlReader(new ByteArrayInputStream(contenu))) {
            analyseur().parse(new InputSource(new XmlFixerReader(lecteur)), new Comptage(maximum));
        } catch (TropDElements trop) {
            throw new RecuperationRefusee(Motif.FLUX_TROP_LONG, "Flux de plus de " + maximum + " éléments.", trop);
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

    /** Arrêt de l'analyse au premier élément de trop. */
    private static final class TropDElements extends SAXException {

        private static final long serialVersionUID = 1L;
    }

    private static final class Comptage extends DefaultHandler {

        private final int maximum;
        private int elements;

        Comptage(int maximum) {
            this.maximum = maximum;
        }

        @Override
        public void startElement(String espaceDeNoms, String nomLocal, String nomQualifie, Attributes attributs)
                throws SAXException {
            if (("item".equals(nomLocal) || "entry".equals(nomLocal)) && ++elements > maximum) {
                throw new TropDElements();
            }
        }
    }
}
