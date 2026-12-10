package com.macompta.domain.exception;

import com.macompta.domain.model.NumeroCompte;

public class CompteDejaExistantException extends DomainException {

    public CompteDejaExistantException(NumeroCompte numero) {
        super("Le compte " + numero + " existe déjà");
    }
}
