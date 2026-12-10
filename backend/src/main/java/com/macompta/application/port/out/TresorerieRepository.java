package com.macompta.application.port.out;

import com.macompta.domain.model.PrevisionTresorerie;

import java.util.List;
import java.util.UUID;

/** Port sortant : prévisions de trésorerie saisies à la main. */
public interface TresorerieRepository {

    void enregistrer(UUID dossierId, PrevisionTresorerie prevision);

    void supprimer(UUID dossierId, UUID previsionId);

    void supprimerToutes(UUID dossierId);

    List<PrevisionTresorerie> toutes(UUID dossierId);
}
