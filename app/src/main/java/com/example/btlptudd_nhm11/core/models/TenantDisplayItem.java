package com.example.btlptudd_nhm11.core.models;
import java.io.Serializable;
public class TenantDisplayItem implements Serializable {
    public Tenant tenant;
    public Contract contract;
    public RentalHistory latestHistory;
    public String roomBadge;
    public String buildingId;
    public String buildingName;
    public String roomId;
    public String roomName;
    public int floor;
    public String stayRangeText;
    public String status; //ACTIVE/INACTIVE
    public TenantDisplayItem(){

    }
    public TenantDisplayItem(Tenant tenant, Contract contract, RentalHistory latestHistory,
                             String roomBadge, String buildingId, String buildingName, String roomId,
                             String roomName, int floor, String stayRangeText, String status){
        this.tenant = tenant;
        this.contract = contract;
        this.latestHistory = latestHistory;
        this.roomBadge = roomBadge;
        this.buildingId = buildingId;
        this.buildingName = buildingName;
        this.roomId = roomId;
        this.roomName = roomName;
        this.floor = floor;
        this.stayRangeText = stayRangeText;
        this.status = status;
    }
}
