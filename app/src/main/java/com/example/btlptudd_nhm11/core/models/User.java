package com.example.btlptudd_nhm11.core.models;

import com.google.firebase.Timestamp;
import java.util.List;

public class User {
    public String userId;
    public String fullName;
    public String phone;
    public String email;
    public String cccd;
    public String address;
    public String avatarUrl;
    public String role; // "ADMIN", "EMP", "USER"
    public boolean isActive = true;
    public String status; // "ACTIVE", "LOCKED", "INACTIVE"
    public List<String> assignedBuildingIds;
    public String note;
    public Timestamp createdAt;
    public String createdBy;

    public User() {}
}