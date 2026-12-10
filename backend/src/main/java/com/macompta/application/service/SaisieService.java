package com.macompta.application.service;

import com.macompta.application.port.in.SaisieUseCase;
import com.macompta.application.port.out.AnalytiqueRepository;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.application.port.out.Transactions;
import com.macompta.domain.exception.CompteInconnuException;
import com.macompta.domain.exception.DoublonPieceException;
import com.macompta.domain.exception.IntrouvableException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.CodeAnalytique;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.LigneEcriture;
import com.macompta.domain.model.ModePaiement;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.OptionsCompte;
import com.macompta.domain.model.StatutEcriture;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public class SaisieService implements SaisieUseCase {

    private final EcritureRepository ecritures;
    private final CompteRepository comptes;
    private final JournalRepository journaux;
    private final AnalytiqueRepository analytique;
    private final Transactions transactions;
    private final ChargeurDossier chargeur;
    private final Clock horloge;

    public SaisieService(EcritureRepository ecritures, CompteRepository comptes, JournalRepository journaux,
                         AnalytiqueRepository analytique, DossierRepository dossiers, Transactions transactions, Clock horloge) {
        this.ecritures = Objects.requireNonNull(ecritures);
        this.comptes = Objects.requireNonNull(comptes);
        this.journaux = Objects.requireNonNull(journaux);
        this.analytique = Objects.requireNonNull(analytique);
        this.transactions = Objects.requireNonNull(transactions);
        this.chargeur = new ChargeurDossier(dossiers);
        this.horloge = Objects.requireNonNull(horloge);
    }

    @Override
    public List<Ecriture> rechercher(UUID dossierId, Filtre f) {
        chargeur.dossier(dossierId);
        return ecritures.rechercher(dossierId, new EcritureRepository.Filtre(
                f.du(), f.au(), f.journal(), f.statut(), f.compte(), f.texte(), f.limite()));
    }

    @Override
    public Ecriture consulter(UUID dossierId, UUID ecritureId) {
        chargeur.dossier(dossierId);
        return charger(dossierId, ecritureId);
    }

    @Override
    public Ecriture saisir(UUID dossierId, Saisie saisie) {
        return transactions.executer(() -> ecritures.enregistrer(dossierId, construire(dossierId, null, saisie)));
    }

    @Override
    public Ecriture modifier(UUID dossierId, UUID ecritureId, Saisie saisie) {
        return transactions.executer(() -> {
            Ecriture existante = charger(dossierId, ecritureId);
            existante.exigerModifiable();
            chargeur.exigerPeriodeOuverte(dossierId, existante.date());
            Ecriture modifiee = construire(dossierId, existante, saisie);
            if (modifiee.statut() == StatutEcriture.VALIDEE) {
                ecritures.remplacer(dossierId, existante.modifier(modifiee.journal(), modifiee.date(), modifiee.piece(),
                        modifiee.libelle(), StatutEcriture.BROUILLARD, modifiee.lignes()));
                ecritures.valider(dossierId, List.of(ecritureId));
                return charger(dossierId, ecritureId);
            }
            return ecritures.remplacer(dossierId, modifiee);
        });
    }

    @Override
    public void supprimer(UUID dossierId, UUID ecritureId) {
        chargeur.dossier(dossierId);
        Ecriture ecriture = charger(dossierId, ecritureId);
        ecriture.exigerModifiable();
        chargeur.exigerPeriodeOuverte(dossierId, ecriture.date());
        if (ecriture.estLettreeOuPointee()) {
            throw new RegleMetierException("Délettrez ou dépointez les lignes de l'écriture avant de la supprimer");
        }
        ecritures.supprimer(dossierId, ecritureId);
    }

    @Override
    public long compterAValider(UUID dossierId, Validation validation) {
        return aValider(dossierId, validation).size();
    }

    @Override
    public int valider(UUID dossierId, Validation validation) {
        return transactions.executer(() -> {
            List<Ecriture> selection = aValider(dossierId, validation);
            selection.forEach(e -> chargeur.exigerPeriodeOuverte(dossierId, e.date()));
            return selection.isEmpty() ? 0 : ecritures.valider(dossierId, selection.stream().map(Ecriture::id).toList());
        });
    }

    private List<Ecriture> aValider(UUID dossierId, Validation v) {
        chargeur.dossier(dossierId);
        if (v.ecritures() != null && !v.ecritures().isEmpty()) {
            return v.ecritures().stream().map(id -> charger(dossierId, id)).filter(e -> !e.estValidee()).toList();
        }
        List<Ecriture> selection = new ArrayList<>(ecritures.rechercher(dossierId,
                new EcritureRepository.Filtre(v.du(), v.au(), v.journal(), StatutEcriture.BROUILLARD, null, null, 0)));
        if (v.inclureSimulations()) {
            selection.addAll(ecritures.rechercher(dossierId,
                    new EcritureRepository.Filtre(v.du(), v.au(), v.journal(), StatutEcriture.SIMULATION, null, null, 0)));
        }
        return selection;
    }

    @Override
    public Ecriture contrepasser(UUID dossierId, UUID ecritureId, Contrepassation c) {
        return transactions.executer(() -> {
            chargeur.dossier(dossierId);
            Ecriture origine = charger(dossierId, ecritureId);
            if (!origine.estValidee()) {
                throw new RegleMetierException("Une écriture non validée se modifie ou se supprime directement");
            }
            LocalDate date = c.date() == null ? LocalDate.now(horloge) : c.date();
            String journal = journalExistant(dossierId, c.journal() == null ? Journal.OPERATIONS_DIVERSES : c.journal()).code();
            chargeur.exigerPeriodeOuverte(dossierId, date);
            return ecritures.enregistrer(dossierId, origine.contrepassation(date, journal, c.libelle(), c.statut()));
        });
    }

    @Override
    public Ecriture reimputer(UUID dossierId, Reimputation r) {
        return transactions.executer(() -> {
            chargeur.dossier(dossierId);
            LigneComptable ligne = ecritures.lignesParId(dossierId, List.of(r.ligne())).stream().findFirst()
                    .orElseThrow(() -> new IntrouvableException("Ligne d'écriture inconnue : " + r.ligne()));
            if (ligne.statut() != StatutEcriture.VALIDEE) {
                throw new RegleMetierException("Une ligne non validée se corrige en modifiant son écriture");
            }
            if (ligne.estLettree() || ligne.estPointee()) {
                throw new RegleMetierException("Une ligne lettrée ou pointée ne peut pas être réimputée");
            }
            NumeroCompte ancien = ligne.numeroCompte();
            NumeroCompte nouveau = new NumeroCompte(r.nouveauCompte());
            if (nouveau.equals(ancien)) {
                throw new RegleMetierException("Choisissez un compte différent du compte d'origine");
            }
            Compte cible = comptes.parNumero(dossierId, nouveau).orElseThrow(() -> new CompteInconnuException(List.of(nouveau)));
            if (!cible.options().saisieAutorisee()) {
                throw new RegleMetierException("Le compte " + nouveau + " n'est pas utilisable en saisie");
            }
            LocalDate date = r.date() == null ? LocalDate.now(horloge) : r.date();
            chargeur.exigerPeriodeOuverte(dossierId, date);
            String journal = journalExistant(dossierId, r.journal() == null ? Journal.OPERATIONS_DIVERSES : r.journal()).code();
            LigneEcriture origine = new LigneEcriture(null, ancien, ligne.libelle(), ligne.debit(), ligne.credit(),
                    null, null, null, ligne.analytique(), null, null, null);
            String libelle = "Réimputation " + ancien + " → " + nouveau + " (Mvt n° " + ligne.numeroMouvement() + ")";
            Ecriture correction = Ecriture.saisir(journal, date, ligne.piece(), libelle,
                    r.statut() == null ? StatutEcriture.BROUILLARD : r.statut(),
                    List.of(origine.inversee(), origine.surCompte(nouveau)));
            return ecritures.enregistrer(dossierId, correction);
        });
    }

    /** Contrôles d'enregistrement (ECR-02) et construction de l'écriture. */
    private Ecriture construire(UUID dossierId, Ecriture existante, Saisie s) {
        Dossier dossier = chargeur.dossier(dossierId);
        if (s.date() == null) {
            throw new RegleMetierException("La date de l'écriture est obligatoire");
        }
        chargeur.exigerPeriodeOuverte(dossierId, s.date());
        Journal journal = journalExistant(dossierId, s.journal());
        StatutEcriture statut = s.statut() == null ? StatutEcriture.BROUILLARD : s.statut();
        if (s.lignes() == null || s.lignes().size() < 2) {
            throw new RegleMetierException("Une écriture comporte au moins deux lignes");
        }

        Map<NumeroCompte, Compte> plan = comptes.tousParNumero(dossierId).stream()
                .collect(Collectors.toMap(Compte::numero, Function.identity()));
        Set<NumeroCompte> inconnus = new LinkedHashSet<>();
        for (Ligne l : s.lignes()) {
            NumeroCompte numero = new NumeroCompte(l.compte());
            if (!plan.containsKey(numero)) {
                inconnus.add(numero);
            }
        }
        if (!inconnus.isEmpty()) {
            throw new CompteInconnuException(inconnus);
        }

        String piece = s.piece() == null || s.piece().isBlank() ? null : s.piece().strip();
        if (piece == null && existante != null && existante.journal().equals(journal.code())) {
            piece = existante.piece();
        }
        if (piece == null && journal.numerotationAuto()) {
            piece = journal.formaterPiece(journaux.reserverPiece(dossierId, journal.code()));
        }
        if (piece != null && journal.controleDoublons() && !s.ignorerDoublon()
                && ecritures.pieceExiste(dossierId, journal.code(), piece, existante == null ? null : existante.id())) {
            throw new DoublonPieceException(journal.code(), piece);
        }
        String libelle = s.libelle() == null || s.libelle().isBlank() ? piece : s.libelle();

        Set<String> modes = journaux.modes(dossierId).stream().map(ModePaiement::code).collect(Collectors.toSet());
        Set<String> codes = analytique.tous(dossierId).stream().map(CodeAnalytique::code).collect(Collectors.toSet());
        List<LigneEcriture> lignes = new ArrayList<>();
        for (Ligne l : s.lignes()) {
            Compte compte = plan.get(new NumeroCompte(l.compte()));
            lignes.add(construireLigne(dossier, compte, l, s.date(), piece, modes, codes));
        }

        BigDecimal ecart = Montants.somme(lignes, LigneEcriture::debit).subtract(Montants.somme(lignes, LigneEcriture::credit));
        if (ecart.signum() != 0 && s.solderSurAttente()) {
            if (statut != StatutEcriture.BROUILLARD) {
                throw new RegleMetierException("Seule une écriture en brouillard peut être enregistrée non soldée");
            }
            NumeroCompte attente = dossier.comptabilite().compteAttente();
            lignes.add(ecart.signum() > 0
                    ? new LigneEcriture(null, attente, "Écart porté en attente", BigDecimal.ZERO, ecart, null, null, null, null, null, null, null)
                    : new LigneEcriture(null, attente, "Écart porté en attente", ecart.negate(), BigDecimal.ZERO, null, null, null, null, null, null, null));
        }
        return existante == null
                ? Ecriture.saisir(journal.code(), s.date(), piece, libelle, statut, lignes)
                : existante.modifier(journal.code(), s.date(), piece, libelle, statut, lignes);
    }

    private static LigneEcriture construireLigne(Dossier dossier, Compte compte, Ligne l, LocalDate date, String piece,
                                                 Set<String> modes, Set<String> codes) {
        OptionsCompte options = compte.options();
        String numero = compte.numero().valeur();
        if (!options.saisieAutorisee()) {
            throw new RegleMetierException("Le compte " + numero + " n'est pas utilisable en saisie");
        }
        dossier.comptabilite().verifierDecimales(l.debit());
        dossier.comptabilite().verifierDecimales(l.credit());
        if (l.echeance() != null && !options.echeance()) {
            throw new RegleMetierException("Le compte " + numero + " n'accepte pas d'échéance (option inactive)");
        }
        if (l.quantite() != null && !options.quantite()) {
            throw new RegleMetierException("Le compte " + numero + " n'accepte pas de quantité (option inactive)");
        }
        boolean referencable = options.lettrable() || options.pointable();
        if (l.reference() != null && !l.reference().isBlank() && !referencable) {
            throw new RegleMetierException("Le compte " + numero + " n'est ni lettrable ni pointable : référence refusée");
        }
        LocalDate echeance = l.echeance();
        if (echeance == null && options.echeance() && compte.tiers() != null) {
            echeance = compte.tiers().echeance(date);
        }
        String mode = l.modePaiement() == null || l.modePaiement().isBlank() ? null : l.modePaiement().strip().toUpperCase();
        if (mode != null && !modes.contains(mode)) {
            throw new RegleMetierException("Mode de paiement inconnu : " + mode);
        }
        boolean gestion = compte.numero().estDeGestion();
        String code = l.analytique() == null || l.analytique().isBlank()
                ? (gestion ? options.analytiqueDefaut() : null)
                : l.analytique().strip().toUpperCase();
        if (code != null && !codes.contains(code)) {
            throw new RegleMetierException("Code analytique inconnu : " + code);
        }
        if (code == null && gestion && dossier.comptabilite().analytiqueObligatoire()) {
            throw new RegleMetierException("Ventilation analytique obligatoire sur le compte " + numero);
        }
        String reference = l.reference() == null || l.reference().isBlank()
                ? (options.lettrable() ? piece : null)
                : l.reference();
        return new LigneEcriture(null, compte.numero(), l.libelle(), l.debit(), l.credit(), echeance, mode,
                reference, code, l.quantite(), null, null);
    }

    private Journal journalExistant(UUID dossierId, String code) {
        if (code == null || code.isBlank()) {
            throw new RegleMetierException("Le journal de l'écriture est obligatoire");
        }
        return journaux.parCode(dossierId, Journal.validerCode(code))
                .orElseThrow(() -> new RegleMetierException("Journal inconnu : " + code));
    }

    private Ecriture charger(UUID dossierId, UUID ecritureId) {
        return ecritures.parId(dossierId, ecritureId)
                .orElseThrow(() -> new IntrouvableException("Écriture inconnue : " + ecritureId));
    }

}
