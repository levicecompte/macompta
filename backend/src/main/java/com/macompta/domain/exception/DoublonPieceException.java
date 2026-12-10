package com.macompta.domain.exception;

/**
 * N° de pièce déjà utilisé dans le journal (RG-11) : une alerte, que l'utilisateur peut
 * passer outre en confirmant.
 */
public class DoublonPieceException extends DomainException {

    public DoublonPieceException(String journal, String piece) {
        super("La pièce « " + piece + " » existe déjà dans le journal " + journal);
    }
}
