package com.macompta.application.port.in;

import com.macompta.domain.model.Compte;
import com.macompta.domain.model.FicheBanque;
import com.macompta.domain.model.FicheTiers;
import com.macompta.domain.model.FicheTva;
import com.macompta.domain.model.OptionsCompte;
import com.macompta.domain.etat.ConsultationCompte;

import java.util.List;
import java.util.UUID;

/** Port entrant : plan de comptes (module 3.2, CPT-01 à CPT-08). */
public interface PlanComptableUseCase {

    List<Compte> lister(UUID dossierId);

    Compte consulter(UUID dossierId, String numero);

    Compte ouvrir(UUID dossierId, Fiche fiche);

    Compte modifier(UUID dossierId, String numero, Fiche fiche);

    /** Refusé si le compte est mouvementé ou sert de contrepartie à un journal. */
    void supprimer(UUID dossierId, String numero);

    /** Cumuls mensuels, soldes des exercices N à N-10 et soldes bancaires (CPT-07, CPT-08). */
    ConsultationCompte consultation(UUID dossierId, String numero, UUID exerciceId);

    record Fiche(String numero, String libelle, OptionsCompte options, FicheTiers tiers, FicheBanque banque, FicheTva tva) {

        public Fiche(String numero, String libelle) {
            this(numero, libelle, null, null, null, null);
        }
    }
}
