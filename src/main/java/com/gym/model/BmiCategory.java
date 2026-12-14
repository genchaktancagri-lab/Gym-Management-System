package com.gym.model;

public enum BmiCategory {
    UNDERWEIGHT("Zayıf", "< 18.5", "Kilo Alma & Kas Kütlesi (Bulking)"),
    NORMAL("Normal", "18.5 - 24.9", "Form Koruma & Atletik Fit"),
    OVERWEIGHT("Fazla Kilolu", "25.0 - 29.9", "Yağ Yakımı & Kondisyon"),
    OBESE("Obezite", ">= 30.0", "Düşük Etkili Kardiyo & Başlangıç Destek");

    private final String label;
    private final String rangeText;
    private final String recommendedFocus;

    BmiCategory(String label, String rangeText, String recommendedFocus) {
        this.label = label;
        this.rangeText = rangeText;
        this.recommendedFocus = recommendedFocus;
    }

    public String getLabel() {
        return label;
    }

    public String getRangeText() {
        return rangeText;
    }

    public String getRecommendedFocus() {
        return recommendedFocus;
    }

    public static BmiCategory fromBmi(double bmi) {
        if (bmi < 18.5) {
            return UNDERWEIGHT;
        } else if (bmi < 25.0) {
            return NORMAL;
        } else if (bmi < 30.0) {
            return OVERWEIGHT;
        } else {
            return OBESE;
        }
    }
}
