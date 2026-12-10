package com.macompta.domain.model;

import com.macompta.domain.exception.EcritureDesequilibreeException;
import com.macompta.domain.exception.RegleMetierException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EcritureTest {

    private static final NumeroCompte ACHATS = new NumeroCompte("607");
    private static final NumeroCompte TVA = new NumeroCompte("44566");
    private static final NumeroCompte FOURNISSEUR = new NumeroCompte("401");
    private static final LocalDate DATE = LocalDate.of(2026, 12, 1);

    @Test
    void une_ecriture_equilibree_est_acceptee() {
        Ecriture ecriture = Ecriture.saisir(DATE, Journal.AC, "Facture fournisseur", List.of(
                LigneEcriture.debit(ACHATS, new BigDecimal("100")),
                LigneEcriture.debit(TVA, new BigDecimal("20.00")),
                LigneEcriture.credit(FOURNISSEUR, new BigDecimal("120.0"))));

        assertThat(ecriture.totalDebit()).isEqualTo(new BigDecimal("120.00"));
        assertThat(ecriture.totalCredit()).isEqualTo(new BigDecimal("120.00"));
        assertThat(ecriture.comptesMouvementes()).containsExactly(ACHATS, TVA, FOURNISSEUR);
    }

    @Test
    void une_ecriture_desequilibree_est_refusee() {
        assertThatThrownBy(() -> Ecriture.saisir(DATE, Journal.AC, "Erreur de saisie", List.of(
                LigneEcriture.debit(ACHATS, new BigDecimal("100.00")),
                LigneEcriture.credit(FOURNISSEUR, new BigDecimal("99.99")))))
                .isInstanceOf(EcritureDesequilibreeException.class)
                .hasMessageContaining("100.00")
                .hasMessageContaining("99.99");
    }

    @Test
    void il_faut_au_moins_deux_lignes() {
        assertThatThrownBy(() -> Ecriture.saisir(DATE, Journal.OD, "Seule", List.of(
                LigneEcriture.debit(ACHATS, BigDecimal.TEN))))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("au moins deux lignes");
    }

    @Test
    void le_libelle_la_date_et_le_journal_sont_obligatoires() {
        List<LigneEcriture> lignes = List.of(
                LigneEcriture.debit(ACHATS, BigDecimal.TEN), LigneEcriture.credit(FOURNISSEUR, BigDecimal.TEN));

        assertThatThrownBy(() -> Ecriture.saisir(DATE, Journal.AC, "  ", lignes)).isInstanceOf(RegleMetierException.class);
        assertThatThrownBy(() -> Ecriture.saisir(null, Journal.AC, "Libellé", lignes)).isInstanceOf(RegleMetierException.class);
        assertThatThrownBy(() -> Ecriture.saisir(DATE, null, "Libellé", lignes)).isInstanceOf(RegleMetierException.class);
    }

    @Test
    void une_ligne_est_soit_au_debit_soit_au_credit() {
        assertThatThrownBy(() -> new LigneEcriture(ACHATS, BigDecimal.TEN, BigDecimal.ONE))
                .isInstanceOf(RegleMetierException.class);
        assertThatThrownBy(() -> new LigneEcriture(ACHATS, BigDecimal.ZERO, null))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void un_montant_est_positif_avec_au_plus_deux_decimales() {
        assertThatThrownBy(() -> LigneEcriture.debit(ACHATS, new BigDecimal("-5")))
                .hasMessageContaining("négatif");
        assertThatThrownBy(() -> LigneEcriture.debit(ACHATS, new BigDecimal("10.001")))
                .hasMessageContaining("deux décimales");
        assertThatThrownBy(() -> LigneEcriture.debit(ACHATS, new BigDecimal("10000000000000")))
                .hasMessageContaining("trop élevé");
    }
}
