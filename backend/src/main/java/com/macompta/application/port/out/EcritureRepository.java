package com.macompta.application.port.out;

import com.macompta.domain.model.Ecriture;

import java.util.List;

/** Port sortant : stockage des écritures comptables. */
public interface EcritureRepository {

    Ecriture enregistrer(Ecriture ecriture);

    /** Les plus récentes d'abord (date d'écriture, puis ordre de saisie). */
    List<Ecriture> toutesRecentesDabord();
}
