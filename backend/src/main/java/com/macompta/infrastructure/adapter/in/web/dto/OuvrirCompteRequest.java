package com.macompta.infrastructure.adapter.in.web.dto;

import com.macompta.application.port.in.OuvrirCompteUseCase;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OuvrirCompteRequest(
        @NotBlank(message = "Le numéro de compte est obligatoire")
        String numero,
        @NotBlank(message = "Le libellé est obligatoire")
        @Size(max = 255, message = "255 caractères au maximum")
        String libelle) {

    public OuvrirCompteUseCase.Commande versCommande() {
        return new OuvrirCompteUseCase.Commande(numero, libelle);
    }
}
