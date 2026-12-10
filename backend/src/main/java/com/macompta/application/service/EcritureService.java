package com.macompta.application.service;

import com.macompta.application.port.in.ListerEcrituresUseCase;
import com.macompta.application.port.in.SaisirEcritureUseCase;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.domain.exception.CompteInconnuException;
import com.macompta.domain.exception.RegleMetierException;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.LigneEcriture;
import com.macompta.domain.model.NumeroCompte;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public class EcritureService implements SaisirEcritureUseCase, ListerEcrituresUseCase {

    private final EcritureRepository ecritures;
    private final CompteRepository comptes;

    public EcritureService(EcritureRepository ecritures, CompteRepository comptes) {
        this.ecritures = Objects.requireNonNull(ecritures);
        this.comptes = Objects.requireNonNull(comptes);
    }

    @Override
    public Ecriture saisir(Commande commande) {
        if (commande.lignes() == null) {
            throw new RegleMetierException("Une écriture comporte au moins deux lignes");
        }
        List<LigneEcriture> lignes = commande.lignes().stream()
                .map(l -> new LigneEcriture(new NumeroCompte(l.compte()), l.debit(), l.credit()))
                .toList();
        Ecriture ecriture = Ecriture.saisir(commande.date(), commande.journal(), commande.libelle(), lignes);

        List<NumeroCompte> mouvementes = ecriture.comptesMouvementes();
        Set<NumeroCompte> existants = comptes.existantsParmi(mouvementes);
        List<NumeroCompte> inconnus = mouvementes.stream().filter(n -> !existants.contains(n)).toList();
        if (!inconnus.isEmpty()) {
            throw new CompteInconnuException(inconnus);
        }
        return ecritures.enregistrer(ecriture);
    }

    @Override
    public List<Ecriture> lister() {
        return ecritures.toutesRecentesDabord();
    }
}
