package com.gym.dao;

import com.gym.config.DatabaseConfig;
import com.gym.model.Trainer;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Antrenör tablosu için saf JDBC veri erişim sınıfı.
 */
@Repository
public class TrainerDAO implements GenericRepository<Trainer> {

    private final DatabaseConfig databaseConfig;

    public TrainerDAO(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    private static final String BASE_SELECT = """
            SELECT t.id, t.first_name, t.last_name, t.gender, t.birth_date, t.phone,
                   t.specialty, t.experience_years, t.max_capacity, t.photo_data, t.created_at,
                   COUNT(m.id) AS current_member_count
            FROM trainers t
            LEFT JOIN members m ON m.trainer_id = t.id
            """;

    @Override
    public List<Trainer> findAll() throws SQLException {
        String sql = BASE_SELECT + " GROUP BY t.id ORDER BY t.id ASC";
        List<Trainer> trainers = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                trainers.add(mapRow(rs));
            }
        }
        return trainers;
    }

    @Override
    public Optional<Trainer> findById(Long id) throws SQLException {
        String sql = BASE_SELECT + " WHERE t.id = ? GROUP BY t.id";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public List<Trainer> findAvailableTrainers(String gender) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SELECT);
        if (gender != null && !gender.isBlank()) {
            sql.append(" WHERE t.gender = ? ");
        }
        sql.append(" GROUP BY t.id HAVING COUNT(m.id) < t.max_capacity ORDER BY COUNT(m.id) ASC, t.id ASC");

        List<Trainer> available = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (gender != null && !gender.isBlank()) {
                ps.setString(1, gender);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    available.add(mapRow(rs));
                }
            }
        }
        return available;
    }

    @Override
    public Trainer save(Trainer trainer) throws SQLException {
        return saveWithPasswordHash(trainer, null);
    }

    public Trainer saveWithPasswordHash(Trainer trainer, String passwordHash) throws SQLException {
        String sql = """
                INSERT INTO trainers (first_name, last_name, gender, birth_date, phone, specialty, experience_years, max_capacity, photo_data, password_hash)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, trainer.getFirstName());
            ps.setString(2, trainer.getLastName());
            ps.setString(3, trainer.getGender());
            ps.setDate(4, Date.valueOf(trainer.getBirthDate()));
            ps.setString(5, trainer.getPhone());
            ps.setString(6, trainer.getSpecialty());
            ps.setInt(7, trainer.getExperienceYears());
            ps.setInt(8, trainer.getMaxCapacity());
            if (trainer.getPhotoData() != null && !trainer.getPhotoData().isBlank()) {
                ps.setString(9, trainer.getPhotoData());
            } else {
                ps.setNull(9, Types.LONGVARCHAR);
            }
            ps.setString(10, passwordHash);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    trainer.setId(keys.getLong(1));
                }
            }
        }
        return findById(trainer.getId()).orElse(trainer);
    }

    public void updatePasswordHash(Long trainerId, String passwordHash) throws SQLException {
        String sql = "UPDATE trainers SET password_hash = ? WHERE id = ?";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setLong(2, trainerId);
            ps.executeUpdate();
        }
    }

    public Trainer updateOwnProfile(Long trainerId, String phone, String specialty, String photoData) throws SQLException {
        String sql = "UPDATE trainers SET phone = ?, specialty = ?, photo_data = ? WHERE id = ?";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, phone);
            ps.setString(2, specialty);
            if (photoData != null && !photoData.isBlank()) {
                ps.setString(3, photoData);
            } else {
                ps.setNull(3, Types.LONGVARCHAR);
            }
            ps.setLong(4, trainerId);
            ps.executeUpdate();
        }
        return findById(trainerId).orElseThrow();
    }

    @Override
    public Trainer update(Trainer trainer) throws SQLException {
        String sql = """
                UPDATE trainers
                SET first_name = ?, last_name = ?, gender = ?, birth_date = ?,
                    phone = ?, specialty = ?, experience_years = ?, max_capacity = ?, photo_data = ?
                WHERE id = ?
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, trainer.getFirstName());
            ps.setString(2, trainer.getLastName());
            ps.setString(3, trainer.getGender());
            ps.setDate(4, Date.valueOf(trainer.getBirthDate()));
            ps.setString(5, trainer.getPhone());
            ps.setString(6, trainer.getSpecialty());
            ps.setInt(7, trainer.getExperienceYears());
            ps.setInt(8, trainer.getMaxCapacity());
            if (trainer.getPhotoData() != null && !trainer.getPhotoData().isBlank()) {
                ps.setString(9, trainer.getPhotoData());
            } else {
                ps.setNull(9, Types.LONGVARCHAR);
            }
            ps.setLong(10, trainer.getId());
            ps.executeUpdate();
        }
        return findById(trainer.getId()).orElse(trainer);
    }

    @Override
    public boolean deleteById(Long id) throws SQLException {
        String sql = "DELETE FROM trainers WHERE id = ?";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private Trainer mapRow(ResultSet rs) throws SQLException {
        Trainer t = new Trainer();
        t.setId(rs.getLong("id"));
        t.setFirstName(rs.getString("first_name"));
        t.setLastName(rs.getString("last_name"));
        t.setGender(rs.getString("gender"));
        Date dob = rs.getDate("birth_date");
        if (dob != null) {
            t.setBirthDate(dob.toLocalDate());
        }
        t.setPhone(rs.getString("phone"));
        t.setSpecialty(rs.getString("specialty"));
        t.setExperienceYears(rs.getInt("experience_years"));
        t.setMaxCapacity(rs.getInt("max_capacity"));
        t.setPhotoData(rs.getString("photo_data"));
        t.setCurrentMemberCount(rs.getInt("current_member_count"));
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            t.setCreatedAt(created.toLocalDateTime());
        }
        return t;
    }
}
