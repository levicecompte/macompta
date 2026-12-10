package com.macompta.application.port.out;

import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port sortant : dossiers, exercices et mot de passe (haché) de chaque dossier. */
public interface DossierRepository {

    void creer(Dossier dossier);

    void modifier(Dossier dossier);

    void supprimer(UUID dossierId);

    Optional<Dossier> parId(UUID dossierId);

    List<Dossier> tous();

    Optional<String> motDePasse(UUID dossierId);

    /** Empreinte du mot de passe, ou null pour retirer la protection. */
    void definirMotDePasse(UUID dossierId, String empreinte);

    /** Exercices du dossier, du plus ancien au plus récent. */
    List<Exercice> exercices(UUID dossierId);

    /** Crée l'exercice ou met à jour son statut de clôture. */
    void enregistrerExercice(UUID dossierId, Exercice exercice);
}
