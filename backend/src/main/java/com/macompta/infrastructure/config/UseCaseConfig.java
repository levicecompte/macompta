package com.macompta.infrastructure.config;

import com.macompta.application.port.out.BalanceReader;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.service.BalanceService;
import com.macompta.application.service.CompteService;
import com.macompta.application.service.EcritureService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Point de câblage de l'hexagone : les services applicatifs restent des classes Java
 * pures (aucune annotation Spring), instanciées ici avec les adaptateurs sortants.
 */
@Configuration(proxyBeanMethods = false)
class UseCaseConfig {

    @Bean
    CompteService compteService(CompteRepository comptes) {
        return new CompteService(comptes);
    }

    @Bean
    EcritureService ecritureService(EcritureRepository ecritures, CompteRepository comptes) {
        return new EcritureService(ecritures, comptes);
    }

    @Bean
    BalanceService balanceService(BalanceReader balanceReader) {
        return new BalanceService(balanceReader);
    }
}
