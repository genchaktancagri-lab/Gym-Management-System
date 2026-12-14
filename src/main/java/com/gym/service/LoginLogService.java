package com.gym.service;

import com.gym.dao.LoginLogDAO;
import com.gym.model.LoginLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.List;

/**
 * Üye ve Antrenör sisteme giriş (login) loglarını kaydeden ve sorgulayan servis.
 */
@Service
public class LoginLogService {

    private static final Logger log = LoggerFactory.getLogger(LoginLogService.class);

    private final LoginLogDAO loginLogDAO;

    public LoginLogService(LoginLogDAO loginLogDAO) {
        this.loginLogDAO = loginLogDAO;
    }

    public void recordLoginIfTracked(Long userId, String fullName, String role) {
        if (userId == null || role == null) {
            return;
        }
        String normalizedRole = role.trim().toUpperCase();
        if (!"MEMBER".equals(normalizedRole) && !"TRAINER".equals(normalizedRole)) {
            return;
        }
        try {
            loginLogDAO.save(userId, fullName != null ? fullName.trim() : "-", normalizedRole);
            log.info("Giriş logu kaydedildi: {} ({}, ID={})", fullName, normalizedRole, userId);
        } catch (SQLException ex) {
            log.error("Giriş logu kaydedilemedi (userId={}, role={}): {}", userId, normalizedRole, ex.getMessage(), ex);
        }
    }

    public List<LoginLog> getLoginLogs(String roleFilter) throws SQLException {
        return loginLogDAO.findAll(roleFilter);
    }
}
