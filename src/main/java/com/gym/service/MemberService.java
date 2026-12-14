package com.gym.service;

import com.gym.config.PasswordUtil;
import com.gym.dao.MemberDAO;
import com.gym.dao.TrainerDAO;
import com.gym.model.BmiCategory;
import com.gym.model.Gender;
import com.gym.model.Member;
import com.gym.model.Payment;
import com.gym.model.Person;
import com.gym.model.Trainer;
import com.gym.model.WorkoutProgram;
import com.gym.model.dto.MemberProgramDetail;
import com.gym.model.dto.MemberRequest;
import com.gym.model.dto.PackageChangeRequest;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
public class MemberService {

    private static final Set<Integer> ALLOWED_MONTHS = Set.of(1, 3, 6, 12);

    private final MemberDAO memberDAO;
    private final TrainerDAO trainerDAO;
    private final TrainerAssignmentService trainerAssignmentService;
    private final ProgramRecommendationService programRecommendationService;
    private final MembershipPricingService pricingService;
    private final PaymentService paymentService;

    public MemberService(MemberDAO memberDAO,
                         TrainerDAO trainerDAO,
                         TrainerAssignmentService trainerAssignmentService,
                         ProgramRecommendationService programRecommendationService,
                         MembershipPricingService pricingService,
                         PaymentService paymentService) {
        this.memberDAO = memberDAO;
        this.trainerDAO = trainerDAO;
        this.trainerAssignmentService = trainerAssignmentService;
        this.programRecommendationService = programRecommendationService;
        this.pricingService = pricingService;
        this.paymentService = paymentService;
    }

    public List<Member> getMembers(String gender, String search) throws SQLException {
        return memberDAO.findByFilter(gender, search);
    }

    public Member getMemberById(Long id) throws SQLException {
        return memberDAO.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Üye bulunamadı (ID: " + id + ")"));
    }

    public MemberProgramDetail getMemberProgram(Long id) throws SQLException {
        Member member = getMemberById(id);
        return programRecommendationService.buildPersonalizedDetail(member);
    }

    public Map<String, Object> createMember(MemberRequest req) throws SQLException {
        return createMember(req, false);
    }

    public Map<String, Object> createMember(MemberRequest req, boolean requireCardValidation) throws SQLException {
        validateRequest(req);

        String paymentMethod = paymentService.normalizePaymentMethod(req.getPaymentMethod());
        if (requireCardValidation && !"CARD".equals(paymentMethod)) {
            throw new IllegalArgumentException("Online üyelik kaydında yalnızca kredi/banka kartı ile ödeme yapılabilir. Nakit ödeme için lütfen spor salonundan işlem gerçekleştiriniz.");
        }
        String cardLast4 = null;
        if ("CARD".equals(paymentMethod) && (requireCardValidation || (req.getCardNumber() != null && !req.getCardNumber().isBlank()))) {
            cardLast4 = paymentService.validateCardPaymentAndGetLast4(
                    paymentMethod,
                    req.getCardHolderName(),
                    req.getCardNumber(),
                    req.getCardExpiry(),
                    req.getCardCvv()
            );
        }

        Member member = new Member();
        member.setFirstName(req.getFirstName().trim());
        member.setLastName(req.getLastName().trim());
        member.setGender(Gender.fromString(req.getGender()).name());
        member.setBirthDate(req.getBirthDate());
        member.setPhone(req.getPhone().trim());
        member.setHeightCm(req.getHeightCm());
        member.setWeightKg(req.getWeightKg());
        member.setPhotoData(normalizePhotoData(req.getPhotoData()));
        member.setLastPaymentMethod(paymentMethod);

        // Ücret, kampanya ve gerçek takvim bazlı bitiş tarihi (ücretli ay + hediye bonus ay)
        applyMembershipPricingAndDates(member, req.getMembershipMonths(), req.getCampaignCode(), req.getRegistrationDate());

        // 1. VKİ hesaplama ve otomatik program önerisi
        double bmi = programRecommendationService.calculateBmi(member.getHeightCm(), member.getWeightKg());
        BmiCategory category = programRecommendationService.determineCategory(bmi);
        member.setBmi(bmi);
        member.setBmiCategory(category.name());

        WorkoutProgram recommended = programRecommendationService.recommendProgramForBmi(bmi).orElse(null);
        if (recommended != null) {
            member.setProgramId(recommended.getId());
        }

        // 2. Otomatik Antrenör Ataması
        String preference = normalizePreference(req.getTrainerPreference());
        member.setTrainerPreference(preference);

        TrainerAssignmentService.AssignmentResult assignment =
                trainerAssignmentService.assignTrainer(member.getGender(), preference);
        if (assignment.getTrainer() != null) {
            member.setTrainerId(assignment.getTrainer().getId());
        }

        String rawPass = (req.getPassword() != null && !req.getPassword().isBlank())
                ? req.getPassword().trim()
                : PasswordUtil.DEFAULT_USER_PASSWORD;
        Member saved = memberDAO.saveWithPasswordHash(member, PasswordUtil.hashPassword(rawPass));
        Payment payment = paymentService.recordPayment(saved, "NEW_REGISTRATION", paymentMethod, req.getCardHolderName(), cardLast4);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("member", saved);
        result.put("payment", payment);
        result.put("paymentMethod", paymentMethod);
        result.put("assignmentMessage", assignment.getMessage());
        result.put("fallbackUsed", assignment.isFallbackUsed());
        return result;
    }

