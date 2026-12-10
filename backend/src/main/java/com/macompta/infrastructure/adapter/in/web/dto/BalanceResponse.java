package com.macompta.infrastructure.adapter.in.web.dto;

import com.macompta.domain.model.Balance;

import java.math.BigDecimal;
import java.util.List;

public record BalanceResponse(List<Ligne> lignes, BigDecimal totalDebit, BigDecimal totalCredit, boolean equilibree) {

    public record Ligne(String compte, String libelle, BigDecimal totalDebit, BigDecimal totalCredit, BigDecimal solde) {
    }

    public static BalanceResponse depuis(Balance balance) {
        return new BalanceResponse(
                balance.lignes().stream()
                        .map(l -> new Ligne(l.compte().valeur(), l.libelle(), l.totalDebit(), l.totalCredit(), l.solde()))
                        .toList(),
                balance.totalDebit(),
                balance.totalCredit(),
                balance.estEquilibree());
    }
}
