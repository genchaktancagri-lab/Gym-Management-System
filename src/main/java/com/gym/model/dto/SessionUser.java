package com.gym.model.dto;

import java.io.Serializable;

public class SessionUser implements Serializable {

    private String role; // ADMIN, TRAINER, MEMBER
    private Long id;
    private String usernameOrPhone;
    private String fullName;
    private String gender;
    private String photoData;

    public SessionUser() {
    }

    public SessionUser(String role, Long id, String usernameOrPhone, String fullName, String gender, String photoData) {
        this.role = role;
        this.id = id;
        this.usernameOrPhone = usernameOrPhone;
        this.fullName = fullName;
        this.gender = gender;
        this.photoData = photoData;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsernameOrPhone() {
        return usernameOrPhone;
    }

    public void setUsernameOrPhone(String usernameOrPhone) {
        this.usernameOrPhone = usernameOrPhone;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getPhotoData() {
        return photoData;
    }

    public void setPhotoData(String photoData) {
        this.photoData = photoData;
    }
}
