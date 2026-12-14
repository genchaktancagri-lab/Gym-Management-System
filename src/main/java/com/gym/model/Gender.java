package com.gym.model;

import java.util.Locale;

public enum Gender {
    KADIN("Kadın"),
    ERKEK("Erkek");

    private final String displayName;

    Gender(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Gender fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Cinsiyet alanı boş bırakılamaz.");
        }
        String normalized = value.trim().toUpperCase(Locale.ENGLISH)
                .replace("İ", "I")
                .replace("I\u0307", "I");
        if (normalized.equals("KADIN") || normalized.equals("FEMALE") || normalized.equals("K") || normalized.equals("F")) {
            return KADIN;
        }
        if (normalized.equals("ERKEK") || normalized.equals("MALE") || normalized.equals("E") || normalized.equals("M")) {
            return ERKEK;
        }
        throw new IllegalArgumentException("Geçersiz cinsiyet değeri: " + value + " (Kadın veya Erkek olmalı)");
    }
}
