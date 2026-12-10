package com.macompta.domain.exception;

/**
 * Racine des erreurs métier. Le domaine ne connaît ni HTTP ni base de données :
 * c'est l'adaptateur entrant qui traduit ces exceptions en réponses.
 */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }
}
