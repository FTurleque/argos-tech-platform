package io.argos.catalog.sujet;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.catalog.FicheInvalideException;
import io.argos.catalog.LectureCatalogue;

/**
 * Source éditoriale du catalogue de sujets (SUJ-12, ADR-0050) : flux RSS ou Atom officiel d'un sujet, publié par
 * l'exploitant dans {@value #RESSOURCE} et désigné par le critère {@code sourcesEditoriales} d'une fiche.
 *
 * <p>Le serveur en fait une source web de portée {@code CATALOGUE}, collectée comme les autres sources web : son contenu
 * reste une donnée externe non fiable (WEB-04). Seule une source dont la licence permet de reprendre le titre, le lien
 * et un court extrait est active ; une source déclarée inactive n'est ni tenue en base ni collectée, même désignée par
 * une fiche (question Q-2 de {@code suivre-des-sujets}).
 *
 * @param identifiant identifiant stable de la source, en minuscules et tirets
 * @param libelle     nom cité avec chaque actualité : éditeur et licence du contenu (attribution)
 * @param adresse     adresse {@code https} du flux
 * @param active      vrai si la source est collectée ; faux tant que sa licence attend la décision du porteur
 */
public record SourceEditoriale(String identifiant, String libelle, String adresse, boolean active) {

    /** Ressource du classpath qui déclare les sources éditoriales. */
    public static final String RESSOURCE = "catalog/sources-editoriales.json";

    /** Sources lues dans la ressource ; {@link FicheInvalideException} si son contenu est {@code null}. */
    static List<SourceEditoriale> verifierLecture(SourceEditoriale[] lues) {
        if (lues == null) {
            throw new FicheInvalideException(List.of(RESSOURCE + " : ressource vide"));
        }
        return LectureCatalogue.copie(Arrays.asList(lues));
    }

    /** Sources déclarées ; {@link FicheInvalideException} si la ressource est absente ou illisible. */
    static List<SourceEditoriale> lire(ObjectMapper mapper) {
        ObjectMapper strict = mapper.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        try {
            return verifierLecture(LectureCatalogue.ressource(strict, RESSOURCE, SourceEditoriale[].class));
        } catch (FileNotFoundException absente) {
            throw new FicheInvalideException(List.of(RESSOURCE + " : ressource absente"), absente);
        } catch (IOException erreur) {
            throw new FicheInvalideException(List.of(RESSOURCE + " : lecture impossible : " + erreur.getMessage()),
                    erreur);
        }
    }
}
