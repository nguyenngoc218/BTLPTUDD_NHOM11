package com.example.btlptudd_nhm11.core.models;

import com.google.firebase.Timestamp;
import java.util.List;

public class PriceHistory {
    public String historyId;
    public String buildingId;
    public Timestamp updatedAt;
    public String updatedBy;
    public boolean isInitial;
    public String summaryNote;
    public List<PriceChangeDetail> changes;

    public PriceHistory() {}
}