package com.macompta.application.port.in;

import com.macompta.domain.model.Compte;

import java.util.List;

/** Port entrant : consulter le plan comptable, trié par numéro. */
public interface ListerComptesUseCase {

    List<Compte> lister();
}
