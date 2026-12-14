package com.gym.model.dto;

import java.time.LocalDate;

public class MemberRequest {

    private String firstName;
    private String lastName;
    private LocalDate birthDate;
    private String gender; // KADIN veya ERKEK
    private Double heightCm;
    private Double weightKg;
    private String phone;
    private Integer membershipMonths; // 1, 3, 6, 12
    private String campaignCode; // STANDARD, CAMP_3_PLUS_1, CAMP_6_PLUS_2, STUDENT, STUDENT_3_PLUS_1, EARLY_BIRD
    private LocalDate registrationDate;
    private String trainerPreference; // SAME_GENDER veya ANY
    private Long trainerId; // Opsiyonel: düzenleme ekranında manuel antrenör değişikliği için
    private Boolean autoAssignTrainer; // Düzenlemede yeniden otomatik atama istenirse
    private String photoData; // Opsiyonel Base64 fotoğraf
    private String password;  // Opsiyonel: üye giriş şifresi (boşsa varsayılan 123456)
    private String paymentMethod; // CARD veya CASH
    private String cardHolderName;
    private String cardNumber;
    private String cardExpiry;
    private String cardCvv;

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

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public Double getHeightCm() {
        return heightCm;
    }

    public void setHeightCm(Double heightCm) {
        this.heightCm = heightCm;
    }

    public Double getWeightKg() {
        return weightKg;
    }

    public void setWeightKg(Double weightKg) {
        this.weightKg = weightKg;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Integer getMembershipMonths() {
        return membershipMonths;
    }

    public void setMembershipMonths(Integer membershipMonths) {
        this.membershipMonths = membershipMonths;
    }

    public String getCampaignCode() {
        return campaignCode;
    }

    public void setCampaignCode(String campaignCode) {
        this.campaignCode = campaignCode;
    }

    public LocalDate getRegistrationDate() {
        return registrationDate;
    }

    public void setRegistrationDate(LocalDate registrationDate) {
        this.registrationDate = registrationDate;
    }

    public String getTrainerPreference() {
        return trainerPreference;
    }

    public void setTrainerPreference(String trainerPreference) {
        this.trainerPreference = trainerPreference;
    }

    public Long getTrainerId() {
        return trainerId;
    }

    public void setTrainerId(Long trainerId) {
        this.trainerId = trainerId;
    }

    public Boolean getAutoAssignTrainer() {
        return autoAssignTrainer;
    }

    public void setAutoAssignTrainer(Boolean autoAssignTrainer) {
        this.autoAssignTrainer = autoAssignTrainer;
    }

    public String getPhotoData() {
        return photoData;
    }

    public void setPhotoData(String photoData) {
        this.photoData = photoData;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getCardHolderName() {
        return cardHolderName;
    }

    public void setCardHolderName(String cardHolderName) {
        this.cardHolderName = cardHolderName;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    public String getCardExpiry() {
        return cardExpiry;
    }

    public void setCardExpiry(String cardExpiry) {
        this.cardExpiry = cardExpiry;
    }

    public String getCardCvv() {
        return cardCvv;
    }

    public void setCardCvv(String cardCvv) {
        this.cardCvv = cardCvv;
    }
}
