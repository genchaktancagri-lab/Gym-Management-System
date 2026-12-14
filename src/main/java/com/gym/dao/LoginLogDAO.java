package com.gym.dao;

import com.gym.config.DatabaseConfig;
import com.gym.model.LoginLog;
import com.gym.model.Person;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Üye ve Antrenör giriş logları için saf JDBC veri erişim sınıfı.
 */
@Repository
public class LoginLogDAO {

    private static final String CREATE_TABLE_SQL = """
            CREATE TABLE IF NOT EXISTS login_logs (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                user_id BIGINT NOT NULL,
                full_name VARCHAR(160) NOT NULL,
                role VARCHAR(20) NOT NULL,
                login_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
            """;

    private final DatabaseConfig databaseConfig;

    public LoginLogDAO(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    private void ensureTableExists(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(CREATE_TABLE_SQL);
        }
    }

    public LoginLog save(Long userId, String fullName, String role) throws SQLException {
        String sql = """
                INSERT INTO login_logs (user_id, full_name, role, login_time)
                VALUES (?, ?, ?, ?)
                """;
        LocalDateTime now = LocalDateTime.now(Person.SYSTEM_ZONE);
        LoginLog logEntry = new LoginLog();
        logEntry.setUserId(userId);
        logEntry.setFullName(fullName);
        logEntry.setRole(role);
        logEntry.setLoginTime(now);

        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, userId);
                ps.setString(2, fullName);
                ps.setString(3, role);
                ps.setTimestamp(4, Timestamp.valueOf(now));
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        logEntry.setId(keys.getLong(1));
                    }
                }
            }
        }
        return logEntry;
    }

    public List<LoginLog> findAll(String role) throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT id, user_id, full_name, role, login_time
                FROM login_logs
                """);
        boolean filterRole = role != null && !role.isBlank() && !"ALL".equalsIgnoreCase(role);
        if (filterRole) {
            sql.append(" WHERE role = ? ");
        }
        sql.append(" ORDER BY login_time DESC, id DESC");

        List<LoginLog> logs = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                if (filterRole) {
                    ps.setString(1, role.trim().toUpperCase());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LoginLog item = new LoginLog();
                        item.setId(rs.getLong("id"));
                        item.setUserId(rs.getLong("user_id"));
                        item.setFullName(rs.getString("full_name"));
                        item.setRole(rs.getString("role"));
                        Timestamp ts = rs.getTimestamp("login_time");
                        if (ts != null) {
                            item.setLoginTime(ts.toLocalDateTime());
                        }
                        logs.add(item);
                    }
                }
            }
        }
        return logs;
    }
}
