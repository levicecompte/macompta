package com.macompta.application.port.out;

import java.util.UUID;

/**
 * Port sortant : copie intégrale d'un dossier (DOS-11, DOS-12). Le format est propre à
 * l'adaptateur ; seule la restauration par ce même adaptateur est garantie.
 */
public interface SauvegardeDossier {

    byte[] exporter(UUID dossierId);

    /** Restaure la sauvegarde dans un nouveau dossier d'identifiant donné. */
    void restaurer(byte[] sauvegarde, UUID nouveauDossierId, String nouvelleRaisonSociale);
}
