package com.example.btlptudd_nhm11.core.firebase;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.Maintenance;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MaintenanceRepository {

    private final FirebaseFirestore db;

    public MaintenanceRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    // INTERFACES CALLBACK
    public interface OnMaintenanceLoadedListener {
        void onSuccess(List<Maintenance> reports);
        void onFailure(Exception e);
    }

    public interface OnSingleMaintenanceLoadedListener {
        void onSuccess(Maintenance report);
        void onFailure(Exception e);
    }

    public interface OnActionCompleteListener {
        void onSuccess();
        void onFailure(Exception e);
    }

    // 1. THÊM SỬA CHỮA MỚI
    public void addMaintenance(Maintenance report, OnActionCompleteListener listener) {
        if (report == null) {
            if (listener != null) {
                listener.onFailure(new IllegalArgumentException("Dữ liệu phiếu sửa chữa không hợp lệ"));
            }
            return;
        }

        String newId = db.collection(FirestoreCollections.MAINTENANCE).document().getId();
        Timestamp now = Timestamp.now();

        report.maintenanceId = newId;
        report.status = "COMPLETED";
        report.createdAt = now;
        report.completedAt = now;

        if (report.beforeImages == null) {
            report.beforeImages = new ArrayList<>();
        }
        if (report.afterImages == null) {
            report.afterImages = new ArrayList<>();
        }

        db.collection(FirestoreCollections.MAINTENANCE)
                .document(newId)
                .set(report)
                .addOnSuccessListener(unused -> {
                    if (listener != null) listener.onSuccess();
                })
                .addOnFailureListener(e -> {
                    if (listener != null) listener.onFailure(e);
                });
    }

    // 2. LẤY CHI TIẾT 1 PHIẾU ĐỂ CHỈNH SỬA
    public void getMaintenanceById(String maintenanceId, OnSingleMaintenanceLoadedListener listener) {
        if (maintenanceId == null || maintenanceId.isEmpty()) {
            if (listener != null) {
                listener.onFailure(new IllegalArgumentException("Thiếu mã phiếu sửa chữa"));
            }
            return;
        }

        db.collection(FirestoreCollections.MAINTENANCE)
                .document(maintenanceId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        Maintenance item = doc.toObject(Maintenance.class);
                        if (item != null) {
                            item.maintenanceId = doc.getId();
                        }
                        if (listener != null) listener.onSuccess(item);
                    } else {
                        if (listener != null) {
                            listener.onFailure(new Exception("Không tìm thấy phiếu sửa chữa"));
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    if (listener != null) listener.onFailure(e);
                });
    }

    // 3. CẬP NHẬT THÔNG TIN PHIẾU SỬA CHỮA
    public void updateMaintenance(Maintenance report, OnActionCompleteListener listener) {
        if (report == null || report.maintenanceId == null || report.maintenanceId.isEmpty()) {
            if (listener != null) {
                listener.onFailure(new IllegalArgumentException("Thiếu mã phiếu sửa chữa để cập nhật"));
            }
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("buildingId", report.buildingId);
        updates.put("roomId", report.roomId);
        updates.put("title", report.title);
        updates.put("description", report.description);
        updates.put("priority", report.priority);
        updates.put("handledBy", report.handledBy);
        updates.put("technicianPhone", report.technicianPhone);
        updates.put("technicianNote", report.technicianNote);
        updates.put("solution", report.solution);
        updates.put("repairCost", report.repairCost);
        updates.put("beforeImages", report.beforeImages != null ? report.beforeImages : new ArrayList<>());
        updates.put("afterImages", report.afterImages != null ? report.afterImages : new ArrayList<>());
        updates.put("status", "COMPLETED");
        if (report.completedAt == null) {
            updates.put("completedAt", Timestamp.now());
        }

        db.collection(FirestoreCollections.MAINTENANCE)
                .document(report.maintenanceId)
                .update(updates)
                .addOnSuccessListener(unused -> {
                    if (listener != null) listener.onSuccess();
                })
                .addOnFailureListener(e -> {
                    if (listener != null) listener.onFailure(e);
                });
    }

    // 4. LẤY DANH SÁCH PHIẾU SỬA CHỮA THEO TÒA NHÀ
    public void getMaintenancesByBuilding(String buildingId, OnMaintenanceLoadedListener listener) {
        db.collection(FirestoreCollections.MAINTENANCE)
                .whereEqualTo("buildingId", buildingId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Maintenance> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        Maintenance item = doc.toObject(Maintenance.class);
                        if (item != null) {
                            item.maintenanceId = doc.getId();
                            list.add(item);
                        }
                    }
                    // Sắp xếp mới nhất lên trước ở client để tránh lỗi thiếu Composite Index trên Firestore
                    java.util.Collections.sort(list, (a, b) -> {
                        Timestamp ta = a != null ? (a.completedAt != null ? a.completedAt : a.createdAt) : null;
                        Timestamp tb = b != null ? (b.completedAt != null ? b.completedAt : b.createdAt) : null;
                        if (ta == null && tb == null) return 0;
                        if (ta == null) return 1;
                        if (tb == null) return -1;
                        return tb.compareTo(ta);
                    });
                    if (listener != null) listener.onSuccess(list);
                })
                .addOnFailureListener(e -> {
                    if (listener != null) listener.onFailure(e);
                });
    }

    // 5. LẤY DANH SÁCH PHIẾU SỬA CHỮA THEO PHÒNG TRỌ
    public void getMaintenancesByRoom(String roomId, OnMaintenanceLoadedListener listener) {
        db.collection(FirestoreCollections.MAINTENANCE)
                .whereEqualTo("roomId", roomId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Maintenance> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        Maintenance item = doc.toObject(Maintenance.class);
                        if (item != null) {
                            item.maintenanceId = doc.getId();
                            list.add(item);
                        }
                    }
                    if (listener != null) listener.onSuccess(list);
                })
                .addOnFailureListener(e -> {
                    if (listener != null) listener.onFailure(e);
                });
    }

    // 6. XÓA PHIẾU SỬA CHỮA
    public void deleteMaintenance(String maintenanceId, OnActionCompleteListener listener) {
        if (maintenanceId == null || maintenanceId.isEmpty()) {
            if (listener != null) {
                listener.onFailure(new IllegalArgumentException("Không tìm thấy ID phiếu sửa chữa"));
            }
            return;
        }

        db.collection(FirestoreCollections.MAINTENANCE)
                .document(maintenanceId)
                .delete()
                .addOnSuccessListener(unused -> {
                    if (listener != null) listener.onSuccess();
                })
                .addOnFailureListener(e -> {
                    if (listener != null) listener.onFailure(e);
                });
    }
}