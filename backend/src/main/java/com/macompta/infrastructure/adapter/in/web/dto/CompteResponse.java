package com.macompta.infrastructure.adapter.in.web.dto;

import com.macompta.domain.model.Compte;

import java.util.UUID;

public record CompteResponse(UUID id, String numero, String libelle, int classe) {

    public static CompteResponse depuis(Compte compte) {
        return new CompteResponse(compte.id(), compte.numero().valeur(), compte.libelle(), compte.classe());
    }
}
