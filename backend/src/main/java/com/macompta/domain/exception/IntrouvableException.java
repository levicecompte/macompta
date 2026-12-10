package com.macompta.domain.exception;

/** L'objet demandé (dossier, compte, écriture...) n'existe pas. */
public class IntrouvableException extends DomainException {

    public IntrouvableException(String message) {
        super(message);
    }
}
