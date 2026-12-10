package com.macompta.infrastructure.adapter.in.web;

import com.macompta.application.port.in.ListerEcrituresUseCase;
import com.macompta.application.port.in.SaisirEcritureUseCase;
import com.macompta.infrastructure.adapter.in.web.dto.EcritureResponse;
import com.macompta.infrastructure.adapter.in.web.dto.SaisirEcritureRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/ecritures")
class EcritureController {

    private final SaisirEcritureUseCase saisirEcriture;
    private final ListerEcrituresUseCase listerEcritures;

    EcritureController(SaisirEcritureUseCase saisirEcriture, ListerEcrituresUseCase listerEcritures) {
        this.saisirEcriture = saisirEcriture;
        this.listerEcritures = listerEcritures;
    }

    @GetMapping
    List<EcritureResponse> lister() {
        return listerEcritures.lister().stream().map(EcritureResponse::depuis).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    EcritureResponse saisir(@Valid @RequestBody SaisirEcritureRequest requete) {
        return EcritureResponse.depuis(saisirEcriture.saisir(requete.versCommande()));
    }
}
