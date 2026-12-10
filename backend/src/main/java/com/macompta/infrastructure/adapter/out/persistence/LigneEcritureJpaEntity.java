package com.macompta.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "ligne_ecriture")
class LigneEcritureJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ecriture_id", nullable = false)
    private EcritureJpaEntity ecriture;

    @Column(nullable = false)
    private int rang;

    @Column(name = "compte_numero", nullable = false, length = 8)
    private String compteNumero;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal debit;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal credit;

    protected LigneEcritureJpaEntity() {
    }

    LigneEcritureJpaEntity(int rang, String compteNumero, BigDecimal debit, BigDecimal credit) {
        this.rang = rang;
        this.compteNumero = compteNumero;
        this.debit = debit;
        this.credit = credit;
    }

    void rattacherA(EcritureJpaEntity ecriture) {
        this.ecriture = ecriture;
    }

    String getCompteNumero() {
        return compteNumero;
    }

    BigDecimal getDebit() {
        return debit;
    }

    BigDecimal getCredit() {
        return credit;
    }
}
