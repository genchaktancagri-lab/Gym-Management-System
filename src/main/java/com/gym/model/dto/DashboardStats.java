package com.gym.model.dto;

import com.gym.model.Member;
import com.gym.model.Trainer;

import java.util.List;
import java.util.Map;

public class DashboardStats {

    private int totalMembers;
    private int femaleMembers;
    private int maleMembers;
    private int totalTrainers;
    private int femaleTrainers;
    private int maleTrainers;
    private int expiringSoonCount;
    private int expiredCount;
    private double totalRevenue;
    private int campaignMemberCount;
    private double femalePercentage;
    private double malePercentage;
    private Map<String, Integer> bmiDistribution;
    private List<Trainer> trainers;
    private List<Member> expiringMembers;

    public int getTotalMembers() {
        return totalMembers;
    }

    public void setTotalMembers(int totalMembers) {
        this.totalMembers = totalMembers;
    }

    public int getFemaleMembers() {
        return femaleMembers;
    }

    public void setFemaleMembers(int femaleMembers) {
        this.femaleMembers = femaleMembers;
    }

    public int getMaleMembers() {
        return maleMembers;
    }

    public void setMaleMembers(int maleMembers) {
        this.maleMembers = maleMembers;
    }

    public int getTotalTrainers() {
        return totalTrainers;
    }

    public void setTotalTrainers(int totalTrainers) {
        this.totalTrainers = totalTrainers;
    }

    public int getFemaleTrainers() {
        return femaleTrainers;
    }

    public void setFemaleTrainers(int femaleTrainers) {
        this.femaleTrainers = femaleTrainers;
    }

    public int getMaleTrainers() {
        return maleTrainers;
    }

    public void setMaleTrainers(int maleTrainers) {
        this.maleTrainers = maleTrainers;
    }

    public int getExpiringSoonCount() {
        return expiringSoonCount;
    }

    public void setExpiringSoonCount(int expiringSoonCount) {
        this.expiringSoonCount = expiringSoonCount;
    }

    public int getExpiredCount() {
        return expiredCount;
    }

    public void setExpiredCount(int expiredCount) {
        this.expiredCount = expiredCount;
    }

    public double getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(double totalRevenue) {
        this.totalRevenue = totalRevenue;
    }

    public int getCampaignMemberCount() {
        return campaignMemberCount;
    }

    public void setCampaignMemberCount(int campaignMemberCount) {
        this.campaignMemberCount = campaignMemberCount;
    }

    public double getFemalePercentage() {
        return femalePercentage;
    }

    public void setFemalePercentage(double femalePercentage) {
        this.femalePercentage = femalePercentage;
    }

    public double getMalePercentage() {
        return malePercentage;
    }

    public void setMalePercentage(double malePercentage) {
        this.malePercentage = malePercentage;
    }

    public Map<String, Integer> getBmiDistribution() {
        return bmiDistribution;
    }

    public void setBmiDistribution(Map<String, Integer> bmiDistribution) {
        this.bmiDistribution = bmiDistribution;
    }

    public List<Trainer> getTrainers() {
        return trainers;
    }

    public void setTrainers(List<Trainer> trainers) {
        this.trainers = trainers;
    }

    public List<Member> getExpiringMembers() {
        return expiringMembers;
    }

    public void setExpiringMembers(List<Member> expiringMembers) {
        this.expiringMembers = expiringMembers;
    }
}
