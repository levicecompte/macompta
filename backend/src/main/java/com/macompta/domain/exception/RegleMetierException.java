package com.macompta.domain.exception;

/** Une donnée viole un invariant du domaine (format, montant, libellé...). */
public class RegleMetierException extends DomainException {

    public RegleMetierException(String message) {
        super(message);
    }
}
