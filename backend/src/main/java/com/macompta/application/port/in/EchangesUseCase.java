package com.macompta.application.port.in;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Port entrant : exports et imports de fichiers comptables (module 3.13, FEC et balance). */
public interface EchangesUseCase {

    /** Fichier des écritures validées de l'exercice, au format FEC. */
    Fichier exporterFec(UUID dossierId, UUID exerciceId);

    /**
     * Importe un FEC : crée les comptes et journaux absents, puis une écriture en brouillard par
     * couple journal et numéro d'écriture. Tout ou rien.
     */
    ResultatImport importerFec(UUID dossierId, String contenu);

    /** Balance de l'exercice en CSV (compte ; libellé ; solde débiteur ; solde créditeur). */
    Fichier exporterBalance(UUID dossierId, UUID exerciceId);

    /**
     * Importe une balance comme écriture d'à-nouveaux en brouillard, datée du premier jour de
     * l'exercice sauf indication contraire ; un écart éventuel est porté au compte d'attente.
     */
    ResultatImport importerBalance(UUID dossierId, String contenu, LocalDate date);

    record ResultatImport(int ecritures, int lignes, int comptesCrees, int journauxCrees, List<String> avertissements) {
    }
}
