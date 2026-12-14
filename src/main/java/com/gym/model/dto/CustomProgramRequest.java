package com.gym.model.dto;

import java.util.List;

/**
 * Antrenörün sporcuya özel program düzenleme veya sıfırdan yeni program oluşturma isteği.
 */
public class CustomProgramRequest {

    private String name;
    private String goal;
    private String difficulty;
    private String nutritionAdvice;
    private String notes;
    private List<DayPlan> days;
    private boolean saveAsTemplate;

    public static class DayPlan {
        private String day;
        private String focus;
        private List<ExerciseItem> exercises;

        public String getDay() {
            return day;
        }

        public void setDay(String day) {
            this.day = day;
        }

        public String getFocus() {
            return focus;
        }

        public void setFocus(String focus) {
            this.focus = focus;
        }

        public List<ExerciseItem> getExercises() {
            return exercises;
        }

        public void setExercises(List<ExerciseItem> exercises) {
            this.exercises = exercises;
        }
    }

    public static class ExerciseItem {
        private String name;
        private String sets;
        private String reps;
        private String rest;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getSets() {
            return sets;
        }

        public void setSets(String sets) {
            this.sets = sets;
        }

        public String getReps() {
            return reps;
        }

        public void setReps(String reps) {
            this.reps = reps;
        }

        public String getRest() {
            return rest;
        }

        public void setRest(String rest) {
            this.rest = rest;
        }
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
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

    public List<DayPlan> getDays() {
        return days;
    }

    public void setDays(List<DayPlan> days) {
        this.days = days;
    }

    public boolean isSaveAsTemplate() {
        return saveAsTemplate;
    }

    public void setSaveAsTemplate(boolean saveAsTemplate) {
        this.saveAsTemplate = saveAsTemplate;
    }
}
