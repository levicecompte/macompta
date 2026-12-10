package com.macompta.infrastructure.adapter.in.web;

import com.macompta.application.port.in.ConsulterBalanceUseCase;
import com.macompta.infrastructure.adapter.in.web.dto.BalanceResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/balance")
class BalanceController {

    private final ConsulterBalanceUseCase consulterBalance;

    BalanceController(ConsulterBalanceUseCase consulterBalance) {
        this.consulterBalance = consulterBalance;
    }

    @GetMapping
    BalanceResponse consulter() {
        return BalanceResponse.depuis(consulterBalance.consulter());
    }
}
