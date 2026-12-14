package com.gym.model;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;

/**
 * Üye (Member) ve Antrenör (Trainer) sınıflarının türediği soyut (abstract) üst sınıf.
 * Kalıtım (Inheritance) ve kapsülleme (Encapsulation) ilkelerini uygular.
 */
public abstract class Person {

    public static final ZoneId SYSTEM_ZONE = ZoneId.of("Europe/Istanbul");

    private Long id;
    private String firstName;
    private String lastName;
    private String gender; // KADIN veya ERKEK
    private LocalDate birthDate;
    private String phone;
    private String photoData; // Base64 sıkıştırılmış profil fotoğrafı (opsiyonel)

    protected Person() {
    }

    protected Person(Long id, String firstName, String lastName, String gender, LocalDate birthDate, String phone) {
        this.id = id;
        this.firstName = firstName;
        this.lastName = lastName;
        this.gender = gender;
        this.birthDate = birthDate;
        this.phone = phone;
    }

    public abstract String getRoleLabel();

    public String getFullName() {
        String f = firstName == null ? "" : firstName.trim();
        String l = lastName == null ? "" : lastName.trim();
        return (f + " " + l).trim();
    }

    public Integer getAge() {
        if (birthDate == null) {
            return null;
        }
        int years = Period.between(birthDate, LocalDate.now(SYSTEM_ZONE)).getYears();
        return Math.max(0, years);
    }

    public String getGenderLabel() {
        if (gender == null) {
            return "";
        }
        return "KADIN".equalsIgnoreCase(gender) ? "Kadın" : "Erkek";
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getPhotoData() {
        return photoData;
    }

    public void setPhotoData(String photoData) {
        this.photoData = photoData;
    }
}
