package com.gym.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Person soyut sınıfından türeyen Antrenör varlık sınıfı.
 * Deneyim yılına göre otomatik rozet (badge) ve seviye hesaplaması içerir.
 */
public class Trainer extends Person {

    private String specialty;
    private int experienceYears;
    private int maxCapacity;
    private int currentMemberCount;
    private LocalDateTime createdAt;

    public Trainer() {
        super();
    }

    public Trainer(Long id, String firstName, String lastName, String gender, LocalDate birthDate,
                   String phone, String specialty, int experienceYears, int maxCapacity) {
        super(id, firstName, lastName, gender, birthDate, phone);
        this.specialty = specialty;
        this.experienceYears = experienceYears;
        this.maxCapacity = maxCapacity;
    }

    @Override
    public String getRoleLabel() {
        return "Antrenör";
    }

    public String getExperienceTier() {
        if (experienceYears >= 10) {
            return "MASTER";
        } else if (experienceYears >= 5) {
            return "SENIOR";
        } else if (experienceYears >= 2) {
            return "EXPERIENCED";
        } else {
            return "ROOKIE";
        }
    }

    public String getExperienceBadge() {
        return switch (getExperienceTier()) {
            case "MASTER" -> "Master Uzman";
            case "SENIOR" -> "Kıdemli Antrenör";
            case "EXPERIENCED" -> "Deneyimli";
            default -> "Yeni Nesil";
        };
    }

    public int getRemainingCapacity() {
        return Math.max(0, maxCapacity - currentMemberCount);
    }

    public boolean isAvailable() {
        return currentMemberCount < maxCapacity;
    }

    public double getOccupancyRate() {
        if (maxCapacity <= 0) {
            return 100.0;
        }
        return Math.min(100.0, Math.round((currentMemberCount * 1000.0) / maxCapacity) / 10.0);
    }

    public String getSpecialty() {
        return specialty;
    }

    public void setSpecialty(String specialty) {
        this.specialty = specialty;
    }

    public int getExperienceYears() {
        return experienceYears;
    }

    public void setExperienceYears(int experienceYears) {
        this.experienceYears = experienceYears;
    }

    public int getMaxCapacity() {
        return maxCapacity;
    }

    public void setMaxCapacity(int maxCapacity) {
        this.maxCapacity = maxCapacity;
    }

    public int getCurrentMemberCount() {
        return currentMemberCount;
    }

    public void setCurrentMemberCount(int currentMemberCount) {
        this.currentMemberCount = currentMemberCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
