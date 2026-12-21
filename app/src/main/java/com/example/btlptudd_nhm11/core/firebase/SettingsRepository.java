package com.example.btlptudd_nhm11.core.firebase;

import android.content.Context;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.PriceChangeDetail;
import com.example.btlptudd_nhm11.core.models.PriceConfig;
import com.example.btlptudd_nhm11.core.models.PriceHistory;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class SettingsRepository {
    private final FirebaseFirestore db;
    private final SessionManager sessionManager;

    public SettingsRepository(Context context) {
        this.db = FirebaseHelper.getFirestore();
        this.sessionManager = new SessionManager(context);
    }

    public interface GetPriceConfigCallback {
        void onSuccess(PriceConfig config);
        void onError(String message);
    }

    public interface SavePriceConfigCallback {
        void onSuccess();
        void onError(String message);
    }

    /**
     * Lấy cấu hình giá của một tòa nhà. Nếu chưa có, tạo cấu hình mặc định (tạm thời trên Client).
     */
    public void getPriceConfig(String buildingId, GetPriceConfigCallback callback) {
        db.collection(FirestoreCollections.PRICE_CONFIGS)
                .whereEqualTo("buildingId", buildingId)
                .limit(1)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (!queryDocumentSnapshots.isEmpty()) {
                        DocumentSnapshot doc = queryDocumentSnapshots.getDocuments().get(0);
                        PriceConfig config = doc.toObject(PriceConfig.class);
                        if (config != null) {
                            config.priceConfigId = doc.getId(); // gán ID phòng trường hợp sửa
                            callback.onSuccess(config);
                        } else {
                            callback.onError("Lỗi ánh xạ dữ liệu PriceConfig.");
                        }
                    } else {
                        // Chưa có cấu hình -> Trả về một đối tượng mặc định
                        PriceConfig defaultConfig = new PriceConfig();
                        defaultConfig.buildingId = buildingId;
                        defaultConfig.electricityPrice = 3500; // Giá điện trung bình 3.5k
                        defaultConfig.waterPrice = 25000;      // Giá nước 25k/khối
                        callback.onSuccess(defaultConfig);
                    }
                })
                .addOnFailureListener(e -> callback.onError("Lỗi lấy thông tin cài đặt giá: " + e.getMessage()));
    }

    /**
     * Lưu hoặc cập nhật cấu hình giá cho tòa nhà, kèm theo việc lưu log lịch sử
     */
    public void savePriceConfig(PriceConfig newConfig, SavePriceConfigCallback callback) {
        String adminId = sessionManager.getCurrentUserId();
        if (adminId == null) {
            callback.onError("Bạn chưa đăng nhập hoặc phiên làm việc đã hết hạn.");
            return;
        }

        newConfig.updatedAt = new Timestamp(new Date());
        newConfig.createdBy = adminId;

        DocumentReference docRef = db.collection(FirestoreCollections.PRICE_CONFIGS).document(newConfig.buildingId);

        // Fetch old config to compare
        docRef.get().addOnSuccessListener(documentSnapshot -> {
            PriceConfig oldConfig = null;
            if (documentSnapshot.exists()) {
                oldConfig = documentSnapshot.toObject(PriceConfig.class);
            }

            if (newConfig.priceConfigId == null || newConfig.priceConfigId.isEmpty()) {
                newConfig.priceConfigId = docRef.getId();
                newConfig.createdAt = new Timestamp(new Date());
                newConfig.createdBy = adminId;
            }

            final PriceConfig finalOldConfig = oldConfig;
            docRef.set(newConfig, SetOptions.merge())
                    .addOnSuccessListener(aVoid -> {
                        savePriceHistoryLog(finalOldConfig, newConfig, adminId, docRef);
                        callback.onSuccess();
                    })
                    .addOnFailureListener(e -> callback.onError("Lỗi lưu cấu hình: " + e.getMessage()));
        }).addOnFailureListener(e -> callback.onError("Lỗi kiểm tra cấu hình cũ: " + e.getMessage()));
    }

    private void savePriceHistoryLog(PriceConfig oldConfig, PriceConfig newConfig, String adminId, DocumentReference parentRef) {
        PriceHistory history = new PriceHistory();
        history.historyId = parentRef.collection("history").document().getId();
        history.buildingId = newConfig.buildingId;
        history.updatedAt = new Timestamp(new Date());
        history.updatedBy = adminId;
        
        history.changes = new ArrayList<>();
        
        if (oldConfig == null) {
            history.isInitial = true;
            history.summaryNote = "Thiết lập giá khởi tạo cho tòa nhà.";
        } else {
            history.isInitial = false;
            history.summaryNote = "Cập nhật đơn giá & dịch vụ";
            
            // Compare fields
            if (oldConfig.defaultRoomPrice != newConfig.defaultRoomPrice) {
                double diff = newConfig.defaultRoomPrice - oldConfig.defaultRoomPrice;
                String deltaText = (diff > 0 ? "+ " : "- ") + String.format("%,d đ", (long) Math.abs(diff));
                history.changes.add(new PriceChangeDetail(
                        "ROOM", "Tiền phòng", 
                        String.format("%,d đ", (long) oldConfig.defaultRoomPrice), 
                        String.format("%,d đ", (long) newConfig.defaultRoomPrice), 
                        deltaText));
            }
            if (oldConfig.defaultDeposit != newConfig.defaultDeposit) {
                double diff = newConfig.defaultDeposit - oldConfig.defaultDeposit;
                String deltaText = (diff > 0 ? "+ " : "- ") + String.format("%,d đ", (long) Math.abs(diff));
                history.changes.add(new PriceChangeDetail(
                        "ROOM", "Tiền cọc", 
                        String.format("%,d đ", (long) oldConfig.defaultDeposit), 
                        String.format("%,d đ", (long) newConfig.defaultDeposit), 
                        deltaText));
            }
            if (oldConfig.electricityPrice != newConfig.electricityPrice) {
                double diff = newConfig.electricityPrice - oldConfig.electricityPrice;
                String deltaText = (diff > 0 ? "+ " : "- ") + String.format("%,d đ", (long) Math.abs(diff));
                history.changes.add(new PriceChangeDetail(
                        "UTILITY", "Đơn giá Điện", 
                        String.format("%,d đ", (long) oldConfig.electricityPrice), 
                        String.format("%,d đ", (long) newConfig.electricityPrice), 
                        deltaText));
            }
            if (oldConfig.waterPrice != newConfig.waterPrice) {
                double diff = newConfig.waterPrice - oldConfig.waterPrice;
                String deltaText = (diff > 0 ? "+ " : "- ") + String.format("%,d đ", (long) Math.abs(diff));
                history.changes.add(new PriceChangeDetail(
                        "UTILITY", "Đơn giá Nước", 
                        String.format("%,d đ", (long) oldConfig.waterPrice), 
                        String.format("%,d đ", (long) newConfig.waterPrice), 
                        deltaText));
            }
            if (oldConfig.defaultContractMonths != newConfig.defaultContractMonths) {
                int diff = newConfig.defaultContractMonths - oldConfig.defaultContractMonths;
                String deltaText = (diff > 0 ? "+ " : "- ") + Math.abs(diff) + " tháng";
                history.changes.add(new PriceChangeDetail(
                        "ROOM", "Kỳ hạn hợp đồng", 
                        oldConfig.defaultContractMonths + " tháng", 
                        newConfig.defaultContractMonths + " tháng", 
                        deltaText));
            }
        }
        
        parentRef.collection("history").document(history.historyId).set(history);
    }
}