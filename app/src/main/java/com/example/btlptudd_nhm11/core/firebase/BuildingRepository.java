package com.example.btlptudd_nhm11.core.firebase;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.Building;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BuildingRepository {

    private final FirebaseFirestore db;
    private static final String COLLECTION_BUILDINGS = "buildings";

    public BuildingRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    // INTERFACES CALLBACK
    public interface OnBuildingsLoadedListener {
        void onSuccess(List<Building> buildings);
        void onFailure(Exception e);
    }

    public interface OnActionCompleteListener {
        void onSuccess();
        void onFailure(Exception e);
    }

    // 1. LẤY DANH SÁCH TÒA NHÀ (PHÂN QUYỀN ADMIN / NHÂN VIÊN)
    /**
     * - Admin: Chỉ lấy danh sách tòa nhà do Admin này tạo (createdBy == currentUserId).
     * - Nhân viên: Chỉ lấy những tòa nhà có UID nằm trong mảng employeeIds.
     */
    public void getBuildings(boolean isAdmin, String currentUserId, OnBuildingsLoadedListener listener) {
        if (currentUserId == null || currentUserId.isEmpty()) {
            listener.onSuccess(new ArrayList<>());
            return;
        }

        Query query;
        if (isAdmin) {
            query = db.collection(FirestoreCollections.BUILDINGS)
                    .whereEqualTo("createdBy", currentUserId);
        } else {
            query = db.collection(FirestoreCollections.BUILDINGS)
                    .whereArrayContains("employeeIds", currentUserId);
        }

        query.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Building> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        Building building = doc.toObject(Building.class);
                        if (building != null) {
                            building.buildingId = doc.getId();
                            list.add(building);
                        }
                    }

                    // Sắp xếp mới nhất lên đầu ở Client để tránh lỗi thiếu Composite Index
                    list.sort((b1, b2) -> {
                        if (b1.createdAt == null && b2.createdAt == null) return 0;
                        if (b1.createdAt == null) return 1;
                        if (b2.createdAt == null) return -1;
                        return b2.createdAt.compareTo(b1.createdAt);
                    });

                    listener.onSuccess(list);
                })
                .addOnFailureListener(listener::onFailure);
    }

    // 2. THÊM MỚI TÒA NHÀ
    public void addBuilding(Building building, OnActionCompleteListener listener) {
        String newId = db.collection(FirestoreCollections.BUILDINGS).document().getId();
        building.buildingId = newId;
        building.createdAt = Timestamp.now();
        building.updatedAt = Timestamp.now();
        if (building.employeeIds == null) {
            building.employeeIds = new ArrayList<>();
        }

        db.collection(FirestoreCollections.BUILDINGS)
                .document(newId)
                .set(building)
                .addOnSuccessListener(unused -> listener.onSuccess())
                .addOnFailureListener(listener::onFailure);
    }

    // 3. CẬP NHẬT THÔNG TIN TÒA NHÀ
    public void updateBuilding(Building building, OnActionCompleteListener listener) {
        if (building.buildingId == null || building.buildingId.isEmpty()) {
            listener.onFailure(new IllegalArgumentException("Không tìm thấy ID tòa nhà"));
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("buildingName", building.buildingName);
        updates.put("address", building.address);
        updates.put("totalFloors", building.totalFloors);
        updates.put("totalRooms", building.totalRooms);
        updates.put("updatedAt", Timestamp.now());

        db.collection(FirestoreCollections.BUILDINGS)
                .document(building.buildingId)
                .update(updates)
                .addOnSuccessListener(unused -> listener.onSuccess())
                .addOnFailureListener(listener::onFailure);
    }

    // 4. XÓA TÒA NHÀ
    public void deleteBuilding(String buildingId, OnActionCompleteListener listener) {
        db.collection(FirestoreCollections.BUILDINGS)
                .document(buildingId)
                .delete()
                .addOnSuccessListener(unused -> listener.onSuccess())
                .addOnFailureListener(listener::onFailure);
    }
}