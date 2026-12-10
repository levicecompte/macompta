package com.macompta.application.port.in;

import com.macompta.application.echange.ConfigurationCsv;
import com.macompta.application.echange.FormatReleve;
import com.macompta.application.echange.OperationReleve;
import com.macompta.domain.etat.EtatPointage;
import com.macompta.domain.etat.Rapprochement;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Port entrant : pointage, relevés et rapprochement bancaire (BQ-01 à BQ-04, RG-12). */
public interface BanqueUseCase {

    EtatPointage pointage(UUID dossierId, String compte, LocalDate du, LocalDate au, boolean nonPointeesSeulement);

    void pointer(UUID dossierId, String compte, List<UUID> lignes, LocalDate dateReleve);

    void depointer(UUID dossierId, String compte, List<UUID> lignes);

    Rapprochement rapprochement(UUID dossierId, String compte, LocalDate dateReleve, BigDecimal soldeReleve);

    /** Lit un relevé et propose pour chaque opération la ligne comptable correspondante. */
    AnalyseReleve analyserReleve(UUID dossierId, String compte, String contenu, FormatReleve format, ConfigurationCsv csv);

    /**
     * Pointe les lignes retenues et crée sur le journal de banque les écritures des opérations
     * absentes de la comptabilité (saisie du relevé, BQ-01).
     */
    ResultatReleve integrerReleve(UUID dossierId, String compte, Integration integration);

    record Proposition(OperationReleve operation, UUID ligne, String libelleLigne, LocalDate dateLigne) {
    }

    record AnalyseReleve(String compte, List<Proposition> propositions, int rapprochees, int nouvelles) {
    }

    record Creation(LocalDate date, String libelle, BigDecimal montant, String contrepartie, String modePaiement) {
    }

    record Integration(LocalDate dateReleve, List<UUID> lignesAPointer, List<Creation> creations, StatutEcriture statut) {
    }

    record ResultatReleve(int lignesPointees, int ecrituresCreees) {
    }
}
