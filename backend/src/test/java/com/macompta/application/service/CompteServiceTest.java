package com.macompta.application.service;

import com.macompta.application.port.in.OuvrirCompteUseCase.Commande;
import com.macompta.domain.exception.CompteDejaExistantException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.Compte;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompteServiceTest {

    private final EnMemoire.Comptes comptes = new EnMemoire.Comptes();
    private final CompteService service = new CompteService(comptes);

    @Test
    void ouvre_un_compte_et_le_liste_par_numero() {
        service.ouvrir(new Commande("706", "Prestations de services"));
        Compte banque = service.ouvrir(new Commande("512", "  Banque  "));

        assertThat(banque.libelle()).isEqualTo("Banque");
        assertThat(banque.classe()).isEqualTo(5);
        assertThat(service.lister()).extracting(c -> c.numero().valeur()).containsExactly("512", "706");
    }

    @Test
    void refuse_un_numero_deja_utilise() {
        service.ouvrir(new Commande("512", "Banque"));

        assertThatThrownBy(() -> service.ouvrir(new Commande("512", "Autre banque")))
                .isInstanceOf(CompteDejaExistantException.class);
    }

    @Test
    void refuse_un_numero_invalide() {
        assertThatThrownBy(() -> service.ouvrir(new Commande("ABC", "Banque")))
                .isInstanceOf(RegleMetierException.class);
        assertThat(comptes.tousParNumero()).isEmpty();
    }
}
