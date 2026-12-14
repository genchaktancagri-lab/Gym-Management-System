package com.gym.service;

import com.gym.dao.TrainerDAO;
import com.gym.model.Trainer;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.List;

/**
 * Otomatik Antrenör Atama Servisi.
 *
 * Kural:
 * 1) Tercih SAME_GENDER ise önce üyenin cinsiyetiyle eşleşen ve kapasitesi dolmamış antrenörler
 *    arasından mevcut üye sayısı en az olan (iş yükü dengeli) antrenör seçilir.
 * 2) Aynı cinsiyette müsait antrenör kalmadıysa diğer cinsiyetteki en az yoğunluklu müsait
 *    antrenöre yönlendirilir ve kullanıcıya bilgilendirme mesajı döndürülür.
 * 3) Tercih ANY ("Fark Etmez") ise tüm müsait antrenörler arasından en az üyesi olan seçilir.
 */
@Service
public class TrainerAssignmentService {

    private final TrainerDAO trainerDAO;

    public TrainerAssignmentService(TrainerDAO trainerDAO) {
        this.trainerDAO = trainerDAO;
    }

    public static class AssignmentResult {
        private final Trainer trainer;
        private final boolean fallbackUsed;
        private final String message;

        public AssignmentResult(Trainer trainer, boolean fallbackUsed, String message) {
            this.trainer = trainer;
            this.fallbackUsed = fallbackUsed;
            this.message = message;
        }

        public Trainer getTrainer() {
            return trainer;
        }

        public boolean isFallbackUsed() {
            return fallbackUsed;
        }

        public String getMessage() {
            return message;
        }
    }

    public AssignmentResult assignTrainer(String memberGender, String preference) throws SQLException {
        boolean anyGender = "ANY".equalsIgnoreCase(preference);

        if (!anyGender && memberGender != null && !memberGender.isBlank()) {
            List<Trainer> sameGenderAvailable = trainerDAO.findAvailableTrainers(memberGender);
            if (!sameGenderAvailable.isEmpty()) {
                Trainer chosen = sameGenderAvailable.get(0);
                String msg = String.format("Aynı cinsiyette en müsait antrenör (%s - %d/%d üye) otomatik atandı.",
                        chosen.getFullName(), chosen.getCurrentMemberCount() + 1, chosen.getMaxCapacity());
                return new AssignmentResult(chosen, false, msg);
            }

            // Aynı cinsiyette müsait antrenör kalmadı -> diğer müsait antrenöre yönlendir
            List<Trainer> anyAvailable = trainerDAO.findAvailableTrainers(null);
            if (!anyAvailable.isEmpty()) {
                Trainer fallback = anyAvailable.get(0);
                String genderText = "KADIN".equalsIgnoreCase(memberGender) ? "kadın" : "erkek";
                String msg = String.format(
                        "Uygun %s antrenör kapasitesi dolduğu için diğer müsait antrenör (%s) otomatik atandı.",
                        genderText, fallback.getFullName());
                return new AssignmentResult(fallback, true, msg);
            }

            return new AssignmentResult(null, true,
                    "Tüm antrenörlerin maksimum kapasitesi dolduğu için antrenör atanamadı. Yeni antrenör ekleyip atama yapabilirsiniz.");
        }

        // Tercih: Fark Etmez (ANY)
        List<Trainer> allAvailable = trainerDAO.findAvailableTrainers(null);
        if (!allAvailable.isEmpty()) {
            Trainer chosen = allAvailable.get(0);
            String msg = String.format("İş yükü en düşük müsait antrenör (%s - %d/%d üye) otomatik atandı.",
                    chosen.getFullName(), chosen.getCurrentMemberCount() + 1, chosen.getMaxCapacity());
            return new AssignmentResult(chosen, false, msg);
        }

        return new AssignmentResult(null, true,
                "Şu anda müsait kapasitesi bulunan antrenör yok. Üye kaydı antrenörsüz oluşturuldu.");
    }
}
