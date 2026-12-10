package com.macompta.application.port.in;

import com.macompta.domain.model.Compte;

/** Port entrant : ajouter un compte au plan comptable. */
public interface OuvrirCompteUseCase {

    Compte ouvrir(Commande commande);

    record Commande(String numero, String libelle) {
    }
}
