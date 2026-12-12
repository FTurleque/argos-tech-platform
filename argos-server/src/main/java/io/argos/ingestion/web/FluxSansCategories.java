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
 * Construit un flux ROME sans ses éléments {@code category} (R-19). ROME range les catégories RSS
 * dans un ensemble : des noms de même {@code hashCode}, que l'auteur du flux choisit, rendent ce rangement
 * quadratique. Chaque élément {@code category} est retiré avec son contenu, quel que soit son espace de noms, avant
 * d'entrer dans l'arbre.
 *
 * <p>La première catégorie que déclare le flux lui-même ({@code channel/category} de RSS, {@code feed/category@term}
 * d'Atom) est relevée au passage (WEB-11), sous {@value #CATEGORIE_MAX} caractères : une seule valeur est gardée, jamais un
 * ensemble, et une valeur plus longue vaut l'absence de catégorie. Une catégorie d'un autre espace de noms que le flux
 * (podcasts) n'est pas relevée.
 *
 * <p>Les réglages de lecture sont ceux de ROME : DOCTYPE refusé, texte avant le prologue et entités HTML admis.
 */
final class FluxSansCategories {

    /** Longueur au-delà de laquelle la catégorie du flux n'est pas relevée, blancs de mise en forme compris. */
    static final int CATEGORIE_MAX = 200;

    private FluxSansCategories() {
    }

    /** Flux construit et catégorie qu'il déclare, telle qu'écrite par son auteur, ou nulle. */
    record Construction(SyndFeed flux, String categorie) {
    }

    static Construction construire(Reader contenu) throws FeedException {
        Filtre filtre = new Filtre();
        WireFeedInput entree = new WireFeedInput() {
            @Override
            protected SAXBuilder createSAXBuilder() {
                SAXBuilder constructeur = super.createSAXBuilder();
                constructeur.setXMLFilter(filtre);
                return constructeur;
            }
        };
        SyndFeed flux = new SyndFeedImpl(entree.build(contenu));
        return new Construction(flux, filtre.releve.categorie());
    }

    /** Déclaration d'espace de noms, annoncée par l'analyseur avant l'élément qui la porte. */
    private record Declaration(String prefixe, String adresse) {
    }

    /**
     * Relevé de la première catégorie du flux : suit l'ouverture et la fermeture des éléments conservés pour savoir si une
     * catégorie est déclarée par le flux ou par l'un de ses éléments.
     */
    private static final class Releve {

        private static final int NIVEAU_RACINE = 1;
        private static final int NIVEAU_CANAL = 2;

        private int profondeur;
        /** Niveau de l'élément ouvert qui porte les catégories du flux ({@code feed} ou {@code channel}), zéro sinon. */
        private int niveauDuFlux;
        private String espaceDuFlux;
        private boolean atom;
        private boolean rencontree;
        private boolean texteAttendu;
        private StringBuilder texte;

        void ouvrir(String espaceDeNoms, String nomLocal) {
            profondeur++;
            if (profondeur == NIVEAU_RACINE) {
                atom = "feed".equals(nomLocal);
            }
            if (atom ? profondeur == NIVEAU_RACINE : profondeur == NIVEAU_CANAL && "channel".equals(nomLocal)) {
                niveauDuFlux = profondeur;
                espaceDuFlux = espaceDeNoms;
            }
        }

        void fermer() {
            if (profondeur == niveauDuFlux) {
                niveauDuFlux = 0;
            }
            profondeur--;
        }

        void ouvrirCategorie(String espaceDeNoms, Attributes attributs) {
            if (rencontree || niveauDuFlux == 0 || profondeur != niveauDuFlux || !espaceDeNoms.equals(espaceDuFlux)) {
                return;
            }
            rencontree = true;
            texte = new StringBuilder();
            if (atom) {
                String terme = attributs.getValue("term");
                ajouter(terme == null ? "" : terme);
            } else {
                texteAttendu = true;
            }
        }

        void lire(char[] caracteres, int debut, int longueur) {
            if (texteAttendu && texte != null) {
                if (longueur > CATEGORIE_MAX) {
                    texte = null;
                } else {
                    ajouter(new String(caracteres, debut, longueur));
                }
            }
        }

        void fermerCategorie() {
            texteAttendu = false;
        }

        private void ajouter(String morceau) {
            if (texte.length() + morceau.length() > CATEGORIE_MAX) {
                texte = null;
            } else {
                texte.append(morceau);
            }
        }

        String categorie() {
            return texte == null ? null : texte.toString();
        }
    }

    /**
     * Ne transmet ni les éléments {@code category}, ni ce qu'ils contiennent, ni leurs déclarations d'espaces de noms :
     * transmises, celles-ci seraient posées sur l'élément suivant, où elles s'accumuleraient et pourraient se
     * contredire.
     */
    private static final class Filtre extends XMLFilterImpl {

        /** Niveaux ouverts depuis la catégorie en cours, zéro hors de toute catégorie. */
        private int niveauxEcartes;
        private final Releve releve = new Releve();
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
                if (niveauxEcartes == 0) {
                    releve.ouvrirCategorie(espaceDeNoms, attributs);
                }
                niveauxEcartes++;
            } else {
                releve.ouvrir(espaceDeNoms, nomLocal);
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
                if (niveauxEcartes == 0) {
                    releve.fermerCategorie();
                }
            } else {
                releve.fermer();
                super.endElement(espaceDeNoms, nomLocal, nomQualifie);
            }
        }

        @Override
        public void characters(char[] texte, int debut, int longueur) throws SAXException {
            if (niveauxEcartes == 0) {
                super.characters(texte, debut, longueur);
            } else if (niveauxEcartes == 1) {
                releve.lire(texte, debut, longueur);
            }
        }
    }
}
