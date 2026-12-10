package com.macompta.application.service;

import com.macompta.application.port.in.SaisirEcritureUseCase.Commande;
import com.macompta.application.port.in.SaisirEcritureUseCase.Ligne;
import com.macompta.domain.exception.CompteInconnuException;
import com.macompta.domain.exception.EcritureDesequilibreeException;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.NumeroCompte;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EcritureServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 10);

    private final EnMemoire.Comptes comptes = new EnMemoire.Comptes();
    private final EnMemoire.Ecritures ecritures = new EnMemoire.Ecritures();
    private final EcritureService service = new EcritureService(ecritures, comptes);

    @BeforeEach
    void planComptable() {
        comptes.enregistrer(Compte.ouvrir(new NumeroCompte("512"), "Banque"));
        comptes.enregistrer(Compte.ouvrir(new NumeroCompte("706"), "Prestations de services"));
    }

    @Test
    void enregistre_une_ecriture_equilibree_sur_des_comptes_existants() {
        Ecriture ecriture = service.saisir(new Commande(DATE, Journal.VE, "Facture client", List.of(
                new Ligne("512", new BigDecimal("1500.00"), null),
                new Ligne("706", null, new BigDecimal("1500.00")))));

        assertThat(ecritures.enregistrees).containsExactly(ecriture);
        assertThat(service.lister()).containsExactly(ecriture);
    }

    @Test
    void refuse_une_ecriture_sur_un_compte_absent_du_plan_comptable() {
        assertThatThrownBy(() -> service.saisir(new Commande(DATE, Journal.VE, "Facture client", List.of(
                new Ligne("411", new BigDecimal("50"), null),
                new Ligne("706", null, new BigDecimal("50"))))))
                .isInstanceOf(CompteInconnuException.class)
                .hasMessageContaining("411");
        assertThat(ecritures.enregistrees).isEmpty();
    }

    @Test
    void refuse_une_ecriture_desequilibree() {
        assertThatThrownBy(() -> service.saisir(new Commande(DATE, Journal.BQ, "Virement", List.of(
                new Ligne("512", new BigDecimal("10"), null),
                new Ligne("706", null, new BigDecimal("9"))))))
                .isInstanceOf(EcritureDesequilibreeException.class);
        assertThat(ecritures.enregistrees).isEmpty();
    }
}
