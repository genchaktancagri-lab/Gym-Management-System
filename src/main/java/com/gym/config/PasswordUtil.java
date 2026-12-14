package com.gym.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Şifre özetleme (SHA-256) ve telefon numarası normalleştirme yardımcı sınıfı.
 */
public final class PasswordUtil {

    private static final String SALT = "PulseFitPro#2026!Salt";
    public static final String DEFAULT_USER_PASSWORD = "123456";
    public static final String DEFAULT_ADMIN_PASSWORD = "admin123";

    private PasswordUtil() {
    }

    public static String hashPassword(String rawPassword) {
        if (rawPassword == null) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((SALT + rawPassword).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algoritması bulunamadı.", e);
        }
    }

    public static boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null || storedHash.isBlank()) {
            return false;
        }
        return hashPassword(rawPassword).equalsIgnoreCase(storedHash.trim());
    }

    /**
     * Telefon numarasındaki boşluk, tire, parantez gibi karakterleri temizler.
     */
    public static String normalizePhone(String phone) {
        if (phone == null) {
            return "";
        }
        return phone.replaceAll("[^0-9]", "");
    }
}
