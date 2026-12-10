package com.macompta.application.echange;

/** Formats de relevé bancaire acceptés à l'import (CPT-13, BQ-04). */
public enum FormatReleve {
    /** Texte à colonnes paramétrable. */
    CSV,
    /** QIF avec dates françaises (JJ/MM/AAAA). */
    QIF_FR,
    /** QIF avec dates américaines (MM/JJ/AAAA). */
    QIF_US,
    OFX,
    /** Relevé CFONB 120 caractères. */
    CFONB
}
