package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.domain.model.Compte;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.LigneEcriture;
import com.macompta.domain.model.NumeroCompte;

import java.util.List;

/** Traduction modèle du domaine <-> entités JPA. Le domaine ignore tout de JPA. */
final class PersistenceMapper {

    private PersistenceMapper() {
    }

    static CompteJpaEntity versEntite(Compte compte) {
        return new CompteJpaEntity(compte.id(), compte.numero().valeur(), compte.libelle());
    }

    static Compte versDomaine(CompteJpaEntity entite) {
        return new Compte(entite.getId(), new NumeroCompte(entite.getNumero()), entite.getLibelle());
    }

    static EcritureJpaEntity versEntite(Ecriture ecriture) {
        EcritureJpaEntity entite = new EcritureJpaEntity(
                ecriture.id(), ecriture.date(), ecriture.journal(), ecriture.libelle());
        List<LigneEcriture> lignes = ecriture.lignes();
        for (int rang = 0; rang < lignes.size(); rang++) {
            LigneEcriture ligne = lignes.get(rang);
            entite.ajouterLigne(new LigneEcritureJpaEntity(
                    rang, ligne.compte().valeur(), ligne.debit(), ligne.credit()));
        }
        return entite;
    }

    static Ecriture versDomaine(EcritureJpaEntity entite) {
        List<LigneEcriture> lignes = entite.getLignes().stream()
                .map(l -> new LigneEcriture(new NumeroCompte(l.getCompteNumero()), l.getDebit(), l.getCredit()))
                .toList();
        return new Ecriture(entite.getId(), entite.getDateEcriture(), entite.getJournal(), entite.getLibelle(), lignes);
    }
}
