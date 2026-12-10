package com.macompta.infrastructure.adapter.out.persistence;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.util.UUID;

/**
 * Les identifiants sont générés par le domaine (UUID) : sans cette aide, Spring Data
 * prendrait chaque nouvelle entité pour une entité existante et ferait un SELECT + merge.
 */
@MappedSuperclass
abstract class NouvelleEntite implements Persistable<UUID> {

    @Transient
    private boolean nouvelle = true;

    @Override
    public boolean isNew() {
        return nouvelle;
    }

    @PostPersist
    @PostLoad
    void marquerPersistee() {
        nouvelle = false;
    }
}
