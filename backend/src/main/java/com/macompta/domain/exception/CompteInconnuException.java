package com.macompta.domain.exception;

import com.macompta.domain.model.NumeroCompte;

import java.util.Collection;
import java.util.stream.Collectors;

public class CompteInconnuException extends DomainException {

    public CompteInconnuException(Collection<NumeroCompte> numeros) {
        super("Compte(s) inconnu(s) dans le plan comptable : "
                + numeros.stream().map(NumeroCompte::valeur).sorted().collect(Collectors.joining(", ")));
    }
}
