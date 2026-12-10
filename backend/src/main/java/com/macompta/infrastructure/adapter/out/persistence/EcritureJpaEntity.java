package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.domain.model.Journal;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "ecriture")
class EcritureJpaEntity extends NouvelleEntite {

    @Id
    private UUID id;

    @Column(name = "date_ecriture", nullable = false)
    private LocalDate dateEcriture;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 2)
    private Journal journal;

    @Column(nullable = false)
    private String libelle;

    /** Rempli par PostgreSQL (DEFAULT now()), sert à départager deux écritures du même jour. */
    @Column(name = "cree_le", insertable = false, updatable = false)
    private Instant creeLe;

    @OneToMany(mappedBy = "ecriture", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("rang")
    private List<LigneEcritureJpaEntity> lignes = new ArrayList<>();

    protected EcritureJpaEntity() {
    }

    EcritureJpaEntity(UUID id, LocalDate dateEcriture, Journal journal, String libelle) {
        this.id = id;
        this.dateEcriture = dateEcriture;
        this.journal = journal;
        this.libelle = libelle;
    }

    void ajouterLigne(LigneEcritureJpaEntity ligne) {
        ligne.rattacherA(this);
        lignes.add(ligne);
    }

    @Override
    public UUID getId() {
        return id;
    }

    LocalDate getDateEcriture() {
        return dateEcriture;
    }

    Journal getJournal() {
        return journal;
    }

    String getLibelle() {
        return libelle;
    }

    List<LigneEcritureJpaEntity> getLignes() {
        return lignes;
    }
}
