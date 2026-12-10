package io.argos.catalog.territoire;

/**
 * Territoire de France d'un baromètre (EMP-03) : la France entière ({@code FR}), une région ({@code REG-<code>}) ou un
 * département ({@code DEP-<code>}).
 *
 * @param code    code de territoire d'Argos, tel qu'il figure dans un filtre d'abonnement
 * @param libelle nom affichable
 * @param type    niveau du territoire
 * @param region  code de la région d'un département ; {@code null} pour la France et une région
 */
public record Territoire(String code, String libelle, Type type, String region) {

    /** Code de la France entière. */
    public static final String FRANCE = "FR";

    /** Niveau d'un territoire. */
    public enum Type { FRANCE, REGION, DEPARTEMENT }
}
