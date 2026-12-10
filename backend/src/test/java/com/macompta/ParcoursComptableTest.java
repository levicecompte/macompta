package com.macompta;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Bout en bout : HTTP -> cas d'usage -> PostgreSQL, avec l'application entièrement câblée. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ParcoursComptableTest {

    @Autowired
    MockMvc mvc;

    @Test
    void plan_comptable_puis_ecriture_puis_balance() throws Exception {
        ouvrirCompte("512", "Banque");
        ouvrirCompte("706", "Prestations de services");

        mvc.perform(post("/api/comptes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":\"512\",\"libelle\":\"Encore la banque\"}"))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/ecritures").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"2026-12-10","journal":"VE","libelle":"Facture F-001","lignes":[
                                  {"compte":"512","debit":1500},{"compte":"706","credit":1500}]}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalDebit").value(1500.0))
                .andExpect(jsonPath("$.lignes", hasSize(2)));

        mvc.perform(post("/api/ecritures").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"2026-12-10","journal":"VE","libelle":"Compte inexistant","lignes":[
                                  {"compte":"411","debit":10},{"compte":"706","credit":10}]}"""))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("411")));

        mvc.perform(get("/api/ecritures"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(get("/api/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes", hasSize(2)))
                .andExpect(jsonPath("$.lignes[0].compte").value("512"))
                .andExpect(jsonPath("$.lignes[0].solde").value(1500.0))
                .andExpect(jsonPath("$.lignes[1].solde").value(-1500.0))
                .andExpect(jsonPath("$.equilibree").value(true));

        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private void ouvrirCompte(String numero, String libelle) throws Exception {
        mvc.perform(post("/api/comptes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":\"" + numero + "\",\"libelle\":\"" + libelle + "\"}"))
                .andExpect(status().isCreated());
    }
}
