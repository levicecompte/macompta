package com.macompta.application.port.in;

import com.macompta.domain.model.Ecriture;

import java.util.List;

/** Port entrant : consulter les écritures, les plus récentes d'abord. */
public interface ListerEcrituresUseCase {

    List<Ecriture> lister();
}
