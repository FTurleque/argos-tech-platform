package io.argos.workspace.subscription;

import java.util.Arrays;
import java.util.Optional;

/**
 * Type d'un critère de veille, valeur fermée écrite telle quelle dans {@link SubscriptionRequest.Filter#type()}.
 * {@code SEVERITY} porte la gravité minimale d'une règle d'alerte immédiate (ALR-01) ; {@code SUJET} désigne un sujet du
 * catalogue (ABO-10), vérifié par {@link SujetsConnus} ; {@code ENTITE} désigne une entité par
 * {@code <source>:<identifiant>}, avec des options, dans un abonnement personnel seulement (ABO-11), vérifié par
 * {@link ControleEntites} ; {@code BAROMETRE} désigne un métier et un territoire de France par
 * {@code <code ROME>:<territoire>}, seul filtre d'un abonnement personnel (ABO-12), vérifié par {@link ControleBarometres}.
 */
public enum TypeCritere {
    TECHNOLOGY, PACKAGE, VENDOR, THEME, DOMAIN, SOURCE, PROJECT, SEVERITY, SUJET, ENTITE, BAROMETRE;

    /** Type de ce nom exact (majuscules) ; vide pour un nom inconnu. */
    public static Optional<TypeCritere> lire(String nom) {
        return Arrays.stream(values()).filter(type -> type.name().equals(nom)).findFirst();
    }
}
