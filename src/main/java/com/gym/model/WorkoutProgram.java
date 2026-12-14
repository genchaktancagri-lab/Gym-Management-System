package com.gym.model;

/**
 * VKİ (BMI) kategorisine göre tanımlanan haftalık antrenman ve beslenme programı modeli.
 */
public class WorkoutProgram {

    private Long id;
    private String code;
    private String name;
    private String bmiCategory;
    private String bmiRange;
    private String goal;
    private String difficulty;
    private int daysPerWeek;
    private String weeklyPlanJson;
    private String nutritionAdvice;
    private String notes;
    private boolean custom;
    private Long trainerId;

    public WorkoutProgram() {
    }

    public WorkoutProgram(Long id, String code, String name, String bmiCategory, String bmiRange,
                          String goal, String difficulty, int daysPerWeek, String weeklyPlanJson,
                          String nutritionAdvice, String notes) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.bmiCategory = bmiCategory;
        this.bmiRange = bmiRange;
        this.goal = goal;
        this.difficulty = difficulty;
        this.daysPerWeek = daysPerWeek;
        this.weeklyPlanJson = weeklyPlanJson;
        this.nutritionAdvice = nutritionAdvice;
        this.notes = notes;
    }

    public String getBmiCategoryLabel() {
        if (bmiCategory == null) {
            return "";
        }
        if ("CUSTOM".equalsIgnoreCase(bmiCategory)) {
            return "Özel Program";
        }
        try {
            return BmiCategory.valueOf(bmiCategory).getLabel();
        } catch (IllegalArgumentException e) {
            return bmiCategory;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getBmiCategory() {
        return bmiCategory;
    }

    public void setBmiCategory(String bmiCategory) {
        this.bmiCategory = bmiCategory;
    }

    public String getBmiRange() {
        return bmiRange;
    }

    public void setBmiRange(String bmiRange) {
        this.bmiRange = bmiRange;
    }

    public String getGoal() {
        return goal;
    }

    public void setGoal(String goal) {
        this.goal = goal;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    public int getDaysPerWeek() {
        return daysPerWeek;
    }

    public void setDaysPerWeek(int daysPerWeek) {
        this.daysPerWeek = daysPerWeek;
    }

    public String getWeeklyPlanJson() {
        return weeklyPlanJson;
    }

    public void setWeeklyPlanJson(String weeklyPlanJson) {
        this.weeklyPlanJson = weeklyPlanJson;
    }

    public String getNutritionAdvice() {
        return nutritionAdvice;
    }

    public void setNutritionAdvice(String nutritionAdvice) {
        this.nutritionAdvice = nutritionAdvice;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public boolean isCustom() {
        return custom;
    }

    public void setCustom(boolean custom) {
        this.custom = custom;
    }

    public Long getTrainerId() {
        return trainerId;
    }

    public void setTrainerId(Long trainerId) {
        this.trainerId = trainerId;
    }
}
