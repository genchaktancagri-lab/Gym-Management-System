package com.gym.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gym.dao.MemberDAO;
import com.gym.dao.TrainerProgramDAO;
import com.gym.dao.WorkoutProgramDAO;
import com.gym.model.BmiCategory;
import com.gym.model.Member;
import com.gym.model.WorkoutProgram;
import com.gym.model.dto.CustomProgramRequest;
import com.gym.model.dto.MemberProgramDetail;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * Boy ve kilo bilgisine göre VKİ (BMI) hesaplaması, kategori sınıflandırması,
 * otomatik/özel antrenman programı yönetimi ve kişiselleştirilmiş günlük hedefler servisi.
 */
@Service
public class ProgramRecommendationService {

    private final WorkoutProgramDAO workoutProgramDAO;
    private final TrainerProgramDAO trainerProgramDAO;
    private final MemberDAO memberDAO;
    private final ObjectMapper objectMapper;

    public ProgramRecommendationService(WorkoutProgramDAO workoutProgramDAO,
                                        TrainerProgramDAO trainerProgramDAO,
                                        MemberDAO memberDAO,
                                        ObjectMapper objectMapper) {
        this.workoutProgramDAO = workoutProgramDAO;
        this.trainerProgramDAO = trainerProgramDAO;
        this.memberDAO = memberDAO;
        this.objectMapper = objectMapper;
    }

    public double calculateBmi(double heightCm, double weightKg) {
        if (heightCm <= 0 || weightKg <= 0) {
            throw new IllegalArgumentException("Boy ve kilo sıfırdan büyük olmalıdır.");
        }
        double heightMeters = heightCm / 100.0;
        double raw = weightKg / (heightMeters * heightMeters);
        return Math.round(raw * 10.0) / 10.0;
    }

    public BmiCategory determineCategory(double bmi) {
        return BmiCategory.fromBmi(bmi);
    }

    public Optional<WorkoutProgram> recommendProgramForBmi(double bmi) throws SQLException {
        BmiCategory category = determineCategory(bmi);
        return workoutProgramDAO.findByBmiCategory(category.name());
    }

    public List<WorkoutProgram> getAllPrograms() throws SQLException {
        return workoutProgramDAO.findAll();
    }

    public Optional<WorkoutProgram> getProgramById(Long id) throws SQLException {
        return workoutProgramDAO.findById(id);
    }

    public List<WorkoutProgram> getTrainerPrograms(Long trainerId) throws SQLException {
        return trainerProgramDAO.findByTrainerId(trainerId);
    }

    public WorkoutProgram createTrainerProgram(Long trainerId, CustomProgramRequest request) throws SQLException {
        WorkoutProgram program = buildCustomProgram(request, trainerId, "ANT-" + (System.currentTimeMillis() % 10000));
        return trainerProgramDAO.save(program);
    }

    public WorkoutProgram updateTrainerProgram(Long trainerId, Long programId, CustomProgramRequest request) throws SQLException {
        WorkoutProgram existing = trainerProgramDAO.findById(programId)
                .orElseThrow(() -> new NoSuchElementException("Düzenlenecek program bulunamadı."));
        if (!trainerId.equals(existing.getTrainerId())) {
            throw new IllegalArgumentException("Yalnızca kendi oluşturduğunuz programları düzenleyebilirsiniz.");
        }
        WorkoutProgram updated = buildCustomProgram(request, trainerId, existing.getCode());
        updated.setId(existing.getId());
        return trainerProgramDAO.update(updated);
    }

    public void deleteTrainerProgram(Long trainerId, Long programId) throws SQLException {
        boolean deleted = trainerProgramDAO.deleteByIdAndTrainerId(programId, trainerId);
        if (!deleted) {
            throw new NoSuchElementException("Silinecek program bulunamadı veya yetkiniz yok.");
        }
    }

