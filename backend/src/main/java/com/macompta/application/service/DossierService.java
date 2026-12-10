package com.macompta.application.service;

import com.macompta.application.port.in.DossiersUseCase;
import com.macompta.application.port.out.AnalytiqueRepository;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.HacheurMotDePasse;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.application.port.out.SauvegardeDossier;
import com.macompta.application.port.out.Transactions;
import com.macompta.domain.exception.AccesRefuseException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.CategorieCompte;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.FicheBanque;
import com.macompta.domain.model.Journal;
import com.macompta.domain.model.ModePaiement;
import com.macompta.domain.model.ModelePlanComptable;
import com.macompta.domain.model.ParametresComptables;
import com.macompta.domain.model.ParametresTva;
import com.macompta.domain.model.Societe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class DossierService implements DossiersUseCase {

    private static final String COLLECTIF_CLIENTS = "411000";

    private final DossierRepository dossiers;
    private final CompteRepository comptes;
    private final JournalRepository journaux;
    private final AnalytiqueRepository analytique;
    private final HacheurMotDePasse hacheur;
    private final SauvegardeDossier sauvegarde;
    private final Transactions transactions;
    private final ChargeurDossier chargeur;

    public DossierService(DossierRepository dossiers, CompteRepository comptes, JournalRepository journaux,
                          AnalytiqueRepository analytique, HacheurMotDePasse hacheur, SauvegardeDossier sauvegarde,
                          Transactions transactions) {
        this.dossiers = Objects.requireNonNull(dossiers);
        this.comptes = Objects.requireNonNull(comptes);
        this.journaux = Objects.requireNonNull(journaux);
        this.analytique = Objects.requireNonNull(analytique);
        this.hacheur = Objects.requireNonNull(hacheur);
        this.sauvegarde = Objects.requireNonNull(sauvegarde);
        this.transactions = Objects.requireNonNull(transactions);
        this.chargeur = new ChargeurDossier(dossiers);
    }

    @Override
    public List<Dossier> lister() {
        return dossiers.tous().stream()
                .sorted(Comparator.comparing((Dossier d) -> d.societe().raisonSociale(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public Dossier consulter(UUID dossierId) {
        return chargeur.dossier(dossierId);
    }

    @Override
    public Dossier creer(Creation creation) {
        if (creation.societe() == null) {
            throw new RegleMetierException("Les coordonnées de la société sont obligatoires");
        }
        Exercice exercice = Exercice.ouvrir(creation.debutExercice(), creation.finExercice());
        Reprise reprise = creation.reprise();
        Dossier source = reprise == null || reprise.dossierSource() == null ? null : chargeur.dossier(reprise.dossierSource());

        Societe societe = creation.societe();
        ParametresComptables comptabilite = creation.comptabilite();
        ParametresTva tva = creation.tva();
        if (source != null && reprise.parametres()) {
            comptabilite = source.comptabilite();
            tva = source.tva();
        }
        if (source != null && reprise.expert()) {
            Societe s = source.societe();
            societe = new Societe(societe.raisonSociale(), societe.formeJuridique(), societe.capital(), societe.rcs(),
                    societe.siret(), societe.codeApe(), societe.adresse(), societe.codePostal(), societe.ville(),
                    societe.telephone(), societe.email(), s.expertNom(), s.expertEmail(), s.expertTelephone());
        }
        Dossier dossier = Dossier.creer(societe, comptabilite, tva, creation.demonstration());
        String empreinte = source != null && reprise.motDePasse()
                ? dossiers.motDePasse(source.id()).orElse(null)
                : (creation.motDePasse() == null || creation.motDePasse().isBlank() ? null : hacheur.hacher(creation.motDePasse()));

        transactions.executer(() -> {
            dossiers.creer(dossier);
            dossiers.enregistrerExercice(dossier.id(), exercice);
            if (empreinte != null) {
                dossiers.definirMotDePasse(dossier.id(), empreinte);
            }
            if (source == null) {
                initialiser(dossier, creation.modele() == null ? ModelePlanComptable.PCG : creation.modele());
            } else {
                reprendre(source, dossier, reprise);
            }
        });
        return chargeur.dossier(dossier.id());
    }

    private void initialiser(Dossier dossier, ModelePlanComptable modele) {
        List<Compte> plan = new ArrayList<>(modele.comptes());
        ajouterCompteAttente(dossier, plan);
        comptes.enregistrerAbsents(dossier.id(), plan);
        Journal.usuels().forEach(j -> journaux.enregistrer(dossier.id(), j));
        ModePaiement.usuels().forEach(m -> journaux.enregistrerMode(dossier.id(), m));
    }

    private void reprendre(Dossier source, Dossier dossier, Reprise reprise) {
        List<Compte> plan = new ArrayList<>();
        for (Compte compte : comptes.tousParNumero(source.id())) {
            CategorieCompte categorie = compte.categorie();
            if (categorie == CategorieCompte.CLIENT && !compte.numero().valeur().equals(COLLECTIF_CLIENTS)) {
                continue;
            }
            if (categorie == CategorieCompte.FOURNISSEUR && !reprise.comptesFournisseurs()) {
                continue;
            }
            FicheBanque banque = compte.banque() == null ? null : FicheBanque.vierge();
            plan.add(new Compte(UUID.randomUUID(), compte.numero(), compte.libelle(), compte.options(),
                    compte.tiers(), banque, compte.tva()));
        }
        ajouterCompteAttente(dossier, plan);
        comptes.enregistrerAbsents(dossier.id(), plan);
        for (Journal j : journaux.tous(source.id())) {
            boolean contrepartieReprise = j.contrepartie() == null
                    || plan.stream().anyMatch(c -> c.numero().equals(j.contrepartie()));
            journaux.enregistrer(dossier.id(), new Journal(j.code(), j.libelle(), j.type(),
                    contrepartieReprise ? j.contrepartie() : null, j.numerotationAuto(), 1, j.controleDoublons()));
        }
        journaux.modes(source.id()).forEach(m -> journaux.enregistrerMode(dossier.id(), m));
        if (reprise.parametres()) {
            analytique.tous(source.id()).forEach(c -> analytique.enregistrer(dossier.id(), c));
        }
    }

    private static void ajouterCompteAttente(Dossier dossier, List<Compte> plan) {
        var attente = dossier.comptabilite().compteAttente();
        if (plan.stream().noneMatch(c -> c.numero().equals(attente))) {
            plan.add(Compte.ouvrir(attente, "Compte d'attente"));
        }
    }

    @Override
    public Dossier modifier(UUID dossierId, Modification modification) {
        Dossier dossier = chargeur.dossier(dossierId);
        if (modification.societe() == null) {
            throw new RegleMetierException("Les coordonnées de la société sont obligatoires");
        }
        Dossier modifie = dossier.modifier(modification.societe(), modification.comptabilite(), modification.tva());
        transactions.executer(() -> {
            var attente = modifie.comptabilite().compteAttente();
            if (!comptes.existe(dossierId, attente)) {
                comptes.enregistrer(dossierId, Compte.ouvrir(attente, "Compte d'attente"));
            }
            dossiers.modifier(modifie);
        });
        return chargeur.dossier(dossierId);
    }

    @Override
    public void supprimer(UUID dossierId) {
        chargeur.dossier(dossierId);
        dossiers.supprimer(dossierId);
    }

    @Override
    public boolean estProtege(UUID dossierId) {
        return dossiers.motDePasse(dossierId).isPresent();
    }

    @Override
    public void verifierMotDePasse(UUID dossierId, String motDePasse) {
        chargeur.dossier(dossierId);
        String empreinte = dossiers.motDePasse(dossierId).orElse(null);
        if (empreinte != null && (motDePasse == null || !hacheur.verifier(motDePasse, empreinte))) {
            throw new AccesRefuseException("Mot de passe du dossier incorrect");
        }
    }

    @Override
    public void changerMotDePasse(UUID dossierId, String ancien, String nouveau) {
        verifierMotDePasse(dossierId, ancien);
        if (nouveau != null && !nouveau.isBlank() && nouveau.length() < 6) {
            throw new RegleMetierException("Le mot de passe compte au moins six caractères");
        }
        dossiers.definirMotDePasse(dossierId, nouveau == null || nouveau.isBlank() ? null : hacheur.hacher(nouveau));
    }

    @Override
    public List<Exercice> exercices(UUID dossierId) {
        chargeur.dossier(dossierId);
        return chargeur.exercices(dossierId);
    }

    @Override
    public Exercice ouvrirExerciceSuivant(UUID dossierId) {
        List<Exercice> exercices = exercices(dossierId);
        if (exercices.isEmpty()) {
            throw new RegleMetierException("Le dossier n'a aucun exercice");
        }
        long ouverts = exercices.stream().filter(e -> !e.cloture()).count();
        if (ouverts >= 2) {
            throw new RegleMetierException("Deux exercices sont déjà ouverts : clôturez le plus ancien d'abord");
        }
        Exercice suivant = exercices.getLast().suivant();
        dossiers.enregistrerExercice(dossierId, suivant);
        return suivant;
    }

    @Override
    public byte[] sauvegarder(UUID dossierId) {
        chargeur.dossier(dossierId);
        return sauvegarde.exporter(dossierId);
    }

    @Override
    public Dossier restaurer(byte[] contenu, String nouvelleRaisonSociale) {
        if (contenu == null || contenu.length == 0) {
            throw new RegleMetierException("Fichier de sauvegarde vide");
        }
        UUID id = UUID.randomUUID();
        transactions.executer(() -> sauvegarde.restaurer(contenu, id, nouvelleRaisonSociale));
        return chargeur.dossier(id);
    }
}
