package com.macompta.application.port.in;

/** Fichier produit par un cas d'usage, à télécharger tel quel. */
public record Fichier(String nom, String type, byte[] contenu) {
}
