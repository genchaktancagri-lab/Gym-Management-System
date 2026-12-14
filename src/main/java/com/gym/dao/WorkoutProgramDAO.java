package com.gym.dao;

import com.gym.config.DatabaseConfig;
import com.gym.model.WorkoutProgram;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Antrenman programları tablosu için saf JDBC veri erişim sınıfı.
 */
@Repository
public class WorkoutProgramDAO implements GenericRepository<WorkoutProgram> {

    private final DatabaseConfig databaseConfig;

    public WorkoutProgramDAO(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    @Override
    public List<WorkoutProgram> findAll() throws SQLException {
        String sql = "SELECT * FROM workout_programs ORDER BY id ASC";
        List<WorkoutProgram> list = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    @Override
    public Optional<WorkoutProgram> findById(Long id) throws SQLException {
        String sql = "SELECT * FROM workout_programs WHERE id = ?";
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

    public Optional<WorkoutProgram> findByBmiCategory(String bmiCategory) throws SQLException {
        String sql = "SELECT * FROM workout_programs WHERE bmi_category = ?";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, bmiCategory);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public WorkoutProgram save(WorkoutProgram program) throws SQLException {
        String sql = """
                INSERT INTO workout_programs
                (code, name, bmi_category, bmi_range, goal, difficulty, days_per_week, weekly_plan_json, nutrition_advice, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, program.getCode());
            ps.setString(2, program.getName());
            ps.setString(3, program.getBmiCategory());
            ps.setString(4, program.getBmiRange());
            ps.setString(5, program.getGoal());
            ps.setString(6, program.getDifficulty());
            ps.setInt(7, program.getDaysPerWeek());
            ps.setString(8, program.getWeeklyPlanJson());
            ps.setString(9, program.getNutritionAdvice());
            ps.setString(10, program.getNotes());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    program.setId(keys.getLong(1));
                }
            }
        }
        return program;
    }

    @Override
    public WorkoutProgram update(WorkoutProgram program) throws SQLException {
        String sql = """
                UPDATE workout_programs
                SET name = ?, goal = ?, difficulty = ?, days_per_week = ?,
                    weekly_plan_json = ?, nutrition_advice = ?, notes = ?
                WHERE id = ?
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, program.getName());
            ps.setString(2, program.getGoal());
            ps.setString(3, program.getDifficulty());
            ps.setInt(4, program.getDaysPerWeek());
            ps.setString(5, program.getWeeklyPlanJson());
            ps.setString(6, program.getNutritionAdvice());
            ps.setString(7, program.getNotes());
            ps.setLong(8, program.getId());
            ps.executeUpdate();
        }
        return findById(program.getId()).orElse(program);
    }

    @Override
    public boolean deleteById(Long id) throws SQLException {
        String sql = "DELETE FROM workout_programs WHERE id = ?";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private WorkoutProgram mapRow(ResultSet rs) throws SQLException {
        return new WorkoutProgram(
                rs.getLong("id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("bmi_category"),
                rs.getString("bmi_range"),
                rs.getString("goal"),
                rs.getString("difficulty"),
                rs.getInt("days_per_week"),
                rs.getString("weekly_plan_json"),
                rs.getString("nutrition_advice"),
                rs.getString("notes")
        );
    }
}
