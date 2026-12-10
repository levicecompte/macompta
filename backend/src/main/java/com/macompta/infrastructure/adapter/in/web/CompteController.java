package com.macompta.infrastructure.adapter.in.web;

import com.macompta.application.port.in.ListerComptesUseCase;
import com.macompta.application.port.in.OuvrirCompteUseCase;
import com.macompta.infrastructure.adapter.in.web.dto.CompteResponse;
import com.macompta.infrastructure.adapter.in.web.dto.OuvrirCompteRequest;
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
@RequestMapping("/api/comptes")
class CompteController {

    private final OuvrirCompteUseCase ouvrirCompte;
    private final ListerComptesUseCase listerComptes;

    CompteController(OuvrirCompteUseCase ouvrirCompte, ListerComptesUseCase listerComptes) {
        this.ouvrirCompte = ouvrirCompte;
        this.listerComptes = listerComptes;
    }

    @GetMapping
    List<CompteResponse> lister() {
        return listerComptes.lister().stream().map(CompteResponse::depuis).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CompteResponse ouvrir(@Valid @RequestBody OuvrirCompteRequest requete) {
        return CompteResponse.depuis(ouvrirCompte.ouvrir(requete.versCommande()));
    }
}
