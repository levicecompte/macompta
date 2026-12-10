package com.macompta.infrastructure.adapter.in.web;

import com.macompta.domain.exception.CompteDejaExistantException;
import com.macompta.domain.exception.DomainException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Map;
import java.util.Objects;

/**
 * Traduit les erreurs en réponses RFC 7807 (application/problem+json) :
 * 400 requête mal formée, 409 conflit, 422 règle métier non respectée.
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(CompteDejaExistantException.class)
    ProblemDetail compteDejaExistant(CompteDejaExistantException e) {
        return probleme(HttpStatus.CONFLICT, "Compte déjà existant", e.getMessage());
    }

    @ExceptionHandler(DomainException.class)
    ProblemDetail regleMetier(DomainException e) {
        return probleme(HttpStatus.UNPROCESSABLE_CONTENT, "Règle métier non respectée", e.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail probleme = probleme(HttpStatus.BAD_REQUEST, "Requête invalide", "Un ou plusieurs champs sont invalides");
        probleme.setProperty("erreurs", ex.getBindingResult().getFieldErrors().stream()
                .map(erreur -> Map.of(
                        "champ", erreur.getField(),
                        "message", Objects.requireNonNullElse(erreur.getDefaultMessage(), "valeur invalide")))
                .toList());
        return handleExceptionInternal(ex, probleme, headers, status, request);
    }

    private static ProblemDetail probleme(HttpStatus statut, String titre, String detail) {
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(statut, detail);
        probleme.setTitle(titre);
        return probleme;
    }
}
