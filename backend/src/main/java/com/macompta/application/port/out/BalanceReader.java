package com.macompta.application.port.out;

import com.macompta.domain.model.Balance;

/**
 * Port sortant en lecture : l'agrégation est déléguée au stockage
 * (un GROUP BY SQL plutôt que charger toutes les écritures en mémoire).
 */
public interface BalanceReader {

    Balance calculer();
}
