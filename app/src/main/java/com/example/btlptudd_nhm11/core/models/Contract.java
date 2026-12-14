package com.example.btlptudd_nhm11.core.models;

import com.google.firebase.Timestamp;

import java.io.Serializable;

public class Contract implements Serializable {
    public String contractId;
    public String roomId;
    public String buildingId;
    public String tenantId;
    public Timestamp startDate;
    public Timestamp endDate;
    public Timestamp actualEndDate;
    public double roomPrice;
    public double deposit;
    public String status;           // ACTIVE / EXPIRED / TERMINATED
    public String terminationReason;
    public Timestamp createdAt;

    public Contract() {
    }

    public Contract(String contractId, String roomId, String buildingId, String tenantId,
                    Timestamp startDate, Timestamp endDate, Timestamp actualEndDate,
                    double roomPrice, double deposit, String status,
                    String terminationReason, Timestamp createdAt) {
        this.contractId = contractId;
        this.roomId = roomId;
        this.buildingId = buildingId;
        this.tenantId = tenantId;
        this.startDate = startDate;
        this.endDate = endDate;
        this.actualEndDate = actualEndDate;
        this.roomPrice = roomPrice;
        this.deposit = deposit;
        this.status = status;
        this.terminationReason = terminationReason;
        this.createdAt = createdAt;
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

    public String getBuildingId() {
        return buildingId;
    }

    public void setBuildingId(String buildingId) {
        this.buildingId = buildingId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public Timestamp getStartDate() {
        return startDate;
    }

    public void setStartDate(Timestamp startDate) {
        this.startDate = startDate;
    }

    public Timestamp getEndDate() {
        return endDate;
    }

    public void setEndDate(Timestamp endDate) {
        this.endDate = endDate;
    }

    public Timestamp getActualEndDate() {
        return actualEndDate;
    }

    public void setActualEndDate(Timestamp actualEndDate) {
        this.actualEndDate = actualEndDate;
    }

    public double getRoomPrice() {
        return roomPrice;
    }

    public void setRoomPrice(double roomPrice) {
        this.roomPrice = roomPrice;
    }

    public double getDeposit() {
        return deposit;
    }

    public void setDeposit(double deposit) {
        this.deposit = deposit;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTerminationReason() {
        return terminationReason;
    }

    public void setTerminationReason(String terminationReason) {
        this.terminationReason = terminationReason;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}