    public Map<String, Object> saveMemberCustomProgram(Long trainerId, Long memberId, CustomProgramRequest request) throws SQLException {
        Member member = memberDAO.findById(memberId)
                .orElseThrow(() -> new NoSuchElementException("Üye bulunamadı (ID: " + memberId + ")"));
        if (member.getTrainerId() == null || !member.getTrainerId().equals(trainerId)) {
            throw new IllegalArgumentException("Yalnızca kendi sporcularınızın programını düzenleyebilirsiniz.");
        }

        WorkoutProgram custom = buildCustomProgram(request, trainerId, "OZEL-" + member.getId());
        custom.setBmiCategory(member.getBmiCategory());
        custom.setBmiRange("Antrenör Özel Programı");

        String serialized;
        try {
            serialized = objectMapper.writeValueAsString(custom);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Program verisi kaydedilemedi: " + e.getMessage());
        }

        Member updatedMember = memberDAO.updateCustomProgram(memberId, serialized);

        WorkoutProgram savedTemplate = null;
        if (request.isSaveAsTemplate()) {
            WorkoutProgram tpl = buildCustomProgram(request, trainerId, "ANT-" + (System.currentTimeMillis() % 10000));
            savedTemplate = trainerProgramDAO.save(tpl);
        }

        MemberProgramDetail detail = buildPersonalizedDetail(updatedMember);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("member", updatedMember);
        resp.put("programDetail", detail);
        resp.put("savedTemplate", savedTemplate);
        resp.put("message", request.isSaveAsTemplate()
                ? "Özel program sporcuya atandı ve Program Kütüphanenize de eklendi!"
                : "Özel antrenman programı sporcuya başarıyla kaydedildi!");
        return resp;
    }

    public Map<String, Object> resetMemberCustomProgram(Long trainerId, Long memberId) throws SQLException {
        Member member = memberDAO.findById(memberId)
                .orElseThrow(() -> new NoSuchElementException("Üye bulunamadı (ID: " + memberId + ")"));
        if (member.getTrainerId() == null || !member.getTrainerId().equals(trainerId)) {
            throw new IllegalArgumentException("Yalnızca kendi sporcularınızın programını sıfırlayabilirsiniz.");
        }

        Member updated = memberDAO.updateCustomProgram(memberId, null);
        MemberProgramDetail detail = buildPersonalizedDetail(updated);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("member", updated);
        resp.put("programDetail", detail);
        resp.put("message", "Sporcu varsayılan VKİ tabanlı otomatik programa döndürüldü.");
        return resp;
    }

    private WorkoutProgram buildCustomProgram(CustomProgramRequest req, Long trainerId, String code) {
        if (req == null) {
            throw new IllegalArgumentException("Program bilgileri boş olamaz.");
        }
        String name = req.getName() != null ? req.getName().trim() : "";
        if (name.length() < 2) {
            throw new IllegalArgumentException("Program adı en az 2 karakter olmalıdır.");
        }
        if (req.getDays() == null || req.getDays().isEmpty()) {
            throw new IllegalArgumentException("En az 1 antrenman günü eklemelisiniz.");
        }

        List<Map<String, Object>> cleanedDays = new ArrayList<>();
        for (int i = 0; i < req.getDays().size(); i++) {
            CustomProgramRequest.DayPlan d = req.getDays().get(i);
            String dayName = (d.getDay() != null && !d.getDay().isBlank()) ? d.getDay().trim() : ("Gün " + (i + 1));
            String focus = (d.getFocus() != null && !d.getFocus().isBlank()) ? d.getFocus().trim() : "Genel Antrenman";
            if (d.getExercises() == null || d.getExercises().isEmpty()) {
                throw new IllegalArgumentException(dayName + " için en az 1 hareket eklemelisiniz.");
            }
            List<Map<String, String>> cleanedEx = new ArrayList<>();
            for (CustomProgramRequest.ExerciseItem ex : d.getExercises()) {
                String exName = ex.getName() != null ? ex.getName().trim() : "";
                if (exName.isEmpty()) {
                    continue;
                }
                Map<String, String> item = new LinkedHashMap<>();
                item.put("name", exName);
                item.put("sets", (ex.getSets() != null && !ex.getSets().isBlank()) ? ex.getSets().trim() : "3");
                item.put("reps", (ex.getReps() != null && !ex.getReps().isBlank()) ? ex.getReps().trim() : "10-12");
                item.put("rest", (ex.getRest() != null && !ex.getRest().isBlank()) ? ex.getRest().trim() : "60 sn");
                cleanedEx.add(item);
            }
            if (cleanedEx.isEmpty()) {
                throw new IllegalArgumentException(dayName + " için en az 1 geçerli hareket seçin veya yazın.");
            }
            Map<String, Object> dayObj = new LinkedHashMap<>();
            dayObj.put("day", dayName);
            dayObj.put("focus", focus);
            dayObj.put("exercises", cleanedEx);
            cleanedDays.add(dayObj);
        }

        String weeklyPlanJson;
        try {
            weeklyPlanJson = objectMapper.writeValueAsString(cleanedDays);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Haftalık plan JSON formatına çevrilemedi.");
        }

        String goal = (req.getGoal() != null && !req.getGoal().isBlank())
                ? req.getGoal().trim()
                : "Antrenör tarafından sporcuya özel hazırlanan kişiselleştirilmiş program";
        String difficulty = (req.getDifficulty() != null && !req.getDifficulty().isBlank())
                ? req.getDifficulty().trim()
                : "Orta Seviye";
        String nutrition = (req.getNutritionAdvice() != null && !req.getNutritionAdvice().isBlank())
                ? req.getNutritionAdvice().trim()
                : "Hedefinize uygun dengeli protein, kompleks karbonhidrat ve günlük en az 2.5 litre su tüketin.";
        String notes = (req.getNotes() != null && !req.getNotes().isBlank())
                ? req.getNotes().trim()
                : null;

        WorkoutProgram program = new WorkoutProgram(
                null,
                code,
                name,
                "CUSTOM",
                "Antrenör Özel Programı",
                goal,
                difficulty,
                cleanedDays.size(),
                weeklyPlanJson,
                nutrition,
                notes
        );
        program.setCustom(true);
        program.setTrainerId(trainerId);
        return program;
    }

