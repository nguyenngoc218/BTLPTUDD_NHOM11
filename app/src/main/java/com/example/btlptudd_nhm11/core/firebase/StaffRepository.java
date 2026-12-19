package com.example.btlptudd_nhm11.core.firebase;

import android.content.Context;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StaffRepository {
    private final FirebaseFirestore db;
    private final Context context;

    public StaffRepository(Context context) {
        this.context = context;
        this.db = FirebaseHelper.getFirestore();
    }

    public interface GetStaffListCallback {
        void onSuccess(List<User> staffList);
        void onError(String message);
    }

    public interface AuthActionCallback {
        void onSuccess();
        void onError(String message);
    }

    public void getStaffList(GetStaffListCallback callback) {
        SessionManager sessionManager =
                new SessionManager(context);
        String currentAdminId = sessionManager.getCurrentUserId();
        if (currentAdminId == null || currentAdminId.isEmpty()) {
            currentAdminId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : "";
        }

        if (currentAdminId.isEmpty()) {
            callback.onSuccess(new ArrayList<>());
            return;
        }

        final String adminId = currentAdminId;
        db.collection(FirestoreCollections.USERS)
                .whereEqualTo("createdBy", adminId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<User> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        User user = doc.toObject(User.class);
                        if (user != null && "EMP".equalsIgnoreCase(user.role)) {
                            user.userId = doc.getId();
                            list.add(user);
                        }
                    }

                    list.sort((u1, u2) -> {
                        if (u1.createdAt == null && u2.createdAt == null) return 0;
                        if (u1.createdAt == null) return 1;
                        if (u2.createdAt == null) return -1;
                        return u2.createdAt.compareTo(u1.createdAt);
                    });

                    callback.onSuccess(list);
                })
                .addOnFailureListener(e -> callback.onError("Lỗi tải danh sách nhân viên: " + e.getMessage()));
    }

    public void toggleStaffStatus(String userId, boolean newStatus, AuthActionCallback callback) {
        db.collection(FirestoreCollections.USERS).document(userId)
                .update("isActive", newStatus)
                .addOnSuccessListener(aVoid -> callback.onSuccess())
                .addOnFailureListener(e -> callback.onError("Lỗi cập nhật trạng thái: " + e.getMessage()));
    }

    public void createStaff(User user, String password, AuthActionCallback callback) {
        SessionManager sessionManager =
                new SessionManager(context);
        String currentAdminId = sessionManager.getCurrentUserId();
        if (currentAdminId == null || currentAdminId.isEmpty()) {
            currentAdminId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : "";
        }
        user.createdBy = currentAdminId;

        // Sử dụng Secondary FirebaseApp để không làm Admin bị văng đăng nhập
        FirebaseApp secondaryApp;
        try {
            secondaryApp = FirebaseApp.getInstance("SecondaryStaffAuth");
        } catch (IllegalStateException e) {
            FirebaseOptions options = FirebaseApp.getInstance().getOptions();
            secondaryApp = FirebaseApp.initializeApp(context, options, "SecondaryStaffAuth");
        }

        FirebaseAuth secondaryAuth = FirebaseAuth.getInstance(secondaryApp);

        secondaryAuth.createUserWithEmailAndPassword(user.email, password)
                .addOnSuccessListener(authResult -> {
                    String uid = authResult.getUser().getUid();
                    user.userId = uid;
                    user.role = "EMP";
                    user.isActive = true;
                    user.createdAt = new Timestamp(new Date());

                    // Lưu dữ liệu vào Firestore (dùng app mặc định)
                    db.collection(FirestoreCollections.USERS).document(uid)
                            .set(user)
                            .addOnSuccessListener(aVoid -> {
                                secondaryAuth.signOut(); // Xóa phiên đăng nhập ảo
                                syncBuildingEmployeeIds(uid, user.assignedBuildingIds, user.createdBy, callback);
                            })
                            .addOnFailureListener(e -> {
                                secondaryAuth.signOut();
                                callback.onError("Tạo Auth thành công nhưng lỗi lưu DB: " + e.getMessage());
                            });
                })
                .addOnFailureListener(e -> callback.onError("Lỗi tạo tài khoản: " + e.getMessage()));
    }

    public void updateStaff(User user, AuthActionCallback callback) {
        db.collection(FirestoreCollections.USERS).document(user.userId)
                .set(user, SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    SessionManager sessionManager = new SessionManager(context);
                    String adminId = sessionManager.getCurrentUserId();
                    if (adminId == null || adminId.isEmpty()) {
                        adminId = user.createdBy;
                    }
                    syncBuildingEmployeeIds(user.userId, user.assignedBuildingIds, adminId, callback);
                })
                .addOnFailureListener(e -> callback.onError("Lỗi cập nhật nhân viên: " + e.getMessage()));
    }

    private void syncBuildingEmployeeIds(String staffId, List<String> assignedBuildingIds, String adminUserId, AuthActionCallback callback) {
        if (adminUserId == null || adminUserId.isEmpty()) {
            callback.onSuccess();
            return;
        }

        db.collection(FirestoreCollections.BUILDINGS)
                .whereEqualTo("createdBy", adminUserId)
                .get()
                .addOnSuccessListener(snap -> {
                    if (snap == null || snap.isEmpty()) {
                        callback.onSuccess();
                        return;
                    }

                    WriteBatch batch = db.batch();
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        String bId = doc.getId();
                        DocumentReference bRef =
                                db.collection(FirestoreCollections.BUILDINGS).document(bId);

                        List<String> empList = new ArrayList<>();
                        Object rawEmpList = doc.get("employeeIds");
                        if (rawEmpList instanceof List) {
                            for (Object item : (List<?>) rawEmpList) {
                                if (item != null) {
                                    empList.add(item.toString());
                                }
                            }
                        }

                        boolean isAssigned = assignedBuildingIds != null && assignedBuildingIds.contains(bId);
                        if (isAssigned) {
                            if (!empList.contains(staffId)) {
                                empList.add(staffId);
                            }
                        } else {
                            empList.remove(staffId);
                        }

                        Map<String, Object> updates = new HashMap<>();
                        updates.put("employeeIds", empList);
                        batch.update(bRef, updates);
                    }

                    batch.commit()
                            .addOnSuccessListener(v -> callback.onSuccess())
                            .addOnFailureListener(e -> callback.onSuccess());
                })
                .addOnFailureListener(e -> callback.onSuccess());
    }
}