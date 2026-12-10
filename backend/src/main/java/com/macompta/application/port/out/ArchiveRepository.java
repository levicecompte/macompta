package com.macompta.application.port.out;

import com.macompta.domain.model.ArchiveLegale;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port sortant : archives légales des exercices clôturés. */
public interface ArchiveRepository {

    void enregistrer(UUID dossierId, ArchiveLegale archive, byte[] contenu);

    List<ArchiveLegale> toutes(UUID dossierId);

    Optional<ArchiveLegale> parId(UUID dossierId, UUID archiveId);

    Optional<byte[]> contenu(UUID dossierId, UUID archiveId);
}
