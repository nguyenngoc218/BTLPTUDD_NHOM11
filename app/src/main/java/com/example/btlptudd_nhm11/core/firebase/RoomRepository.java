package com.example.btlptudd_nhm11.core.firebase;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RoomRepository {

    private final FirebaseFirestore db;

    public RoomRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    public interface OnRoomsLoadedListener {
        void onSuccess(List<Room> rooms);
        void onFailure(Exception e);
    }

    public interface OnRoomStatsLoadedListener {
        void onLoaded(int totalRoomsInDb, int occupiedCount, int vacantCount);
    }

    public interface OnActionCompleteListener {
        void onSuccess();
        void onFailure(Exception e);
    }
    public interface OnRoomTenantNamesLoadedListener {
        void onSuccess(Map<String, String> roomTenantNames);
        void onFailure(Exception e);
    }

    // [CẬP NHẬT] Truy vấn hợp đồng theo buildingId + khách thuê để lấy tên người đại diện ký hợp đồng theo từng phòng
    public void getRoomRepresentativeNames(String buildingId, OnRoomTenantNamesLoadedListener listener) {
        if (ValidationUtils.isEmpty(buildingId)) {
            listener.onSuccess(new HashMap<>());
            return;
        }

        FirebaseFirestore db = FirebaseHelper.getFirestore();
        db.collection(FirestoreCollections.CONTRACTS)
                .whereEqualTo("buildingId", buildingId)
                .get()
                .addOnSuccessListener(contractSnap -> {
                    // Ưu tiên hợp đồng đang hiệu lực (ACTIVE) nếu có nhiều hợp đồng trên cùng 1 phòng
                    Map<String, String> roomToTenantId = new HashMap<>();
                    for (QueryDocumentSnapshot cDoc : contractSnap) {
                        String cRoomId = cDoc.getString("roomId");
                        String cTenantId = cDoc.getString("tenantId");
                        String cStatus = cDoc.getString("status");
                        if (!ValidationUtils.isEmpty(cRoomId) && !ValidationUtils.isEmpty(cTenantId)) {
                            String rKey = cRoomId.trim();
                            if (!roomToTenantId.containsKey(rKey)
                                    || TenantContractFirestoreRepository.STATUS_ACTIVE.equalsIgnoreCase(cStatus)) {
                                roomToTenantId.put(rKey, cTenantId.trim());
                            }
                        }
                    }

                    if (roomToTenantId.isEmpty()) {
                        listener.onSuccess(new HashMap<>());
                        return;
                    }

                    db.collection(FirestoreCollections.TENANTS)
                            .get()
                            .addOnSuccessListener(tenantSnap -> {
                                Map<String, String> tenantIdToName = new HashMap<>();
                                for (QueryDocumentSnapshot tDoc : tenantSnap) {
                                    String tId = tDoc.getString("tenantId");
                                    if (ValidationUtils.isEmpty(tId)) {
                                        tId = tDoc.getId();
                                    }
                                    String fullName = tDoc.getString("fullName");
                                    if (ValidationUtils.isEmpty(fullName)) {
                                        fullName = tDoc.getString("name");
                                    }
                                    if (!ValidationUtils.isEmpty(tId) && !ValidationUtils.isEmpty(fullName)) {
                                        tenantIdToName.put(tId.trim(), fullName.trim());
                                    }
                                }

                                Map<String, String> result = new HashMap<>();
                                for (Map.Entry<String, String> entry : roomToTenantId.entrySet()) {
                                    String repName = tenantIdToName.get(entry.getValue());
                                    if (!ValidationUtils.isEmpty(repName)) {
                                        result.put(entry.getKey(), repName);
                                    }
                                }
                                listener.onSuccess(result);
                            })
                            .addOnFailureListener(listener::onFailure);
                })
                .addOnFailureListener(listener::onFailure);
    }

    // 1. Lấy danh sách phòng theo buildingId
    public void getRoomsByBuilding(String buildingId, OnRoomsLoadedListener listener) {
        if (ValidationUtils.isEmpty(buildingId)) {
            listener.onSuccess(new ArrayList<>());
            return;
        }

        db.collection(FirestoreCollections.ROOMS)
                .whereEqualTo("buildingId", buildingId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Room> rooms = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        Room room = doc.toObject(Room.class);
                        if (room != null) {
                            room.roomId = doc.getId();
                            rooms.add(room);
                        }
                    }
                    listener.onSuccess(rooms);
                })
                .addOnFailureListener(listener::onFailure);
    }

    // 2. Thống kê số phòng đang thuê / đang trống của tòa nhà
    public void getRoomStatsByBuilding(String buildingId, OnRoomStatsLoadedListener listener) {
        if (ValidationUtils.isEmpty(buildingId)) {
            listener.onLoaded(0, 0, 0);
            return;
        }

        db.collection(FirestoreCollections.ROOMS)
                .whereEqualTo("buildingId", buildingId)
                .get()
                .addOnSuccessListener(snapshots -> {
                    int total = snapshots.size();
                    int occupied = 0;
                    int vacant = 0;

                    for (DocumentSnapshot doc : snapshots) {
                        Room room = doc.toObject(Room.class);
                        if (room != null && room.status != null) {
                            if ("OCCUPIED".equalsIgnoreCase(room.status)) {
                                occupied++;
                            } else if ("VACANT".equalsIgnoreCase(room.status)) {
                                vacant++;
                            }
                        }
                    }
                    listener.onLoaded(total, occupied, vacant);
                })
                .addOnFailureListener(e -> listener.onLoaded(0, 0, 0));
    }

    // 3. Thêm mới 1 phòng trọ
    public void addRoom(Room room, OnActionCompleteListener listener) {
        DocumentReference docRef = db.collection(FirestoreCollections.ROOMS).document();
        room.roomId = docRef.getId();
        room.createdAt = Timestamp.now();
        room.updatedAt = Timestamp.now();
        if (room.status == null || room.status.isEmpty()) {
            room.status = "VACANT";
        }
        if (room.equipment == null) {
            room.equipment = new ArrayList<>();
        }

        docRef.set(room)
                .addOnSuccessListener(unused -> listener.onSuccess())
                .addOnFailureListener(listener::onFailure);
    }

    // 3b. Nhân bản nhiều phòng cùng lúc (WriteBatch)
    public void addMultipleRooms(List<Room> rooms, OnActionCompleteListener listener) {
        if (rooms == null || rooms.isEmpty()) {
            listener.onSuccess();
            return;
        }

        WriteBatch batch = db.batch();
        Timestamp now = Timestamp.now();

        for (Room room : rooms) {
            DocumentReference docRef = db.collection(FirestoreCollections.ROOMS).document();
            room.roomId = docRef.getId();
            room.createdAt = now;
            room.updatedAt = now;
            if (room.status == null || room.status.isEmpty()) {
                room.status = "VACANT";
            }
            if (room.equipment == null) {
                room.equipment = new ArrayList<>();
            }
            batch.set(docRef, room);
        }

        batch.commit()
                .addOnSuccessListener(unused -> listener.onSuccess())
                .addOnFailureListener(listener::onFailure);
    }

    // 4. Cập nhật thông tin phòng trọ
    public void updateRoom(Room room, OnActionCompleteListener listener) {
        if (room.roomId == null || room.roomId.isEmpty()) {
            listener.onFailure(new IllegalArgumentException("Không tìm thấy ID phòng"));
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("roomName", room.roomName);
        updates.put("floor", room.floor);
        updates.put("area", room.area);
        updates.put("roomPrice", room.roomPrice);
        updates.put("deposit", room.deposit);
        updates.put("equipment", room.equipment);
        updates.put("status", room.status);
        updates.put("description", room.description);
        updates.put("updatedAt", Timestamp.now());

        db.collection(FirestoreCollections.ROOMS)
                .document(room.roomId)
                .update(updates)
                .addOnSuccessListener(unused -> listener.onSuccess())
                .addOnFailureListener(listener::onFailure);
    }

    // 5. Xóa phòng trọ
    public void deleteRoom(String roomId, OnActionCompleteListener listener) {
        db.collection(FirestoreCollections.ROOMS)
                .document(roomId)
                .delete()
                .addOnSuccessListener(unused -> listener.onSuccess())
                .addOnFailureListener(listener::onFailure);
    }
}