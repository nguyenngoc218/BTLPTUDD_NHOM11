package com.example.btlptudd_nhm11.core.firebase;

import android.content.Context;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Date;

public class AuthRepository {
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final SessionManager sessionManager;

    public AuthRepository(Context context) {
        this.auth = FirebaseHelper.getAuth();
        this.db = FirebaseHelper.getFirestore();
        this.sessionManager = new SessionManager(context);
    }

    public interface AuthCallback {
        void onSuccess();
        void onError(String message);
    }

    /**
     * Đăng nhập
     */
    public void login(String email, String password, AuthCallback callback) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser != null) {
                        checkUserStatusAndSaveSession(firebaseUser.getUid(), callback);
                    } else {
                        callback.onError("Không thể lấy thông tin tài khoản.");
                    }
                })
                .addOnFailureListener(e -> callback.onError("Đăng nhập thất bại: " + e.getMessage()));
    }

    /**
     * Kiểm tra trạng thái User trên Firestore và lưu vào Session
     */
    private void checkUserStatusAndSaveSession(String uid, AuthCallback callback) {
        db.collection(FirestoreCollections.USERS).document(uid)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        User user = documentSnapshot.toObject(User.class);
                        if (user != null) {
                            boolean isLocked = !user.isActive
                                    || "LOCKED".equalsIgnoreCase(user.status)
                                    || "INACTIVE".equalsIgnoreCase(user.status);
                            if (isLocked) {
                                auth.signOut();
                                sessionManager.clearSession();
                                callback.onError("Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên.");
                            } else {
                                // Lưu session và trả về thành công
                                sessionManager.saveSession(user.userId, user.fullName, user.role);
                                callback.onSuccess();
                            }
                        } else {
                            auth.signOut();
                            callback.onError("Lỗi parse dữ liệu người dùng.");
                        }
                    } else {
                        auth.signOut();
                        callback.onError("Tài khoản không tồn tại trên hệ thống dữ liệu.");
                    }
                })
                .addOnFailureListener(e -> {
                    auth.signOut();
                    callback.onError("Lỗi lấy thông tin người dùng: " + e.getMessage());
                });
    }

    /**
     * Đăng ký
     */
    public void register(String email, String password, String fullName, String phone, String role, AuthCallback callback) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser != null) {
                        saveNewUserToFirestore(firebaseUser.getUid(), email, fullName, phone, role, callback);
                    }
                })
                .addOnFailureListener(e -> callback.onError("Đăng ký thất bại: " + e.getMessage()));
    }

    /**
     * Lưu thông tin User mới vào Firestore
     */
    private void saveNewUserToFirestore(String uid, String email, String fullName, String phone, String role, AuthCallback callback) {
        User newUser = new User();
        newUser.userId = uid;
        newUser.email = email;
        newUser.fullName = fullName;
        newUser.phone = phone;
        newUser.role = role;
        newUser.isActive = true;
        newUser.createdAt = new Timestamp(new Date());
        // createdBy có thể null nếu tự đăng ký

        db.collection(FirestoreCollections.USERS).document(uid)
                .set(newUser)
                .addOnSuccessListener(aVoid -> {
                    // Đăng ký xong có thể buộc đăng nhập lại hoặc lưu session luôn
                    sessionManager.saveSession(newUser.userId, newUser.fullName, newUser.role);
                    callback.onSuccess();
                })
                .addOnFailureListener(e -> {
                    // Nếu lỗi lưu Firestore thì nên xóa tài khoản Auth để tránh rác (tùy chọn)
                    if (auth.getCurrentUser() != null) {
                        auth.getCurrentUser().delete();
                    }
                    callback.onError("Lỗi lưu thông tin người dùng: " + e.getMessage());
                });
    }

    /**
     * Quên mật khẩu
     */
    public void sendPasswordResetEmail(String email, AuthCallback callback) {
        auth.sendPasswordResetEmail(email)
                .addOnSuccessListener(aVoid -> callback.onSuccess())
                .addOnFailureListener(e -> callback.onError("Lỗi gửi email khôi phục: " + e.getMessage()));
    }
}
