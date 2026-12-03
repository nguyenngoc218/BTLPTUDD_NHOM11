package com.example.btlptudd_nhm11.core.models;

public class PriceChangeDetail {
    public String category; // "UTILITY" (Điện nước), "SERVICE" (Dịch vụ phụ trợ), "ROOM" (Phòng/Cọc)
    public String label;    // Tên hiển thị (vd: "Tiền phòng", "Điện sinh hoạt")
    public String oldValueText;
    public String newValueText;
    public String deltaText; // (vd: "+ 300 đ" hoặc "- 50.000 đ")

    public PriceChangeDetail() {}

    public PriceChangeDetail(String category, String label, String oldValueText, String newValueText, String deltaText) {
        this.category = category;
        this.label = label;
        this.oldValueText = oldValueText;
        this.newValueText = newValueText;
        this.deltaText = deltaText;
    }
}