package com.gym.model;

import java.time.LocalDateTime;

/**
 * Üyelik kayıt, yükseltme ve düşürme işlemlerine ait ödeme kaydı varlığı.
 */
public class Payment {

    private Long id;
    private Long memberId;
    private String memberName;
    private String packageName;
    private int membershipMonths;
    private String campaignCode;
    private String transactionType; // NEW_REGISTRATION, UPGRADE, DOWNGRADE
    private double amount;
    private String paymentMethod; // CARD, CASH
    private String cardHolderName;
    private String cardLast4;
    private LocalDateTime createdAt;

    public Payment() {
    }

    public String getTransactionTypeLabel() {
        if (transactionType == null) {
            return "Yeni Kayıt";
        }
        return switch (transactionType.toUpperCase()) {
            case "UPGRADE" -> "Yükseltme";
            case "DOWNGRADE" -> "Düşürme";
            default -> "Yeni Kayıt";
        };
    }

    public String getPaymentMethodLabel() {
        if ("CARD".equalsIgnoreCase(paymentMethod)) {
            return "Kredi Kartı";
        }
        return "Nakit";
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public String getMemberName() {
        return memberName;
    }

    public void setMemberName(String memberName) {
        this.memberName = memberName;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public int getMembershipMonths() {
        return membershipMonths;
    }

    public void setMembershipMonths(int membershipMonths) {
        this.membershipMonths = membershipMonths;
    }

    public String getCampaignCode() {
        return campaignCode;
    }

    public void setCampaignCode(String campaignCode) {
        this.campaignCode = campaignCode;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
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

    public String getCardLast4() {
        return cardLast4;
    }

    public void setCardLast4(String cardLast4) {
        this.cardLast4 = cardLast4;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
