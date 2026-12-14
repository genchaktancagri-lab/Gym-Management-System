package com.gym.dao;

import com.gym.config.DatabaseConfig;
import com.gym.model.WorkoutProgram;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Antrenörlerin kendi oluşturduğu yeniden kullanılabilir program şablonları için saf JDBC DAO.
 */
@Repository
public class TrainerProgramDAO {

    private static final String CREATE_TABLE_SQL = """
            CREATE TABLE IF NOT EXISTS trainer_programs (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                trainer_id BIGINT NOT NULL,
                code VARCHAR(40) NOT NULL,
                name VARCHAR(150) NOT NULL,
                goal VARCHAR(255) NOT NULL,
                difficulty VARCHAR(50) NOT NULL DEFAULT 'Orta Seviye',
                days_per_week INT NOT NULL DEFAULT 4,
                weekly_plan_json LONGTEXT NOT NULL,
                nutrition_advice TEXT NOT NULL,
                notes TEXT NULL,
                created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                CONSTRAINT fk_trainer_programs_trainer FOREIGN KEY (trainer_id)
                    REFERENCES trainers(id) ON DELETE CASCADE
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
            """;

    private final DatabaseConfig databaseConfig;

    public TrainerProgramDAO(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    private void ensureTableExists(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(CREATE_TABLE_SQL);
        }
    }

    public List<WorkoutProgram> findByTrainerId(Long trainerId) throws SQLException {
        String sql = """
                SELECT id, trainer_id, code, name, goal, difficulty, days_per_week,
                       weekly_plan_json, nutrition_advice, notes
                FROM trainer_programs
                WHERE trainer_id = ?
                ORDER BY created_at DESC, id DESC
                """;
        List<WorkoutProgram> list = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, trainerId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapRow(rs));
                    }
                }
            }
        }
        return list;
    }

    public Optional<WorkoutProgram> findById(Long id) throws SQLException {
        String sql = """
                SELECT id, trainer_id, code, name, goal, difficulty, days_per_week,
                       weekly_plan_json, nutrition_advice, notes
                FROM trainer_programs
                WHERE id = ?
                """;
        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapRow(rs));
                    }
                }
            }
        }
        return Optional.empty();
    }

    public WorkoutProgram save(WorkoutProgram program) throws SQLException {
        String sql = """
                INSERT INTO trainer_programs
                (trainer_id, code, name, goal, difficulty, days_per_week, weekly_plan_json, nutrition_advice, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, program.getTrainerId());
                ps.setString(2, program.getCode());
                ps.setString(3, program.getName());
                ps.setString(4, program.getGoal());
                ps.setString(5, program.getDifficulty());
                ps.setInt(6, program.getDaysPerWeek());
                ps.setString(7, program.getWeeklyPlanJson());
                ps.setString(8, program.getNutritionAdvice());
                if (program.getNotes() != null && !program.getNotes().isBlank()) {
                    ps.setString(9, program.getNotes().trim());
                } else {
                    ps.setNull(9, Types.LONGVARCHAR);
                }
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        program.setId(keys.getLong(1));
                    }
                }
            }
        }
        return findById(program.getId()).orElse(program);
    }

    public WorkoutProgram update(WorkoutProgram program) throws SQLException {
        String sql = """
                UPDATE trainer_programs
                SET name = ?, goal = ?, difficulty = ?, days_per_week = ?,
                    weekly_plan_json = ?, nutrition_advice = ?, notes = ?
                WHERE id = ? AND trainer_id = ?
                """;
        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, program.getName());
                ps.setString(2, program.getGoal());
                ps.setString(3, program.getDifficulty());
                ps.setInt(4, program.getDaysPerWeek());
                ps.setString(5, program.getWeeklyPlanJson());
                ps.setString(6, program.getNutritionAdvice());
                if (program.getNotes() != null && !program.getNotes().isBlank()) {
                    ps.setString(7, program.getNotes().trim());
                } else {
                    ps.setNull(7, Types.LONGVARCHAR);
                }
                ps.setLong(8, program.getId());
                ps.setLong(9, program.getTrainerId());
                ps.executeUpdate();
            }
        }
        return findById(program.getId()).orElse(program);
    }

    public boolean deleteByIdAndTrainerId(Long id, Long trainerId) throws SQLException {
        String sql = "DELETE FROM trainer_programs WHERE id = ? AND trainer_id = ?";
        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                ps.setLong(2, trainerId);
                return ps.executeUpdate() > 0;
            }
        }
    }

    private WorkoutProgram mapRow(ResultSet rs) throws SQLException {
        WorkoutProgram p = new WorkoutProgram(
                rs.getLong("id"),
                rs.getString("code"),
                rs.getString("name"),
                "CUSTOM",
                "Antrenör Özel Şablonu",
                rs.getString("goal"),
                rs.getString("difficulty"),
                rs.getInt("days_per_week"),
                rs.getString("weekly_plan_json"),
                rs.getString("nutrition_advice"),
                rs.getString("notes")
        );
        p.setCustom(true);
        p.setTrainerId(rs.getLong("trainer_id"));
        return p;
    }
}
