package com.gym.service;

import com.gym.config.PasswordUtil;
import com.gym.dao.TrainerDAO;
import com.gym.model.Gender;
import com.gym.model.Person;
import com.gym.model.Trainer;
import com.gym.model.dto.TrainerRequest;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class TrainerService {

    private final TrainerDAO trainerDAO;

    public TrainerService(TrainerDAO trainerDAO) {
        this.trainerDAO = trainerDAO;
    }

    public List<Trainer> getAllTrainers() throws SQLException {
        return trainerDAO.findAll();
    }

    public Trainer getTrainerById(Long id) throws SQLException {
        return trainerDAO.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Antrenör bulunamadı (ID: " + id + ")"));
    }

    public Trainer createTrainer(TrainerRequest req) throws SQLException {
        validateRequest(req);
        Trainer trainer = new Trainer();
        trainer.setFirstName(req.getFirstName().trim());
        trainer.setLastName(req.getLastName().trim());
        trainer.setGender(Gender.fromString(req.getGender()).name());
        trainer.setBirthDate(req.getBirthDate());
        trainer.setPhone(req.getPhone().trim());
        trainer.setSpecialty(req.getSpecialty().trim());
        trainer.setExperienceYears(req.getExperienceYears() != null ? req.getExperienceYears() : 0);
        trainer.setMaxCapacity(req.getMaxCapacity());
        trainer.setPhotoData(normalizePhotoData(req.getPhotoData()));
        String rawPass = (req.getPassword() != null && !req.getPassword().isBlank())
                ? req.getPassword().trim()
                : PasswordUtil.DEFAULT_USER_PASSWORD;
        return trainerDAO.saveWithPasswordHash(trainer, PasswordUtil.hashPassword(rawPass));
    }

    public Trainer updateTrainer(Long id, TrainerRequest req) throws SQLException {
        Trainer existing = getTrainerById(id);
        validateRequest(req);

        if (req.getMaxCapacity() < existing.getCurrentMemberCount()) {
            throw new IllegalArgumentException(
                    "Maksimum kapasite mevcut atanmış üye sayısından (" + existing.getCurrentMemberCount() + ") küçük olamaz.");
        }

        existing.setFirstName(req.getFirstName().trim());
        existing.setLastName(req.getLastName().trim());
        existing.setGender(Gender.fromString(req.getGender()).name());
        existing.setBirthDate(req.getBirthDate());
        existing.setPhone(req.getPhone().trim());
        existing.setSpecialty(req.getSpecialty().trim());
        existing.setExperienceYears(req.getExperienceYears() != null ? req.getExperienceYears() : 0);
        existing.setMaxCapacity(req.getMaxCapacity());
        if (req.getPhotoData() != null) {
            existing.setPhotoData(normalizePhotoData(req.getPhotoData()));
        }
        Trainer updated = trainerDAO.update(existing);
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            if (req.getPassword().trim().length() < 4) {
                throw new IllegalArgumentException("Şifre en az 4 karakter olmalıdır.");
            }
            trainerDAO.updatePasswordHash(id, PasswordUtil.hashPassword(req.getPassword().trim()));
        }
        return updated;
    }

    public Trainer updateOwnProfile(Long trainerId, String phone, String specialty, String photoData) throws SQLException {
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Telefon numarası zorunludur.");
        }
        if (specialty == null || specialty.isBlank()) {
            throw new IllegalArgumentException("Uzmanlık alanı zorunludur.");
        }
        Trainer existing = getTrainerById(trainerId);
        String normalizedPhoto = photoData != null ? normalizePhotoData(photoData) : existing.getPhotoData();
        return trainerDAO.updateOwnProfile(trainerId, phone.trim(), specialty.trim(), normalizedPhoto);
    }

    public void deleteTrainer(Long id) throws SQLException {
        if (!trainerDAO.deleteById(id)) {
            throw new NoSuchElementException("Silinecek antrenör bulunamadı (ID: " + id + ")");
        }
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

    private void validateRequest(TrainerRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Antrenör bilgileri boş olamaz.");
        }
        if (req.getFirstName() == null || req.getFirstName().isBlank()) {
            throw new IllegalArgumentException("Antrenör adı zorunludur.");
        }
        if (req.getLastName() == null || req.getLastName().isBlank()) {
            throw new IllegalArgumentException("Antrenör soyadı zorunludur.");
        }
        Gender.fromString(req.getGender());
        if (req.getBirthDate() == null || req.getBirthDate().isAfter(LocalDate.now(Person.SYSTEM_ZONE).minusYears(16))) {
            throw new IllegalArgumentException("Geçerli bir doğum tarihi girin (en az 16 yaşında olmalıdır).");
        }
        if (req.getPhone() == null || req.getPhone().isBlank()) {
            throw new IllegalArgumentException("Telefon numarası zorunludur.");
        }
        if (req.getSpecialty() == null || req.getSpecialty().isBlank()) {
            throw new IllegalArgumentException("Uzmanlık alanı zorunludur.");
        }
        if (req.getExperienceYears() != null && (req.getExperienceYears() < 0 || req.getExperienceYears() > 60)) {
            throw new IllegalArgumentException("Deneyim süresi 0 ile 60 yıl arasında olmalıdır.");
        }
        if (req.getMaxCapacity() == null || req.getMaxCapacity() < 1 || req.getMaxCapacity() > 200) {
            throw new IllegalArgumentException("Maksimum üye kapasitesi 1 ile 200 arasında olmalıdır.");
        }
    }
}
