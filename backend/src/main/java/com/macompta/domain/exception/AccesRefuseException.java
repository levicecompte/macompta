package com.macompta.domain.exception;

/** Mot de passe du dossier absent ou incorrect (DOS-05). */
public class AccesRefuseException extends DomainException {

    public AccesRefuseException(String message) {
        super(message);
    }
}
