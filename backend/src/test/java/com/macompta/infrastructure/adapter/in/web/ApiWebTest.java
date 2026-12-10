package com.macompta.infrastructure.adapter.in.web;

import com.macompta.application.port.in.ConsulterBalanceUseCase;
import com.macompta.application.port.in.ListerComptesUseCase;
import com.macompta.application.port.in.ListerEcrituresUseCase;
import com.macompta.application.port.in.OuvrirCompteUseCase;
import com.macompta.application.port.in.SaisirEcritureUseCase;
import com.macompta.domain.exception.CompteDejaExistantException;
import com.macompta.domain.exception.EcritureDesequilibreeException;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.NumeroCompte;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Adaptateur web testé seul : les cas d'usage (ports entrants) sont simulés. */
@WebMvcTest(controllers = {CompteController.class, EcritureController.class, BalanceController.class})
class ApiWebTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    OuvrirCompteUseCase ouvrirCompte;
    @MockitoBean
    ListerComptesUseCase listerComptes;
    @MockitoBean
    SaisirEcritureUseCase saisirEcriture;
    @MockitoBean
    ListerEcrituresUseCase listerEcritures;
    @MockitoBean
    ConsulterBalanceUseCase consulterBalance;

    @Test
    void ouvrir_un_compte_renvoie_201_et_le_compte_cree() throws Exception {
        when(ouvrirCompte.ouvrir(any())).thenReturn(Compte.ouvrir(new NumeroCompte("512"), "Banque"));

        mvc.perform(post("/api/comptes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":\"512\",\"libelle\":\"Banque\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value("512"))
                .andExpect(jsonPath("$.classe").value(5));
    }

    @Test
    void une_requete_incomplete_renvoie_400_avec_le_detail_des_champs() throws Exception {
        mvc.perform(post("/api/comptes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":\"512\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.erreurs", hasSize(1)))
                .andExpect(jsonPath("$.erreurs[0].champ").value("libelle"));
        verifyNoInteractions(ouvrirCompte);
    }

    @Test
    void un_compte_deja_existant_renvoie_409() throws Exception {
        when(ouvrirCompte.ouvrir(any())).thenThrow(new CompteDejaExistantException(new NumeroCompte("512")));

        mvc.perform(post("/api/comptes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":\"512\",\"libelle\":\"Banque\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Le compte 512 existe déjà"));
    }

    @Test
    void une_regle_metier_violee_renvoie_422() throws Exception {
        when(saisirEcriture.saisir(any()))
                .thenThrow(new EcritureDesequilibreeException(new BigDecimal("10.00"), new BigDecimal("9.00")));

        mvc.perform(post("/api/ecritures").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"2026-12-10","journal":"OD","libelle":"Test","lignes":[
                                  {"compte":"512","debit":10},{"compte":"706","credit":9}]}"""))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("déséquilibrée")));
    }

    @Test
    void un_journal_inconnu_renvoie_400() throws Exception {
        mvc.perform(post("/api/ecritures").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"2026-12-10","journal":"ZZ","libelle":"Test","lignes":[
                                  {"compte":"512","debit":10},{"compte":"706","credit":10}]}"""))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(saisirEcriture);
    }
}
