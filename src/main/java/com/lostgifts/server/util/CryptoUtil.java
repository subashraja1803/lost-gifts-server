package com.lostgifts.server.util;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;

/**
 * Decrypts payloads encrypted by CryptoJS on the frontend ({@code <base64>_<ivHex>}).
 */
public final class CryptoUtil {

    private static final byte[] OPENSSL_SALT_PREFIX = "Salted__".getBytes(StandardCharsets.US_ASCII);
    private static final int OPENSSL_SALT_LEN = 8;
    private static final int AES_KEY_LEN = 32;
    private static final int AES_IV_LEN = 16;

    private CryptoUtil() {
    }

    /**
     * Decrypts a CryptoJS-encrypted string formatted as {@code <ciphertextBase64>_<ivHex>}.
     */
    public static String decryptPassword(String encryptedPayload, String cryptoKey) {
        if (encryptedPayload == null || encryptedPayload.isBlank()) {
            throw new IllegalArgumentException("Encrypted password payload must not be empty");
        }
        if (cryptoKey == null || cryptoKey.isEmpty()) {
            throw new IllegalStateException("CRYPTO_KEY is not configured");
        }

        String[] parts = encryptedPayload.split("_", 2);
        String encryptedBase64 = parts[0];
        String ivHex = parts.length > 1 ? parts[1] : null;

        try {
            byte[] decoded = Base64.getDecoder().decode(encryptedBase64);
            if (isOpenSslSalted(decoded)) {
                return decryptOpenSslSalted(decoded, cryptoKey);
            }
            if (ivHex != null && ivHex.length() == AES_IV_LEN * 2) {
                return decryptRawAesCbc(decoded, cryptoKey, hexToBytes(ivHex));
            }
            throw new IllegalArgumentException("Unsupported encrypted password format");
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to decrypt password", ex);
        }
    }

    private static boolean isOpenSslSalted(byte[] decoded) {
        if (decoded.length <= OPENSSL_SALT_PREFIX.length + OPENSSL_SALT_LEN) {
            return false;
        }
        for (int i = 0; i < OPENSSL_SALT_PREFIX.length; i++) {
            if (decoded[i] != OPENSSL_SALT_PREFIX[i]) {
                return false;
            }
        }
        return true;
    }

    private static String decryptOpenSslSalted(byte[] decoded, String passphrase)
            throws GeneralSecurityException {
        byte[] salt = Arrays.copyOfRange(
                decoded,
                OPENSSL_SALT_PREFIX.length,
                OPENSSL_SALT_PREFIX.length + OPENSSL_SALT_LEN
        );
        byte[] cipherBytes = Arrays.copyOfRange(
                decoded,
                OPENSSL_SALT_PREFIX.length + OPENSSL_SALT_LEN,
                decoded.length
        );

        byte[] keyAndIv = evpBytesToKeyMd5(
                passphrase.getBytes(StandardCharsets.UTF_8),
                salt,
                AES_KEY_LEN + AES_IV_LEN
        );
        byte[] key = Arrays.copyOfRange(keyAndIv, 0, AES_KEY_LEN);
        byte[] iv = Arrays.copyOfRange(keyAndIv, AES_KEY_LEN, AES_KEY_LEN + AES_IV_LEN);

        return aesCbcDecrypt(cipherBytes, key, iv);
    }

    private static String decryptRawAesCbc(byte[] cipherBytes, String cryptoKey, byte[] iv)
            throws GeneralSecurityException {
        byte[] rawKey = cryptoKey.getBytes(StandardCharsets.UTF_8);
        byte[] aesKey;
        if (rawKey.length == 16 || rawKey.length == 24 || rawKey.length == 32) {
            aesKey = rawKey;
        } else {
            aesKey = MessageDigest.getInstance("SHA-256").digest(rawKey);
        }
        return aesCbcDecrypt(cipherBytes, aesKey, iv);
    }

    private static String aesCbcDecrypt(byte[] cipherBytes, byte[] key, byte[] iv)
            throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
        byte[] plainBytes = cipher.doFinal(cipherBytes);
        return new String(plainBytes, StandardCharsets.UTF_8);
    }

    /**
     * OpenSSL EVP_BytesToKey compatible key derivation using MD5 (1 iteration).
     */
    private static byte[] evpBytesToKeyMd5(byte[] password, byte[] salt, int targetLen)
            throws GeneralSecurityException {
        MessageDigest md5 = MessageDigest.getInstance("MD5");
        byte[] result = new byte[targetLen];
        byte[] prevBlock = new byte[0];
        int offset = 0;

        while (offset < targetLen) {
            md5.reset();
            md5.update(prevBlock);
            md5.update(password);
            md5.update(salt);
            prevBlock = md5.digest();

            int copyLen = Math.min(prevBlock.length, targetLen - offset);
            System.arraycopy(prevBlock, 0, result, offset, copyLen);
            offset += copyLen;
        }
        return result;
    }

    private static byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] bytes = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            int high = Character.digit(hex.charAt(i), 16);
            int low = Character.digit(hex.charAt(i + 1), 16);
            if (high < 0 || low < 0) {
                throw new IllegalArgumentException("Invalid hex IV");
            }
            bytes[i / 2] = (byte) ((high << 4) + low);
        }
        return bytes;
    }
}
