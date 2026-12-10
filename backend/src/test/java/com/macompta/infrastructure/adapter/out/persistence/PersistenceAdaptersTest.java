package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.TestcontainersConfiguration;
import com.macompta.domain.exception.CompteDejaExistantException;
import com.macompta.domain.model.Balance;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.LigneEcriture;
import com.macompta.domain.model.NumeroCompte;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/** Adaptateurs sortants contre un vrai PostgreSQL, schéma créé par les migrations Flyway. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class,
        CompteRepositoryAdapter.class, EcritureRepositoryAdapter.class, BalanceReaderAdapter.class})
class PersistenceAdaptersTest {

    private static final NumeroCompte BANQUE = new NumeroCompte("512");
    private static final NumeroCompte CLIENT = new NumeroCompte("411");
    private static final NumeroCompte VENTES = new NumeroCompte("706");

    @Autowired
    CompteRepositoryAdapter comptes;
    @Autowired
    EcritureRepositoryAdapter ecritures;
    @Autowired
    BalanceReaderAdapter balance;
    @Autowired
    EntityManager entityManager;

    @Test
    void enregistre_et_relit_le_plan_comptable() {
        comptes.enregistrer(Compte.ouvrir(VENTES, "Prestations de services"));
        comptes.enregistrer(Compte.ouvrir(BANQUE, "Banque"));
        viderLeCache();

        assertThat(comptes.tousParNumero()).extracting(Compte::numero).containsExactly(BANQUE, VENTES);
        assertThat(comptes.existe(BANQUE)).isTrue();
        assertThat(comptes.existe(CLIENT)).isFalse();
        assertThat(comptes.existantsParmi(List.of(BANQUE, CLIENT))).isEqualTo(Set.of(BANQUE));
    }

    @Test
    void la_contrainte_d_unicite_devient_une_erreur_metier() {
        comptes.enregistrer(Compte.ouvrir(BANQUE, "Banque"));

        assertThatThrownBy(() -> comptes.enregistrer(Compte.ouvrir(BANQUE, "Doublon")))
                .isInstanceOf(CompteDejaExistantException.class);
    }

    @Test
    void enregistre_les_ecritures_avec_leurs_lignes_et_calcule_la_balance() {
        comptes.enregistrer(Compte.ouvrir(BANQUE, "Banque"));
        comptes.enregistrer(Compte.ouvrir(CLIENT, "Clients"));
        comptes.enregistrer(Compte.ouvrir(VENTES, "Prestations de services"));

        Ecriture facture = Ecriture.saisir(LocalDate.of(2026, 12, 1), Journal.VE, "Facture F-001", List.of(
                LigneEcriture.debit(CLIENT, new BigDecimal("1200.00")),
                LigneEcriture.credit(VENTES, new BigDecimal("1200.00"))));
        Ecriture reglement = Ecriture.saisir(LocalDate.of(2026, 12, 8), Journal.BQ, "Règlement F-001", List.of(
                LigneEcriture.debit(BANQUE, new BigDecimal("1200.00")),
                LigneEcriture.credit(CLIENT, new BigDecimal("1200.00"))));
        ecritures.enregistrer(facture);
        ecritures.enregistrer(reglement);
        viderLeCache();

        assertThat(ecritures.toutesRecentesDabord()).containsExactly(reglement, facture);

        Balance resultat = balance.calculer();
        assertThat(resultat.lignes()).extracting(l -> l.compte().valeur(), l -> l.solde())
                .containsExactly(
                        tuple("411", new BigDecimal("0.00")),
                        tuple("512", new BigDecimal("1200.00")),
                        tuple("706", new BigDecimal("-1200.00")));
        assertThat(resultat.estEquilibree()).isTrue();
        assertThat(resultat.totalDebit()).isEqualByComparingTo("2400");
    }

    private void viderLeCache() {
        entityManager.flush();
        entityManager.clear();
    }
}
