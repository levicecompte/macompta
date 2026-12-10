package com.macompta.application.port.out;

import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.StatutEcriture;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port sortant : écritures, lignes, lettrage et pointage. */
public interface EcritureRepository {

    /**
     * Enregistre une nouvelle écriture. Une écriture enregistrée directement validée reçoit son
     * numéro de mouvement à cet instant (RG-05).
     */
    Ecriture enregistrer(UUID dossierId, Ecriture ecriture);

    /** Remplace l'en-tête et les lignes d'une écriture non validée. */
    Ecriture remplacer(UUID dossierId, Ecriture ecriture);

    void supprimer(UUID dossierId, UUID ecritureId);

    Optional<Ecriture> parId(UUID dossierId, UUID ecritureId);

    List<Ecriture> rechercher(UUID dossierId, Filtre filtre);

    /** Valide les écritures dans l'ordre chronologique et leur attribue un numéro de mouvement. */
    int valider(UUID dossierId, List<UUID> ecritureIds);

    boolean pieceExiste(UUID dossierId, String journal, String piece, UUID saufEcriture);

    long compter(UUID dossierId, CritereLignes critere);

    List<LigneComptable> lignes(UUID dossierId, CritereLignes critere);

    List<LigneComptable> lignesParId(UUID dossierId, Collection<UUID> ligneIds);

    void lettrer(UUID dossierId, Collection<UUID> ligneIds, String code);

    void delettrer(UUID dossierId, NumeroCompte compte, String code);

    /** Pointe les lignes à la date du relevé ; une date nulle les dépointe. */
    void pointer(UUID dossierId, Collection<UUID> ligneIds, LocalDate dateReleve);

    record Filtre(LocalDate du, LocalDate au, String journal, StatutEcriture statut, String compte,
                  String texte, int limite) {
    }
}
