package com.macompta.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "compte")
class CompteJpaEntity extends NouvelleEntite {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 8)
    private String numero;

    @Column(nullable = false)
    private String libelle;

    protected CompteJpaEntity() {
    }

    CompteJpaEntity(UUID id, String numero, String libelle) {
        this.id = id;
        this.numero = numero;
        this.libelle = libelle;
    }

    @Override
    public UUID getId() {
        return id;
    }

    String getNumero() {
        return numero;
    }

    String getLibelle() {
        return libelle;
    }
}
