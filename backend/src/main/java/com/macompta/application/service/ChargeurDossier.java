package com.macompta.application.service;

import com.macompta.application.port.out.DossierRepository;
import com.macompta.domain.exception.IntrouvableException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Accès commun au dossier et à ses exercices, partagé par les services. */
final class ChargeurDossier {

    private final DossierRepository dossiers;

    ChargeurDossier(DossierRepository dossiers) {
        this.dossiers = Objects.requireNonNull(dossiers);
    }

    Dossier dossier(UUID dossierId) {
        return dossiers.parId(dossierId)
                .orElseThrow(() -> new IntrouvableException("Dossier inconnu : " + dossierId));
    }

    List<Exercice> exercices(UUID dossierId) {
        return dossiers.exercices(dossierId).stream().sorted(Comparator.comparing(Exercice::debut)).toList();
    }

    Exercice exercice(UUID dossierId, UUID exerciceId) {
        return exercices(dossierId).stream().filter(e -> e.id().equals(exerciceId)).findFirst()
                .orElseThrow(() -> new IntrouvableException("Exercice inconnu : " + exerciceId));
    }

    /** L'exercice demandé, à défaut l'exercice ouvert qui contient la date, ou le premier ouvert. */
    Exercice exerciceOuCourant(UUID dossierId, UUID exerciceId, LocalDate aujourdhui) {
        if (exerciceId != null) {
            return exercice(dossierId, exerciceId);
        }
        List<Exercice> tous = exercices(dossierId);
        if (tous.isEmpty()) {
            throw new RegleMetierException("Le dossier n'a aucun exercice");
        }
        return tous.stream().filter(e -> !e.cloture() && e.contient(aujourdhui)).findFirst()
                .or(() -> tous.stream().filter(e -> !e.cloture()).findFirst())
                .orElse(tous.getLast());
    }

    /** Exercice qui précède celui donné, s'il existe. */
    Exercice precedent(UUID dossierId, Exercice exercice) {
        return exercices(dossierId).stream()
                .filter(e -> e.fin().isBefore(exercice.debut()))
                .reduce((a, b) -> b).orElse(null);
    }

    /**
     * La date d'une écriture doit appartenir à un exercice ouvert (RG-03) ; un exercice clôturé
     * est en lecture seule (RG-15).
     */
    Exercice exigerPeriodeOuverte(UUID dossierId, LocalDate date) {
        Exercice exercice = exercices(dossierId).stream().filter(e -> e.contient(date)).findFirst()
                .orElseThrow(() -> new RegleMetierException("La date " + Dates.fr(date)
                        + " n'appartient à aucun exercice du dossier"));
        if (exercice.cloture()) {
            throw new RegleMetierException("L'exercice " + exercice.libelle() + " est clôturé : lecture seule");
        }
        return exercice;
    }
}
