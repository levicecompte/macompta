package com.macompta.application.port.out;

import com.macompta.domain.model.CodeAnalytique;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Port sortant : codes analytiques et budgets par exercice (ANA-01, ANA-04). */
public interface AnalytiqueRepository {

    /** Crée le code ou remplace celui de même code. */
    void enregistrer(UUID dossierId, CodeAnalytique code);

    void supprimer(UUID dossierId, String code);

    List<CodeAnalytique> tous(UUID dossierId);

    boolean existe(UUID dossierId, String code);

    boolean estUtilise(UUID dossierId, String code);

    /** Budgets d'un exercice, par code. */
    Map<String, BigDecimal> budgets(UUID dossierId, UUID exerciceId);

    /** Fixe le budget ; un montant nul le retire. */
    void definirBudget(UUID dossierId, UUID exerciceId, String code, BigDecimal montant);
}
