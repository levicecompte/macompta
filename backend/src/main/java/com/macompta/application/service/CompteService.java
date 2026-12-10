package com.macompta.application.service;

import com.macompta.application.port.in.ListerComptesUseCase;
import com.macompta.application.port.in.OuvrirCompteUseCase;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.domain.exception.CompteDejaExistantException;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.NumeroCompte;

import java.util.List;
import java.util.Objects;

public class CompteService implements OuvrirCompteUseCase, ListerComptesUseCase {

    private final CompteRepository comptes;

    public CompteService(CompteRepository comptes) {
        this.comptes = Objects.requireNonNull(comptes);
    }

    @Override
    public Compte ouvrir(Commande commande) {
        NumeroCompte numero = new NumeroCompte(commande.numero());
        if (comptes.existe(numero)) {
            throw new CompteDejaExistantException(numero);
        }
        return comptes.enregistrer(Compte.ouvrir(numero, commande.libelle()));
    }

    @Override
    public List<Compte> lister() {
        return comptes.tousParNumero();
    }
}
