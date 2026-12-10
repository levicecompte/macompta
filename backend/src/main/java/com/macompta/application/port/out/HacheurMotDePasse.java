package com.macompta.application.port.out;

/** Port sortant : empreinte lente et salée d'un mot de passe de dossier (DOS-05). */
public interface HacheurMotDePasse {

    String hacher(String motDePasse);

    boolean verifier(String motDePasse, String empreinte);
}
