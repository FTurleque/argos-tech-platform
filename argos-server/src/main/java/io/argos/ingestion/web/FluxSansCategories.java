package io.argos.ingestion.web;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.XMLFilterImpl;

import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.feed.synd.SyndFeedImpl;
import com.rometools.rome.io.FeedException;
import com.rometools.rome.io.SAXBuilder;
import com.rometools.rome.io.WireFeedInput;

/**
 * Construit un flux ROME sans ses éléments {@code category}, qu'Argos ne lit pas (R-19). ROME range les catégories RSS
 * dans un ensemble : des noms de même {@code hashCode}, que l'auteur du flux choisit, rendent ce rangement
 * quadratique. Chaque élément {@code category} est retiré avec son contenu, quel que soit son espace de noms, avant
 * d'entrer dans l'arbre.
 *
 * <p>Les réglages de lecture sont ceux de ROME : DOCTYPE refusé, texte avant le prologue et entités HTML admis.
 */
final class FluxSansCategories {

    private FluxSansCategories() {
    }

    static SyndFeed construire(Reader contenu) throws FeedException {
        WireFeedInput entree = new WireFeedInput() {
            @Override
            protected SAXBuilder createSAXBuilder() {
                SAXBuilder constructeur = super.createSAXBuilder();
                constructeur.setXMLFilter(new Filtre());
                return constructeur;
            }
        };
        return new SyndFeedImpl(entree.build(contenu));
    }

    /** Déclaration d'espace de noms, annoncée par l'analyseur avant l'élément qui la porte. */
    private record Declaration(String prefixe, String adresse) {
    }

    /**
     * Ne transmet ni les éléments {@code category}, ni ce qu'ils contiennent, ni leurs déclarations d'espaces de noms :
     * transmises, celles-ci seraient posées sur l'élément suivant, où elles s'accumuleraient et pourraient se
     * contredire.
     */
    private static final class Filtre extends XMLFilterImpl {

        /** Niveaux ouverts depuis la catégorie en cours, zéro hors de toute catégorie. */
        private int niveauxEcartes;
        /** Déclarations de l'élément qui s'ouvre, transmises seulement s'il est conservé. */
        private final List<Declaration> enAttente = new ArrayList<>();

        @Override
        public void startPrefixMapping(String prefixe, String adresse) {
            enAttente.add(new Declaration(prefixe, adresse));
        }

        @Override
        public void startElement(String espaceDeNoms, String nomLocal, String nomQualifie, Attributes attributs)
                throws SAXException {
            if (niveauxEcartes > 0 || "category".equals(nomLocal)) {
                niveauxEcartes++;
            } else {
                for (Declaration declaration : enAttente) {
                    super.startPrefixMapping(declaration.prefixe(), declaration.adresse());
                }
                super.startElement(espaceDeNoms, nomLocal, nomQualifie, attributs);
            }
            enAttente.clear();
        }

        @Override
        public void endElement(String espaceDeNoms, String nomLocal, String nomQualifie) throws SAXException {
            if (niveauxEcartes > 0) {
                niveauxEcartes--;
            } else {
                super.endElement(espaceDeNoms, nomLocal, nomQualifie);
            }
        }

        @Override
        public void characters(char[] texte, int debut, int longueur) throws SAXException {
            if (niveauxEcartes == 0) {
                super.characters(texte, debut, longueur);
            }
        }
    }
}
