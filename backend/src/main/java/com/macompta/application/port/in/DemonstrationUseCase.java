package com.macompta.application.port.in;

import com.macompta.domain.model.Dossier;

/** Port entrant : dossier de démonstration pour découvrir l'application (ACC-08). */
public interface DemonstrationUseCase {

    /** Crée un dossier fictif de l'année en cours, avec écritures, lettrage et pointage. */
    Dossier creer();
}
