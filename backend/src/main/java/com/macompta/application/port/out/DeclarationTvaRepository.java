package com.macompta.application.port.out;

import com.macompta.domain.model.DeclarationTva;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port sortant : déclarations de TVA. */
public interface DeclarationTvaRepository {

    void enregistrer(UUID dossierId, DeclarationTva declaration);

    void rattacherEcriture(UUID dossierId, UUID declarationId, UUID ecritureId);

    void supprimer(UUID dossierId, UUID declarationId);

    Optional<DeclarationTva> parId(UUID dossierId, UUID declarationId);

    /** Les plus récentes d'abord. */
    List<DeclarationTva> toutes(UUID dossierId);
}
