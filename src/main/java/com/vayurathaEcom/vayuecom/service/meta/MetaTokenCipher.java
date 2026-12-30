package com.vayurathaEcom.vayuecom.service.meta;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/** Keeps the Facebook token unreadable in the database and its backups. The key comes from JWT_SECRET, so a new secret means typing the token again. */
@Component
class MetaTokenCipher {

    private static final int IV = 12;
    private final SecretKeySpec key;

    MetaTokenCipher(@Value("${jwt.secret}") String secret) throws Exception {
        key = new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(("meta-token:" + secret).getBytes(StandardCharsets.UTF_8)), "AES");
    }

    String lock(String token) {
        try {
            byte[] iv = new byte[IV];
            new SecureRandom().nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] body = c.doFinal(token.getBytes(StandardCharsets.UTF_8));
            byte[] all = Arrays.copyOf(iv, IV + body.length);
            System.arraycopy(body, 0, all, IV, body.length);
            return Base64.getEncoder().encodeToString(all);
        } catch (Exception e) {
            throw new IllegalStateException("The token could not be saved", e);
        }
    }

    String open(String locked) {
        try {
            byte[] all = Base64.getDecoder().decode(locked);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, all, 0, IV));
            return new String(c.doFinal(all, IV, all.length - IV), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new MetaException("The saved token can't be read any more. Please enter it again");
        }
    }
}
