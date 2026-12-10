package com.macompta.application.port.in;

import com.macompta.domain.model.ArchiveLegale;
import com.macompta.domain.model.Exercice;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Port entrant : clôture d'exercice et archives légales (modules 3.11 et 3.12, CLO-01, CLO-02, LEG-01 à LEG-03). */
public interface ClotureUseCase {

    /** Vérifications préalables à la clôture, sans rien modifier (CLO-01). */
    ControleCloture controler(UUID dossierId, UUID exerciceId);

    /**
     * Clôture l'exercice : reporte les soldes dans l'exercice suivant par une écriture d'à-nouveaux
     * validée, affecte le résultat, archive le fichier des écritures (CLO-02, LEG-01).
     */
    ResultatCloture cloturer(UUID dossierId, UUID exerciceId);

    List<ArchiveLegale> archives(UUID dossierId);

    Fichier telecharger(UUID dossierId, UUID archiveId);

    /** Contrôle l'intégrité du fichier archivé et sa conformité aux écritures actuelles (LEG-02). */
    VerificationArchive verifier(UUID dossierId, UUID archiveId);

    enum Niveau { BLOQUANT, AVERTISSEMENT, INFORMATION }

    record Point(Niveau niveau, String message) {
    }

    record ControleCloture(UUID exerciceId, String exercice, List<Point> points, boolean cloturable, BigDecimal resultat) {
    }

    record ResultatCloture(Exercice exercice, Exercice suivant, BigDecimal resultat, UUID ecritureReport,
                           int lignesReportees, ArchiveLegale archive) {
    }


    record VerificationArchive(UUID archiveId, String empreinteStockee, String empreinteFichier, boolean fichierIntegre,
                               String empreinteRegeneree, boolean donneesConformes) {
    }
}