    private WorkoutProgram parseCustomProgram(String json, Member member) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            WorkoutProgram p = objectMapper.readValue(json, WorkoutProgram.class);
            p.setCustom(true);
            if (p.getBmiRange() == null || p.getBmiRange().isBlank()) {
                p.setBmiRange("Antrenör Özel Programı");
            }
            if (p.getBmiCategory() == null || p.getBmiCategory().isBlank()) {
                p.setBmiCategory(member.getBmiCategory());
            }
            return p;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Üye için program detayını ve Mifflin-St Jeor tabanlı günlük kalori, protein, su ve ideal kilo aralığını hesaplar.
     */
    public MemberProgramDetail buildPersonalizedDetail(Member member) throws SQLException {
        WorkoutProgram program = parseCustomProgram(member.getCustomProgramJson(), member);
        if (program == null && member.getProgramId() != null) {
            program = workoutProgramDAO.findById(member.getProgramId()).orElse(null);
        }
        if (program == null) {
            program = recommendProgramForBmi(member.getBmi()).orElse(null);
        }

        MemberProgramDetail detail = new MemberProgramDetail();
        detail.setMember(member);
        detail.setProgram(program);

        int age = member.getAge() != null ? member.getAge() : 25;
        boolean isMale = "ERKEK".equalsIgnoreCase(member.getGender());

        // Mifflin-St Jeor BMR
        double bmr = (10.0 * member.getWeightKg()) + (6.25 * member.getHeightCm()) - (5.0 * age) + (isMale ? 5 : -161);
        double tdee = bmr * 1.45; // Hafif-orta spor salonu aktivitesi

        BmiCategory cat = BmiCategory.fromBmi(member.getBmi());
        double targetCalories = switch (cat) {
            case UNDERWEIGHT -> tdee + 400;
            case NORMAL -> tdee;
            case OVERWEIGHT -> Math.max(1350, tdee - 450);
            case OBESE -> Math.max(1400, tdee - 550);
        };

        double proteinFactor = switch (cat) {
            case UNDERWEIGHT -> 2.0;
            case NORMAL -> 1.7;
            case OVERWEIGHT -> 1.6;
            case OBESE -> 1.4;
        };

        double heightM = member.getHeightCm() / 100.0;
        double idealMin = Math.round((18.5 * heightM * heightM) * 10.0) / 10.0;
        double idealMax = Math.round((24.9 * heightM * heightM) * 10.0) / 10.0;
        double waterLiters = Math.round((member.getWeightKg() * 0.035) * 10.0) / 10.0;

        detail.setEstimatedDailyCalories((int) Math.round(targetCalories / 10.0) * 10);
        detail.setRecommendedProteinGrams((int) Math.round(member.getWeightKg() * proteinFactor));
        detail.setRecommendedWaterLiters(Math.max(2.0, Math.min(4.5, waterLiters)));
        detail.setIdealWeightMinKg(idealMin);
        detail.setIdealWeightMaxKg(idealMax);

        return detail;
    }
}