    public Map<String, Object> updateMember(Long id, MemberRequest req) throws SQLException {
        Member existing = getMemberById(id);
        validateRequest(req);

        existing.setFirstName(req.getFirstName().trim());
        existing.setLastName(req.getLastName().trim());
        existing.setGender(Gender.fromString(req.getGender()).name());
        existing.setBirthDate(req.getBirthDate());
        existing.setPhone(req.getPhone().trim());
        existing.setHeightCm(req.getHeightCm());
        existing.setWeightKg(req.getWeightKg());
        if (req.getPhotoData() != null) {
            existing.setPhotoData(normalizePhotoData(req.getPhotoData()));
        }
        if (req.getPaymentMethod() != null && !req.getPaymentMethod().isBlank()) {
            existing.setLastPaymentMethod(paymentService.normalizePaymentMethod(req.getPaymentMethod()));
        }

        LocalDate regDate = req.getRegistrationDate() != null ? req.getRegistrationDate() : existing.getRegistrationDate();
        applyMembershipPricingAndDates(existing, req.getMembershipMonths(), req.getCampaignCode(), regDate);

        // VKİ ve önerilen programı yeniden hesapla
        double bmi = programRecommendationService.calculateBmi(existing.getHeightCm(), existing.getWeightKg());
        BmiCategory category = programRecommendationService.determineCategory(bmi);
        existing.setBmi(bmi);
        existing.setBmiCategory(category.name());
        programRecommendationService.recommendProgramForBmi(bmi)
                .ifPresent(program -> existing.setProgramId(program.getId()));

        String preference = normalizePreference(req.getTrainerPreference());
        existing.setTrainerPreference(preference);

        String assignmentMessage = "Üye bilgileri başarıyla güncellendi.";
        boolean fallbackUsed = false;

        if (Boolean.TRUE.equals(req.getAutoAssignTrainer())) {
            TrainerAssignmentService.AssignmentResult assignment =
                    trainerAssignmentService.assignTrainer(existing.getGender(), preference);
            existing.setTrainerId(assignment.getTrainer() != null ? assignment.getTrainer().getId() : null);
            assignmentMessage = assignment.getMessage();
            fallbackUsed = assignment.isFallbackUsed();
        } else if (req.getTrainerId() != null) {
            if (!req.getTrainerId().equals(existing.getTrainerId())) {
                Trainer target = trainerDAO.findById(req.getTrainerId())
                        .orElseThrow(() -> new NoSuchElementException("Seçilen antrenör bulunamadı."));
                if (!target.isAvailable()) {
                    throw new IllegalArgumentException(
                            target.getFullName() + " antrenörünün maksimum kapasitesi dolu (" +
                            target.getCurrentMemberCount() + "/" + target.getMaxCapacity() + ").");
                }
                existing.setTrainerId(target.getId());
                assignmentMessage = "Üye güncellendi ve antrenör " + target.getFullName() + " olarak değiştirildi.";
            }
        } else {
            existing.setTrainerId(null);
        }

        Member updated = memberDAO.update(existing);
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            if (req.getPassword().trim().length() < 4) {
                throw new IllegalArgumentException("Şifre en az 4 karakter olmalıdır.");
            }
            memberDAO.updatePasswordHash(id, PasswordUtil.hashPassword(req.getPassword().trim()));
        }
        return Map.of(
                "member", updated,
                "assignmentMessage", assignmentMessage,
                "fallbackUsed", fallbackUsed
        );
    }

    public List<Member> getMembersByTrainerId(Long trainerId) throws SQLException {
        return memberDAO.findByTrainerId(trainerId);
    }

    public Member updateMeasurementsByTrainer(Long trainerId, Long memberId, Double heightCm, Double weightKg, String trainerNote) throws SQLException {
        Member member = getMemberById(memberId);
        if (member.getTrainerId() == null || !member.getTrainerId().equals(trainerId)) {
            throw new IllegalArgumentException("Yalnızca size atanmış üyelerin ölçümlerini güncelleyebilirsiniz.");
        }
        if (heightCm == null || heightCm < 100 || heightCm > 250) {
            throw new IllegalArgumentException("Boy 100 cm ile 250 cm arasında olmalıdır.");
        }
        if (weightKg == null || weightKg < 30 || weightKg > 300) {
            throw new IllegalArgumentException("Kilo 30 kg ile 300 kg arasında olmalıdır.");
        }
        double bmi = programRecommendationService.calculateBmi(heightCm, weightKg);
        BmiCategory cat = programRecommendationService.determineCategory(bmi);
        Long programId = programRecommendationService.recommendProgramForBmi(bmi)
                .map(WorkoutProgram::getId)
                .orElse(member.getProgramId());

        return memberDAO.updateMeasurementsAndNote(memberId, heightCm, weightKg, bmi, cat.name(), programId, trainerNote);
    }

    public Member updateOwnProfile(Long memberId, String phone, Double heightCm, Double weightKg, String photoData) throws SQLException {
        Member existing = getMemberById(memberId);
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Telefon numarası zorunludur.");
        }
        if (heightCm == null || heightCm < 100 || heightCm > 250) {
            throw new IllegalArgumentException("Boy 100 cm ile 250 cm arasında olmalıdır.");
        }
        if (weightKg == null || weightKg < 30 || weightKg > 300) {
            throw new IllegalArgumentException("Kilo 30 kg ile 300 kg arasında olmalıdır.");
        }
        double bmi = programRecommendationService.calculateBmi(heightCm, weightKg);
        BmiCategory cat = programRecommendationService.determineCategory(bmi);
        Long programId = programRecommendationService.recommendProgramForBmi(bmi)
                .map(WorkoutProgram::getId)
                .orElse(existing.getProgramId());
        String normalizedPhoto = photoData != null ? normalizePhotoData(photoData) : existing.getPhotoData();

        return memberDAO.updateOwnProfile(memberId, phone.trim(), heightCm, weightKg, bmi, cat.name(), programId, normalizedPhoto);
    }

    /**
     * Üyenin kendi panelinden paket yükseltme veya düşürme işlemini simüle edilmiş ödeme ile gerçekleştirir.
     */
    public Map<String, Object> changeMemberPackage(Long memberId, PackageChangeRequest req) throws SQLException {
        if (req == null) {
            throw new IllegalArgumentException("Paket değişikliği bilgileri boş olamaz.");
        }
        if (req.getMembershipMonths() == null || !ALLOWED_MONTHS.contains(req.getMembershipMonths())) {
            throw new IllegalArgumentException("Geçersiz üyelik süresi seçimi (1, 3, 6 veya 12 ay olmalıdır).");
        }

        Member existing = getMemberById(memberId);
        MembershipPricingService.PricingCalculation calc =
                pricingService.calculate(req.getMembershipMonths(), req.getCampaignCode());

        String currentCode = existing.getCampaignCode() != null ? existing.getCampaignCode() : "STANDARD";
        boolean isSamePackage = currentCode.equalsIgnoreCase(calc.campaignCode())
                && existing.getMembershipMonths() == calc.paidMonths()
                && !existing.isExpired();
        if (isSamePackage) {
            throw new IllegalArgumentException("Zaten seçtiğiniz paketi aktif olarak kullanıyorsunuz.");
        }

        String paymentMethod = paymentService.normalizePaymentMethod(req.getPaymentMethod());
        if (!"CARD".equals(paymentMethod)) {
            throw new IllegalArgumentException("Online paket işlemlerinde yalnızca kredi/banka kartı ile ödeme yapılabilir. Nakit ödeme için lütfen spor salonundan işlem gerçekleştiriniz.");
        }
        String cardLast4 = paymentService.validateCardPaymentAndGetLast4(
                paymentMethod,
                req.getCardHolderName(),
                req.getCardNumber(),
                req.getCardExpiry(),
                req.getCardCvv()
        );

        String transactionType;
        if (calc.finalPrice() > existing.getFinalPrice()) {
            transactionType = "UPGRADE";
        } else if (calc.finalPrice() < existing.getFinalPrice()) {
            transactionType = "DOWNGRADE";
        } else if (calc.totalMonths() > existing.getTotalMonths()) {
            transactionType = "UPGRADE";
        } else {
            transactionType = "DOWNGRADE";
        }

        LocalDate today = LocalDate.now(Person.SYSTEM_ZONE);
        existing.setMembershipMonths(calc.paidMonths());
        existing.setBonusMonths(calc.bonusMonths());
        existing.setCampaignCode(calc.campaignCode());
        existing.setCampaignName(calc.campaignName());
        existing.setBasePrice(calc.basePrice());
        existing.setDiscountAmount(calc.discountAmount());
        existing.setFinalPrice(calc.finalPrice());
        existing.setLastPaymentMethod(paymentMethod);
        existing.setRegistrationDate(today);
        existing.setExpirationDate(today.plusMonths(calc.totalMonths()));

        Member updated = memberDAO.updatePackage(existing);
        Payment payment = paymentService.recordPayment(
                updated,
                transactionType,
                paymentMethod,
                req.getCardHolderName(),
                cardLast4
        );

        String actionText = "UPGRADE".equals(transactionType) ? "yükseltildi" : "düşürüldü";
        String payNote = "Ödeme Alındı / Ödendi! Kart işleminiz onaylandı.";

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("member", updated);
        result.put("payment", payment);
        result.put("paymentMethod", paymentMethod);
        result.put("transactionType", transactionType);
        result.put("message", "Paketiniz başarıyla " + actionText + "! " + payNote);
        return result;
    }

    /**
     * Üyenin kendi portalından müsait bir antrenörü seçerek antrenörünü değiştirmesi.
     */
    public Map<String, Object> changeOwnTrainer(Long memberId, Long targetTrainerId) throws SQLException {
        if (targetTrainerId == null || targetTrainerId <= 0) {
            throw new IllegalArgumentException("Lütfen geçerli bir antrenör seçin.");
        }
        Member existing = getMemberById(memberId);
        Trainer target = trainerDAO.findById(targetTrainerId)
                .orElseThrow(() -> new NoSuchElementException("Seçilen antrenör bulunamadı."));

        if (targetTrainerId.equals(existing.getTrainerId())) {
            throw new IllegalArgumentException("Zaten " + target.getFullName() + " ile çalışıyorsunuz.");
        }
        if (!target.isAvailable()) {
            throw new IllegalArgumentException(
                    target.getFullName() + " antrenörünün kapasitesi şu an dolu ("
                    + target.getCurrentMemberCount() + "/" + target.getMaxCapacity() + ")."
            );
        }

        Member updated = memberDAO.updateTrainer(memberId, target.getId());
        Trainer refreshedTrainer = trainerDAO.findById(target.getId()).orElse(target);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("member", updated);
        result.put("assignedTrainer", refreshedTrainer);
        result.put("message", "Antrenörünüz başarıyla " + refreshedTrainer.getFullName() + " olarak değiştirildi!");
        return result;
    }

    public void deleteMember(Long id) throws SQLException {
        if (!memberDAO.deleteById(id)) {
            throw new NoSuchElementException("Silinecek üye bulunamadı (ID: " + id + ")");
        }
    }

    private void applyMembershipPricingAndDates(Member member, int requestedMonths, String campaignCode, LocalDate registrationDate) {
        MembershipPricingService.PricingCalculation calc = pricingService.calculate(requestedMonths, campaignCode);
        LocalDate regDate = registrationDate != null ? registrationDate : LocalDate.now(Person.SYSTEM_ZONE);

        member.setMembershipMonths(calc.paidMonths());
        member.setBonusMonths(calc.bonusMonths());
        member.setCampaignCode(calc.campaignCode());
        member.setCampaignName(calc.campaignName());
        member.setBasePrice(calc.basePrice());
        member.setDiscountAmount(calc.discountAmount());
        member.setFinalPrice(calc.finalPrice());
        member.setRegistrationDate(regDate);
        member.setExpirationDate(regDate.plusMonths(calc.totalMonths()));
    }

    private String normalizePhotoData(String photoData) {
        if (photoData == null || photoData.isBlank()) {
            return null;
        }
        String trimmed = photoData.trim();
        if (!trimmed.startsWith("data:image/")) {
            throw new IllegalArgumentException("Geçersiz fotoğraf formatı.");
        }
        if (trimmed.length() > 1_500_000) {
            throw new IllegalArgumentException("Fotoğraf boyutu çok büyük. Lütfen daha küçük bir görsel seçin.");
        }
        return trimmed;
    }

    private String normalizePreference(String preference) {
        if (preference != null && "ANY".equalsIgnoreCase(preference.trim())) {
            return "ANY";
        }
        return "SAME_GENDER";
    }

    private void validateRequest(MemberRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Üye bilgileri boş olamaz.");
        }
        if (req.getFirstName() == null || req.getFirstName().isBlank()) {
            throw new IllegalArgumentException("Üye adı zorunludur.");
        }
        if (req.getLastName() == null || req.getLastName().isBlank()) {
            throw new IllegalArgumentException("Üye soyadı zorunludur.");
        }
        Gender.fromString(req.getGender());
        if (req.getBirthDate() == null || req.getBirthDate().isAfter(LocalDate.now(Person.SYSTEM_ZONE).minusYears(10))) {
            throw new IllegalArgumentException("Geçerli bir doğum tarihi girin (en az 10 yaşında olmalıdır).");
        }
        if (req.getPhone() == null || req.getPhone().isBlank()) {
            throw new IllegalArgumentException("Telefon numarası zorunludur.");
        }
        if (req.getHeightCm() == null || req.getHeightCm() < 100 || req.getHeightCm() > 250) {
            throw new IllegalArgumentException("Boy 100 cm ile 250 cm arasında olmalıdır.");
        }
        if (req.getWeightKg() == null || req.getWeightKg() < 30 || req.getWeightKg() > 300) {
            throw new IllegalArgumentException("Kilo 30 kg ile 300 kg arasında olmalıdır.");
        }
        if (req.getMembershipMonths() == null || !ALLOWED_MONTHS.contains(req.getMembershipMonths())) {
            throw new IllegalArgumentException("Üyelik süresi 1, 3, 6 veya 12 ay olmalıdır.");
        }
    }
}
