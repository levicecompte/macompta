package com.macompta.domain.etat;

import com.macompta.domain.model.LigneComptable;

import java.math.BigDecimal;
import java.util.List;

/** Lignes d'un compte de banque avec ses soldes réel, pointé et non pointé (BQ-03, CPT-07). */
public record EtatPointage(String compte, String libelle, List<LigneComptable> lignes,
                           BigDecimal soldeReel, BigDecimal soldePointe, BigDecimal soldeNonPointe) {
}
