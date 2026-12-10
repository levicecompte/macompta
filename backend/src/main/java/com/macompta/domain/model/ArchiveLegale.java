package com.macompta.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Archive légale d'un exercice clôturé (LEG-01) : fichier des écritures et son empreinte SHA-256. */
public record ArchiveLegale(UUID id, UUID exerciceId, String nom, String empreinte, long taille, Instant creeLe) {
}
