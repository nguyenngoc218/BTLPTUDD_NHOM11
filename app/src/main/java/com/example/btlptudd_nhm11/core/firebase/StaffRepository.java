package com.example.btlptudd_nhm11.core.firebase;

import android.content.Context;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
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
import java.util.List;
import java.util.Locale;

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

    public interface DuplicateCheckCallback {
        void onResult(boolean isDuplicate, String errorMessage);
    }

    public void getStaffList(GetStaffListCallback callback) {
        SessionManager sessionManager = new SessionManager(context);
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

        db.collection(FirestoreCollections.USERS)
                .whereEqualTo("role", "EMP")
                .whereEqualTo("createdBy", currentAdminId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<User> list = new ArrayList<>();
                    if (queryDocumentSnapshots != null) {
                        for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                            User user = doc.toObject(User.class);
                            if (user != null) {
                                user.userId = doc.getId();
                                list.add(user);
                            }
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

    public void checkDuplicatePhoneAndCccd(String phone, String cccd, String excludeUserId, DuplicateCheckCallback callback) {
        db.collection(FirestoreCollections.USERS)
                .whereEqualTo("phone", phone)
                .get()
                .addOnSuccessListener(phoneSnap -> {
                    boolean phoneDup = false;
                    if (phoneSnap != null && !phoneSnap.isEmpty()) {
                        for (DocumentSnapshot doc : phoneSnap.getDocuments()) {
                            if (excludeUserId == null || !doc.getId().equals(excludeUserId)) {
                                phoneDup = true;
                                break;
                            }
                        }
                    }
                    if (phoneDup) {
                        callback.onResult(true, "Số điện thoại này đã được sử dụng trên hệ thống.");
                        return;
                    }

                    db.collection(FirestoreCollections.USERS)
                            .whereEqualTo("cccd", cccd)
                            .get()
                            .addOnSuccessListener(cccdSnap -> {
                                boolean cccdDup = false;
                                if (cccdSnap != null && !cccdSnap.isEmpty()) {
                                    for (DocumentSnapshot doc : cccdSnap.getDocuments()) {
                                        if (excludeUserId == null || !doc.getId().equals(excludeUserId)) {
                                            cccdDup = true;
                                            break;
                                        }
                                    }
                                }
                                if (cccdDup) {
                                    callback.onResult(true, "Số CCCD này đã tồn tại trên hệ thống.");
                                } else {
                                    callback.onResult(false, null);
                                }
                            })
                            .addOnFailureListener(e -> callback.onResult(true, "Lỗi kiểm tra CCCD: " + e.getMessage()));
                })
                .addOnFailureListener(e -> callback.onResult(true, "Lỗi kiểm tra SĐT: " + e.getMessage()));
    }

    public void createStaff(User user, String password, AuthActionCallback callback) {
        SessionManager sessionManager = new SessionManager(context);
        String currentAdminId = sessionManager.getCurrentUserId();
        if (currentAdminId == null || currentAdminId.isEmpty()) {
            currentAdminId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : "";
        }
        user.createdBy = currentAdminId;
        user.email = user.email != null ? user.email.trim().toLowerCase(Locale.ROOT) : "";
        user.fullName = ValidationUtils.capitalizeName(user.fullName);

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
                .addOnFailureListener(e -> callback.onError("Lỗi tạo tài khoản: " + AuthRepository.getVietnameseErrorMessage(e)));
    }

    public void updateStaff(User user, AuthActionCallback callback) {
        if (user.fullName != null) {
            user.fullName = ValidationUtils.capitalizeName(user.fullName);
        }
        if (user.email != null) {
            user.email = user.email.trim().toLowerCase(Locale.ROOT);
        }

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
                        DocumentReference bRef = db.collection(FirestoreCollections.BUILDINGS).document(bId);

                        boolean isAssigned = assignedBuildingIds != null && assignedBuildingIds.contains(bId);
                        if (isAssigned) {
                            batch.update(bRef, "employeeIds", FieldValue.arrayUnion(staffId));
                        } else {
                            batch.update(bRef, "employeeIds", FieldValue.arrayRemove(staffId));
                        }
                    }

                    batch.commit()
                            .addOnSuccessListener(v -> callback.onSuccess())
                            .addOnFailureListener(e -> callback.onError("Lỗi đồng bộ phân công tòa nhà: " + e.getMessage()));
                })
                .addOnFailureListener(e -> callback.onError("Lỗi truy vấn tòa nhà: " + e.getMessage()));
    }
}
