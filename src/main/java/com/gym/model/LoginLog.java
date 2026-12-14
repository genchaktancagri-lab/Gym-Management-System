package com.gym.model;

import java.time.LocalDateTime;

/**
 * Üye ve Antrenör sisteme giriş (login) log kaydı.
 */
public class LoginLog {

    private Long id;
    private Long userId;
    private String fullName;
    private String role; // MEMBER, TRAINER
    private LocalDateTime loginTime;

    public LoginLog() {
    }

    public String getRoleLabel() {
        if ("TRAINER".equalsIgnoreCase(role)) {
            return "Antrenör";
        }
        return "Üye";
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public LocalDateTime getLoginTime() {
        return loginTime;
    }

    public void setLoginTime(LocalDateTime loginTime) {
        this.loginTime = loginTime;
    }
}
