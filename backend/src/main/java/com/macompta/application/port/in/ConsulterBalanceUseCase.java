package com.macompta.application.port.in;

import com.macompta.domain.model.Balance;

/** Port entrant : obtenir la balance générale des comptes. */
public interface ConsulterBalanceUseCase {

    Balance consulter();
}
