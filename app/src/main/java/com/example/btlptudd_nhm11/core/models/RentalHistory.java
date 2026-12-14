package com.example.btlptudd_nhm11.core.models;

import com.google.firebase.Timestamp;

import java.io.Serializable;

public class RentalHistory implements Serializable {
    public String historyId;
    public String tenantId;
    public String tenantName;
    public String contractId;
    public String roomId;
    public String roomName;
    public String buildingId;
    public String buildingName;
    public Timestamp checkInDate;
    public Timestamp checkOutDate;
    public String durationText;
    public String contractDetail;
    public double monthlyRent;
    public String status; // ACTIVE(đang lưu trú)/INACTIVE(đã rời đi)
    public Timestamp createdAt;

    public RentalHistory() {
    }

    public RentalHistory(String historyId, String tenantId, String tenantName,
                         String contractId, String roomId, String roomName,
                         String buildingId, String buildingName,
                         Timestamp checkInDate, Timestamp checkOutDate,
                         String durationText, String contractDetail,
                         double monthlyRent, String status, Timestamp createdAt) {
        this.historyId = historyId;
        this.tenantId = tenantId;
        this.tenantName = tenantName;
        this.contractId = contractId;
        this.roomId = roomId;
        this.roomName = roomName;
        this.buildingId = buildingId;
        this.buildingName = buildingName;
        this.checkInDate = checkInDate;
        this.checkOutDate = checkOutDate;
        this.durationText = durationText;
        this.contractDetail = contractDetail;
        this.monthlyRent = monthlyRent;
        this.status = status;
        this.createdAt = createdAt;
    }

    public String getHistoryId() {
        return historyId;
    }

    public void setHistoryId(String historyId) {
        this.historyId = historyId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getTenantName() {
        return tenantName;
    }

    public void setTenantName(String tenantName) {
        this.tenantName = tenantName;
    }

    public String getContractId() {
        return contractId;
    }

    public void setContractId(String contractId) {
        this.contractId = contractId;
    }

    public String getRoomId() {
        return roomId;
    }

    public void setRoomId(String roomId) {
        this.roomId = roomId;
    }

    public String getRoomName() {
        return roomName;
    }

    public void setRoomName(String roomName) {
        this.roomName = roomName;
    }

    public String getBuildingId() {
        return buildingId;
    }

    public void setBuildingId(String buildingId) {
        this.buildingId = buildingId;
    }

    public String getBuildingName() {
        return buildingName;
    }

    public void setBuildingName(String buildingName) {
        this.buildingName = buildingName;
    }

    public Timestamp getCheckInDate() {
        return checkInDate;
    }

    public void setCheckInDate(Timestamp checkInDate) {
        this.checkInDate = checkInDate;
    }

    public Timestamp getCheckOutDate() {
        return checkOutDate;
    }

    public void setCheckOutDate(Timestamp checkOutDate) {
        this.checkOutDate = checkOutDate;
    }

    public String getDurationText() {
        return durationText;
    }

    public void setDurationText(String durationText) {
        this.durationText = durationText;
    }

    public String getContractDetail() {
        return contractDetail;
    }

    public void setContractDetail(String contractDetail) {
        this.contractDetail = contractDetail;
    }

    public double getMonthlyRent() {
        return monthlyRent;
    }

    public void setMonthlyRent(double monthlyRent) {
        this.monthlyRent = monthlyRent;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}