package com.macompta.application.port.in;

import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.Journal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Port entrant : passer une écriture en partie double. */
public interface SaisirEcritureUseCase {

    Ecriture saisir(Commande commande);

    record Commande(LocalDate date, Journal journal, String libelle, List<Ligne> lignes) {
    }

    record Ligne(String compte, BigDecimal debit, BigDecimal credit) {
    }
}
