package com.gym.model.dto;

import com.gym.model.Member;
import com.gym.model.WorkoutProgram;

public class MemberProgramDetail {

    private Member member;
    private WorkoutProgram program;
    private int estimatedDailyCalories;
    private int recommendedProteinGrams;
    private double recommendedWaterLiters;
    private double idealWeightMinKg;
    private double idealWeightMaxKg;

    public Member getMember() {
        return member;
    }

    public void setMember(Member member) {
        this.member = member;
    }

    public WorkoutProgram getProgram() {
        return program;
    }

    public void setProgram(WorkoutProgram program) {
        this.program = program;
    }

    public int getEstimatedDailyCalories() {
        return estimatedDailyCalories;
    }

    public void setEstimatedDailyCalories(int estimatedDailyCalories) {
        this.estimatedDailyCalories = estimatedDailyCalories;
    }

    public int getRecommendedProteinGrams() {
        return recommendedProteinGrams;
    }

    public void setRecommendedProteinGrams(int recommendedProteinGrams) {
        this.recommendedProteinGrams = recommendedProteinGrams;
    }

    public double getRecommendedWaterLiters() {
        return recommendedWaterLiters;
    }

    public void setRecommendedWaterLiters(double recommendedWaterLiters) {
        this.recommendedWaterLiters = recommendedWaterLiters;
    }

    public double getIdealWeightMinKg() {
        return idealWeightMinKg;
    }

    public void setIdealWeightMinKg(double idealWeightMinKg) {
        this.idealWeightMinKg = idealWeightMinKg;
    }

    public double getIdealWeightMaxKg() {
        return idealWeightMaxKg;
    }

    public void setIdealWeightMaxKg(double idealWeightMaxKg) {
        this.idealWeightMaxKg = idealWeightMaxKg;
    }
}
