package com.gym.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Person soyut sınıfından türeyen Spor Salonu Üyesi varlık sınıfı.
 * Üyelik kalan günü, geçen günü ve durumu gerçek sistem tarihine (Europe/Istanbul) göre dinamik hesaplanır.
 */
public class Member extends Person {

    private double heightCm;
    private double weightKg;
    private int membershipMonths;
    private int bonusMonths;
    private String campaignCode;
    private String campaignName;
    private double basePrice;
    private double discountAmount;
    private double finalPrice;
    private String lastPaymentMethod; // CARD veya CASH

    private LocalDate registrationDate;
    private LocalDate expirationDate;
    private String storedStatus;

    private Long trainerId;
    private String trainerName;
    private String trainerGender;
    private String trainerPreference; // SAME_GENDER veya ANY

    private Long programId;
    private String programName;

    private double bmi;
    private String bmiCategory;
    private String trainerNote;
    private String customProgramJson;
    private LocalDateTime createdAt;

    public Member() {
        super();
    }

    @Override
    public String getRoleLabel() {
        return "Üye";
    }

    public int getTotalMonths() {
        return membershipMonths + bonusMonths;
    }

    public long getRemainingDays() {
        if (expirationDate == null) {
            return 0;
        }
        return ChronoUnit.DAYS.between(LocalDate.now(SYSTEM_ZONE), expirationDate);
    }

    public long getTotalMembershipDays() {
        if (registrationDate == null || expirationDate == null) {
            return 0;
        }
        return Math.max(1, ChronoUnit.DAYS.between(registrationDate, expirationDate));
    }

    public long getElapsedDays() {
        if (registrationDate == null) {
            return 0;
        }
        long elapsed = ChronoUnit.DAYS.between(registrationDate, LocalDate.now(SYSTEM_ZONE));
        return Math.max(0, Math.min(elapsed, getTotalMembershipDays()));
    }

    public double getMembershipProgressPercent() {
        long total = getTotalMembershipDays();
        if (total <= 0) {
            return 100.0;
        }
        long elapsed = getElapsedDays();
        return Math.min(100.0, Math.round((elapsed * 1000.0) / total) / 10.0);
    }

    public String getMembershipStatus() {
        LocalDate today = LocalDate.now(SYSTEM_ZONE);
        if (expirationDate != null && expirationDate.isBefore(today)) {
            return "EXPIRED";
        }
        if (registrationDate != null && registrationDate.isAfter(today)) {
            return "UPCOMING";
        }
        long days = getRemainingDays();
        if (days <= 14) {
            return "EXPIRING_SOON";
        }
        return "ACTIVE";
    }

    public String getMembershipStatusLabel() {
        return switch (getMembershipStatus()) {
            case "EXPIRED" -> "Süresi Doldu";
            case "UPCOMING" -> "Başlamadı";
            case "EXPIRING_SOON" -> "Yakında Bitecek";
            default -> "Aktif";
        };
    }

    public boolean isExpired() {
        return getRemainingDays() < 0;
    }

    public boolean isExpiringSoon() {
        long days = getRemainingDays();
        return days >= 0 && days <= 14;
    }

    public String getBmiCategoryLabel() {
        if (bmiCategory == null) {
            return "";
        }
        try {
            return BmiCategory.valueOf(bmiCategory).getLabel();
        } catch (IllegalArgumentException e) {
            return bmiCategory;
        }
    }

    public double getHeightCm() {
        return heightCm;
    }

    public void setHeightCm(double heightCm) {
        this.heightCm = heightCm;
    }

    public double getWeightKg() {
        return weightKg;
    }

    public void setWeightKg(double weightKg) {
        this.weightKg = weightKg;
    }

    public int getMembershipMonths() {
        return membershipMonths;
    }

    public void setMembershipMonths(int membershipMonths) {
        this.membershipMonths = membershipMonths;
    }

    public int getBonusMonths() {
        return bonusMonths;
    }

    public void setBonusMonths(int bonusMonths) {
        this.bonusMonths = bonusMonths;
    }

    public String getCampaignCode() {
        return campaignCode;
    }

    public void setCampaignCode(String campaignCode) {
        this.campaignCode = campaignCode;
    }

    public String getCampaignName() {
        return campaignName;
    }

    public void setCampaignName(String campaignName) {
        this.campaignName = campaignName;
    }

    public double getBasePrice() {
        return basePrice;
    }

    public void setBasePrice(double basePrice) {
        this.basePrice = basePrice;
    }

    public double getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(double discountAmount) {
        this.discountAmount = discountAmount;
    }

    public double getFinalPrice() {
        return finalPrice;
    }

    public void setFinalPrice(double finalPrice) {
        this.finalPrice = finalPrice;
    }

    public String getLastPaymentMethod() {
        return lastPaymentMethod != null ? lastPaymentMethod : "CASH";
    }

    public void setLastPaymentMethod(String lastPaymentMethod) {
        this.lastPaymentMethod = lastPaymentMethod;
    }

    public String getLastPaymentMethodLabel() {
        return "CARD".equalsIgnoreCase(lastPaymentMethod) ? "Kredi Kartı" : "Nakit";
    }

    public LocalDate getRegistrationDate() {
        return registrationDate;
    }

    public void setRegistrationDate(LocalDate registrationDate) {
        this.registrationDate = registrationDate;
    }

    public LocalDate getExpirationDate() {
        return expirationDate;
    }

    public void setExpirationDate(LocalDate expirationDate) {
        this.expirationDate = expirationDate;
    }

    public String getStoredStatus() {
        return storedStatus;
    }

    public void setStoredStatus(String storedStatus) {
        this.storedStatus = storedStatus;
    }

    public Long getTrainerId() {
        return trainerId;
    }

    public void setTrainerId(Long trainerId) {
        this.trainerId = trainerId;
    }

    public String getTrainerName() {
        return trainerName;
    }

    public void setTrainerName(String trainerName) {
        this.trainerName = trainerName;
    }

    public String getTrainerGender() {
        return trainerGender;
    }

    public void setTrainerGender(String trainerGender) {
        this.trainerGender = trainerGender;
    }

    public String getTrainerPreference() {
        return trainerPreference;
    }

    public void setTrainerPreference(String trainerPreference) {
        this.trainerPreference = trainerPreference;
    }

    public Long getProgramId() {
        return programId;
    }

    public void setProgramId(Long programId) {
        this.programId = programId;
    }

    public String getProgramName() {
        return programName;
    }

    public void setProgramName(String programName) {
        this.programName = programName;
    }

    public double getBmi() {
        return bmi;
    }

    public void setBmi(double bmi) {
        this.bmi = bmi;
    }

    public String getBmiCategory() {
        return bmiCategory;
    }

    public void setBmiCategory(String bmiCategory) {
        this.bmiCategory = bmiCategory;
    }

    public String getTrainerNote() {
        return trainerNote;
    }

    public void setTrainerNote(String trainerNote) {
        this.trainerNote = trainerNote;
    }

    public String getCustomProgramJson() {
        return customProgramJson;
    }

    public void setCustomProgramJson(String customProgramJson) {
        this.customProgramJson = customProgramJson;
    }

    public boolean isHasCustomProgram() {
        return customProgramJson != null && !customProgramJson.isBlank();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
