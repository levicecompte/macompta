package com.macompta.domain.model;

/**
 * Cycle de vie d'une écriture (section 4.3) : brouillard et simulation restent modifiables
 * (RG-04) ; la validation est définitive et attribue le numéro de mouvement (RG-05).
 */
public enum StatutEcriture {
    BROUILLARD,
    SIMULATION,
    VALIDEE;

    public boolean estModifiable() {
        return this != VALIDEE;
    }
}
