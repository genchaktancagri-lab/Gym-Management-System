package com.gym.service;

import com.gym.config.DatabaseConfig;
import com.gym.config.PasswordUtil;
import com.gym.model.dto.SessionUser;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Yönetici (ADMIN), Antrenör (TRAINER) ve Üye (MEMBER) için saf JDBC tabanlı kimlik doğrulama
 * ve şifre değiştirme servisi.
 */
@Service
public class AuthService {

    public static final String SESSION_USER_KEY = "GYM_SESSION_USER";

    private final DatabaseConfig databaseConfig;

    public AuthService(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    public SessionUser authenticate(String role, String identifier, String password) throws SQLException {
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException("Giriş rolü belirtilmelidir.");
        }
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Kullanıcı adı veya telefon numarası zorunludur.");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Şifre zorunludur.");
        }

        return switch (role.trim().toUpperCase()) {
            case "ADMIN" -> authenticateAdmin(identifier.trim(), password);
            case "TRAINER" -> authenticateTrainer(identifier.trim(), password);
            case "MEMBER" -> authenticateMember(identifier.trim(), password);
            default -> throw new IllegalArgumentException("Geçersiz rol: " + role);
        };
    }

    private SessionUser authenticateAdmin(String username, String password) throws SQLException {
        String sql = "SELECT id, username, password_hash, full_name FROM admins WHERE LOWER(username) = LOWER(?)";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || !PasswordUtil.matches(password, rs.getString("password_hash"))) {
                    throw new IllegalArgumentException("Yönetici kullanıcı adı veya şifre hatalı.");
                }
                return new SessionUser(
                        "ADMIN",
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("full_name"),
                        null,
                        null
                );
            }
        }
    }

    private SessionUser authenticateTrainer(String rawPhone, String password) throws SQLException {
        String normalized = PasswordUtil.normalizePhone(rawPhone);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Geçerli bir telefon numarası girin.");
        }

        String sql = """
                SELECT id, first_name, last_name, gender, phone, photo_data, password_hash
                FROM trainers
                WHERE REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(phone, ' ', ''), '-', ''), '(', ''), ')', ''), '+', '') = ?
                LIMIT 1
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Bu telefon numarasına kayıtlı antrenör bulunamadı.");
                }
                String hash = rs.getString("password_hash");
                if (hash == null || hash.isBlank()) {
                    hash = PasswordUtil.hashPassword(PasswordUtil.DEFAULT_USER_PASSWORD);
                }
                if (!PasswordUtil.matches(password, hash)) {
                    throw new IllegalArgumentException("Antrenör şifresi hatalı. (Varsayılan şifre: 123456)");
                }
                String fullName = (rs.getString("first_name") + " " + rs.getString("last_name")).trim();
                return new SessionUser(
                        "TRAINER",
                        rs.getLong("id"),
                        rs.getString("phone"),
                        fullName,
                        rs.getString("gender"),
                        rs.getString("photo_data")
                );
            }
        }
    }

    private SessionUser authenticateMember(String rawPhone, String password) throws SQLException {
        String normalized = PasswordUtil.normalizePhone(rawPhone);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Geçerli bir telefon numarası girin.");
        }

        String sql = """
                SELECT id, first_name, last_name, gender, phone, photo_data, password_hash
                FROM members
                WHERE REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(phone, ' ', ''), '-', ''), '(', ''), ')', ''), '+', '') = ?
                ORDER BY id DESC
                LIMIT 1
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Bu telefon numarasına kayıtlı üye bulunamadı.");
                }
                String hash = rs.getString("password_hash");
                if (hash == null || hash.isBlank()) {
                    hash = PasswordUtil.hashPassword(PasswordUtil.DEFAULT_USER_PASSWORD);
                }
                if (!PasswordUtil.matches(password, hash)) {
                    throw new IllegalArgumentException("Üye şifresi hatalı. (Varsayılan şifre: 123456)");
                }
                String fullName = (rs.getString("first_name") + " " + rs.getString("last_name")).trim();
                return new SessionUser(
                        "MEMBER",
                        rs.getLong("id"),
                        rs.getString("phone"),
                        fullName,
                        rs.getString("gender"),
                        rs.getString("photo_data")
                );
            }
        }
    }

    public void changePassword(SessionUser sessionUser, String currentPassword, String newPassword) throws SQLException {
        if (sessionUser == null) {
            throw new IllegalArgumentException("Oturum bulunamadı.");
        }
        if (currentPassword == null || currentPassword.isBlank()) {
            throw new IllegalArgumentException("Mevcut şifrenizi girmelisiniz.");
        }
        if (newPassword == null || newPassword.length() < 4) {
            throw new IllegalArgumentException("Yeni şifre en az 4 karakter olmalıdır.");
        }

        String table = switch (sessionUser.getRole()) {
            case "ADMIN" -> "admins";
            case "TRAINER" -> "trainers";
            case "MEMBER" -> "members";
            default -> throw new IllegalArgumentException("Geçersiz oturum rolü.");
        };

        try (Connection conn = databaseConfig.getConnection()) {
            String selectSql = "SELECT password_hash FROM " + table + " WHERE id = ?";
            String currentHash;
            try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                ps.setLong(1, sessionUser.getId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Kullanıcı kaydı bulunamadı.");
                    }
                    currentHash = rs.getString("password_hash");
                }
            }

            if (currentHash == null || currentHash.isBlank()) {
                currentHash = PasswordUtil.hashPassword(
                        "ADMIN".equals(sessionUser.getRole())
                                ? PasswordUtil.DEFAULT_ADMIN_PASSWORD
                                : PasswordUtil.DEFAULT_USER_PASSWORD
                );
            }

            if (!PasswordUtil.matches(currentPassword, currentHash)) {
                throw new IllegalArgumentException("Mevcut şifreniz yanlış.");
            }

            String updateSql = "UPDATE " + table + " SET password_hash = ? WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setString(1, PasswordUtil.hashPassword(newPassword));
                ps.setLong(2, sessionUser.getId());
                ps.executeUpdate();
            }
        }
    }
}
