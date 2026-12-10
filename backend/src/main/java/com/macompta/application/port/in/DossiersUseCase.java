package com.macompta.application.port.in;

import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.ModelePlanComptable;
import com.macompta.domain.model.ParametresComptables;
import com.macompta.domain.model.ParametresTva;
import com.macompta.domain.model.Societe;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Port entrant : dossiers société, exercices, mot de passe, sauvegarde (module 3.1). */
public interface DossiersUseCase {

    List<Dossier> lister();

    Dossier consulter(UUID dossierId);

    /** Crée un dossier avec son plan comptable, ses journaux et son premier exercice (DOS-01 à DOS-07). */
    Dossier creer(Creation creation);

    Dossier modifier(UUID dossierId, Modification modification);

    void supprimer(UUID dossierId);

    boolean estProtege(UUID dossierId);

    /** @throws com.macompta.domain.exception.AccesRefuseException si le mot de passe est incorrect */
    void verifierMotDePasse(UUID dossierId, String motDePasse);

    /** Un nouveau mot de passe vide retire la protection. */
    void changerMotDePasse(UUID dossierId, String ancien, String nouveau);

    List<Exercice> exercices(UUID dossierId);

    Exercice ouvrirExerciceSuivant(UUID dossierId);

    byte[] sauvegarder(UUID dossierId);

    /** Restaure une sauvegarde dans un nouveau dossier (DOS-12). */
    Dossier restaurer(byte[] sauvegarde, String nouvelleRaisonSociale);

    record Creation(Societe societe, ModelePlanComptable modele, LocalDate debutExercice, LocalDate finExercice,
                    ParametresComptables comptabilite, ParametresTva tva, String motDePasse, Reprise reprise,
                    boolean demonstration) {
    }

    /**
     * Création à partir d'un dossier existant (DOS-07). Les écritures, les comptes clients et
     * les déclarations ne sont jamais repris ; les coordonnées bancaires sont effacées.
     */
    record Reprise(UUID dossierSource, boolean parametres, boolean expert, boolean motDePasse,
                   boolean comptesFournisseurs) {
    }

    record Modification(Societe societe, ParametresComptables comptabilite, ParametresTva tva) {
    }
}
