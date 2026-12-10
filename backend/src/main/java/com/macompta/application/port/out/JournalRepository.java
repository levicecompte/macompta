package com.macompta.application.port.out;

import com.macompta.domain.model.Journal;
import com.macompta.domain.model.ModePaiement;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port sortant : journaux et modes de paiement d'un dossier. */
public interface JournalRepository {

    /** Crée le journal ou remplace celui de même code. */
    void enregistrer(UUID dossierId, Journal journal);

    void supprimer(UUID dossierId, String code);

    Optional<Journal> parCode(UUID dossierId, String code);

    List<Journal> tous(UUID dossierId);

    boolean estUtilise(UUID dossierId, String code);

    /** Réserve le numéro de pièce courant du journal et incrémente son compteur. */
    long reserverPiece(UUID dossierId, String code);

    void enregistrerMode(UUID dossierId, ModePaiement mode);

    void supprimerMode(UUID dossierId, String code);

    List<ModePaiement> modes(UUID dossierId);
}
