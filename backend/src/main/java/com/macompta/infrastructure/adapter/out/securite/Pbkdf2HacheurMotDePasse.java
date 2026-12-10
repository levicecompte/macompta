package com.macompta.infrastructure.adapter.out.securite;

import com.macompta.application.port.out.HacheurMotDePasse;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Empreinte PBKDF2-HMAC-SHA256 salée (recommandation OWASP : 600 000 itérations), stockée sous la
 * forme {@code pbkdf2-sha256$iterations$sel$empreinte} pour pouvoir relever le coût plus tard.
 */
@Component
class Pbkdf2HacheurMotDePasse implements HacheurMotDePasse {

    private static final String ALGORITHME = "PBKDF2WithHmacSHA256";
    private static final String PREFIXE = "pbkdf2-sha256";
    private static final int ITERATIONS = 600_000;
    private static final int LONGUEUR_SEL = 16;
    private static final int LONGUEUR_CLE_BITS = 256;

    private final SecureRandom aleatoire = new SecureRandom();

    @Override
    public String hacher(String motDePasse) {
        byte[] sel = new byte[LONGUEUR_SEL];
        aleatoire.nextBytes(sel);
        byte[] empreinte = deriver(motDePasse, sel, ITERATIONS);
        Base64.Encoder base64 = Base64.getEncoder().withoutPadding();
        return PREFIXE + "$" + ITERATIONS + "$" + base64.encodeToString(sel) + "$" + base64.encodeToString(empreinte);
    }

    @Override
    public boolean verifier(String motDePasse, String empreinte) {
        if (motDePasse == null || empreinte == null) {
            return false;
        }
        String[] parties = empreinte.split("\\$");
        if (parties.length != 4 || !parties[0].equals(PREFIXE)) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parties[1]);
            byte[] sel = Base64.getDecoder().decode(parties[2]);
            byte[] attendue = Base64.getDecoder().decode(parties[3]);
            return MessageDigest.isEqual(attendue, deriver(motDePasse, sel, iterations));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] deriver(String motDePasse, byte[] sel, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(motDePasse.toCharArray(), sel, iterations, LONGUEUR_CLE_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHME).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 indisponible", e);
        } finally {
            spec.clearPassword();
        }
    }
}
