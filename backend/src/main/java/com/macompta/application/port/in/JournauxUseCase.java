package com.macompta.application.port.in;

import com.macompta.domain.model.Journal;
import com.macompta.domain.model.ModePaiement;

import java.util.List;
import java.util.UUID;

/** Port entrant : journaux et modes de paiement (CPT-10, CPT-12). */
public interface JournauxUseCase {

    List<Journal> lister(UUID dossierId);

    /** Crée le journal ou modifie celui de même code. */
    Journal enregistrer(UUID dossierId, Journal journal);

    void supprimer(UUID dossierId, String code);

    /** Prochain n° de pièce proposé, sans le réserver (null si le journal ne numérote pas). */
    String prochainePiece(UUID dossierId, String code);

    List<ModePaiement> modes(UUID dossierId);

    ModePaiement enregistrerMode(UUID dossierId, ModePaiement mode);

    void supprimerMode(UUID dossierId, String code);
}
