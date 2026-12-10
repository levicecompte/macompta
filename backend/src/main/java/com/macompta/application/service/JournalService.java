package com.macompta.application.service;

import com.macompta.application.port.in.JournauxUseCase;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.domain.exception.IntrouvableException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.CategorieCompte;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.ModePaiement;
import com.macompta.domain.model.TypeJournal;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class JournalService implements JournauxUseCase {

    /** Journaux utilisés par défaut par les traitements : à-nouveaux et contrepassations. */
    private static final Set<String> JOURNAUX_SYSTEME = Set.of(Journal.A_NOUVEAUX, Journal.OPERATIONS_DIVERSES);

    private final JournalRepository journaux;
    private final CompteRepository comptes;
    private final ChargeurDossier chargeur;

    public JournalService(JournalRepository journaux, CompteRepository comptes, DossierRepository dossiers) {
        this.journaux = Objects.requireNonNull(journaux);
        this.comptes = Objects.requireNonNull(comptes);
        this.chargeur = new ChargeurDossier(dossiers);
    }

    @Override
    public List<Journal> lister(UUID dossierId) {
        chargeur.dossier(dossierId);
        return journaux.tous(dossierId);
    }

    @Override
    public Journal enregistrer(UUID dossierId, Journal journal) {
        chargeur.dossier(dossierId);
        if (journal.contrepartie() != null) {
            Compte contrepartie = comptes.parNumero(dossierId, journal.contrepartie())
                    .orElseThrow(() -> new RegleMetierException("Compte de contrepartie inconnu : " + journal.contrepartie()));
            if (journal.type().estTresorerie() && !contrepartie.categorie().estTresorerie()) {
                throw new RegleMetierException("Un journal de banque ou de caisse a pour contrepartie un compte de racine 51 ou 53");
            }
        } else if (journal.type().estTresorerie()) {
            throw new RegleMetierException("Un journal de banque ou de caisse exige un compte de contrepartie");
        }
        if (journal.type() == TypeJournal.BANQUE) {
            journaux.tous(dossierId).stream()
                    .filter(j -> j.type() == TypeJournal.BANQUE && !j.code().equals(journal.code())
                            && journal.contrepartie().equals(j.contrepartie()))
                    .findFirst().ifPresent(j -> {
                        throw new RegleMetierException("Le compte " + journal.contrepartie()
                                + " a déjà son journal de banque : " + j.code());
                    });
        }
        if (journal.contrepartie() != null
                && comptes.parNumero(dossierId, journal.contrepartie()).map(Compte::categorie).orElse(null) == CategorieCompte.BANQUE
                && journal.type() != TypeJournal.BANQUE && journal.type() != TypeJournal.OPERATIONS_DIVERSES) {
            throw new RegleMetierException("Un compte de banque ne sert de contrepartie qu'à un journal de banque");
        }
        journaux.enregistrer(dossierId, journal);
        return journal;
    }

    @Override
    public void supprimer(UUID dossierId, String code) {
        Journal journal = charger(dossierId, code);
        if (JOURNAUX_SYSTEME.contains(journal.code())) {
            throw new RegleMetierException("Le journal " + journal.code() + " est utilisé par les traitements automatiques");
        }
        if (journaux.estUtilise(dossierId, journal.code())) {
            throw new RegleMetierException("Le journal " + journal.code() + " contient des écritures : suppression impossible");
        }
        journaux.supprimer(dossierId, journal.code());
    }

    @Override
    public String prochainePiece(UUID dossierId, String code) {
        Journal journal = charger(dossierId, code);
        return journal.numerotationAuto() ? journal.formaterPiece(journal.prochainePiece()) : null;
    }

    @Override
    public List<ModePaiement> modes(UUID dossierId) {
        chargeur.dossier(dossierId);
        return journaux.modes(dossierId);
    }

    @Override
    public ModePaiement enregistrerMode(UUID dossierId, ModePaiement mode) {
        chargeur.dossier(dossierId);
        journaux.enregistrerMode(dossierId, mode);
        return mode;
    }

    @Override
    public void supprimerMode(UUID dossierId, String code) {
        chargeur.dossier(dossierId);
        journaux.supprimerMode(dossierId, code);
    }

    private Journal charger(UUID dossierId, String code) {
        chargeur.dossier(dossierId);
        return journaux.parCode(dossierId, Journal.validerCode(code))
                .orElseThrow(() -> new IntrouvableException("Journal inconnu : " + code));
    }
}
