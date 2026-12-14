package com.example.btlptudd_nhm11.core.firebase;

import android.content.Context;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.User;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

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
        db.collection(FirestoreCollections.USERS)
                .whereEqualTo("role", "EMP")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<User> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        User user = doc.toObject(User.class);
                        user.userId = doc.getId();
                        list.add(user);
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
                                callback.onSuccess();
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
                .addOnSuccessListener(aVoid -> callback.onSuccess())
                .addOnFailureListener(e -> callback.onError("Lỗi cập nhật nhân viên: " + e.getMessage()));
    }
}