package com.macompta.application.service;

import com.macompta.application.port.in.ConsulterBalanceUseCase;
import com.macompta.application.port.out.BalanceReader;
import com.macompta.domain.model.Balance;

import java.util.Objects;

public class BalanceService implements ConsulterBalanceUseCase {

    private final BalanceReader balanceReader;

    public BalanceService(BalanceReader balanceReader) {
        this.balanceReader = Objects.requireNonNull(balanceReader);
    }

    @Override
    public Balance consulter() {
        return balanceReader.calculer();
    }
}
