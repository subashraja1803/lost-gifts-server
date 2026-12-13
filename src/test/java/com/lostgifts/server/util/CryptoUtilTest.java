package com.lostgifts.server.util;

import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class CryptoUtilTest {

    private static final String TEST_KEY = "my-super-secret-crypto-key";

    @Test
    void decryptPasswordSupportsOpenSslSaltedCryptoJsFormat() throws Exception {
        String plain = "P@ssw0rd!123";
        String payload = encryptLikeCryptoJsPassphrase(plain, TEST_KEY);

        String decrypted = CryptoUtil.decryptPassword(payload, TEST_KEY);
        assertEquals(plain, decrypted);
    }

    @Test
    void decryptPasswordSupportsRawAesCbcWithHexIvFallback() throws Exception {
        String plain = "AnotherSecret456";
        byte[] keyBytes = MessageDigest.getInstance("SHA-256")
                .digest(TEST_KEY.getBytes(StandardCharsets.UTF_8));
        byte[] iv = new byte[16];
        new SecureRandom().nextBytes(iv);

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(keyBytes, "AES"), new IvParameterSpec(iv));
        byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));

        String payload = Base64.getEncoder().encodeToString(encrypted) + "_" + bytesToHex(iv);
        assertEquals(plain, CryptoUtil.decryptPassword(payload, TEST_KEY));
    }

    @Test
    void decryptPasswordRejectsBlankOrMissingKey() {
        assertThrows(IllegalArgumentException.class, () -> CryptoUtil.decryptPassword("   ", TEST_KEY));
        assertThrows(IllegalStateException.class, () -> CryptoUtil.decryptPassword("abc_def", ""));
    }

    public static String encryptLikeCryptoJsPassphrase(String plainText, String passphrase) throws Exception {
        byte[] salt = new byte[8];
        new SecureRandom().nextBytes(salt);

        MessageDigest md5 = MessageDigest.getInstance("MD5");
        byte[] keyAndIv = new byte[48];
        byte[] prev = new byte[0];
        int offset = 0;
        byte[] passBytes = passphrase.getBytes(StandardCharsets.UTF_8);
        while (offset < 48) {
            md5.reset();
            md5.update(prev);
            md5.update(passBytes);
            md5.update(salt);
            prev = md5.digest();
            int len = Math.min(prev.length, 48 - offset);
            System.arraycopy(prev, 0, keyAndIv, offset, len);
            offset += len;
        }

        byte[] key = Arrays.copyOfRange(keyAndIv, 0, 32);
        byte[] iv = Arrays.copyOfRange(keyAndIv, 32, 48);

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
        byte[] cipherBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

        byte[] prefix = "Salted__".getBytes(StandardCharsets.US_ASCII);
        byte[] combined = new byte[prefix.length + salt.length + cipherBytes.length];
        System.arraycopy(prefix, 0, combined, 0, prefix.length);
        System.arraycopy(salt, 0, combined, prefix.length, salt.length);
        System.arraycopy(cipherBytes, 0, combined, prefix.length + salt.length, cipherBytes.length);

        byte[] frontendRandomIv = new byte[16];
        new SecureRandom().nextBytes(frontendRandomIv);
        return Base64.getEncoder().encodeToString(combined) + "_" + bytesToHex(frontendRandomIv);
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
