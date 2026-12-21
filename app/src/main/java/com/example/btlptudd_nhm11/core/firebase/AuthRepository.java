package com.example.btlptudd_nhm11.core.firebase;

import android.content.Context;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Date;
import java.util.Locale;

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
     * Dịch thông báo lỗi Firebase Auth sang tiếng Việt rõ ràng
     */
    public static String getVietnameseErrorMessage(Exception e) {
        if (e == null) return "Đã xảy ra lỗi không xác định.";
        String message = e.getMessage() != null ? e.getMessage() : "";

        if (e instanceof FirebaseAuthInvalidCredentialsException
                || message.contains("INVALID_LOGIN_CREDENTIALS")
                || message.contains("invalid credential")
                || message.contains("password is invalid")) {
            return "Email hoặc mật khẩu không đúng.";
        }

        if (e instanceof FirebaseAuthInvalidUserException
                || message.contains("user not found")
                || message.contains("user may have been deleted")
                || message.contains("USER_DISABLED")) {
            return "Tài khoản không tồn tại hoặc đã bị khóa.";
        }

        if (e instanceof FirebaseNetworkException
                || message.contains("network error")
                || message.contains("UNAVAILABLE")
                || message.contains("A network error has occurred")) {
            return "Không có kết nối mạng, vui lòng thử lại.";
        }

        if (e instanceof FirebaseAuthUserCollisionException
                || message.contains("email address is already in use")) {
            return "Email này đã được sử dụng bởi tài khoản khác.";
        }

        if (e instanceof FirebaseAuthWeakPasswordException
                || message.contains("password should be at least")) {
            return "Mật khẩu quá yếu, phải chứa ít nhất 8 ký tự.";
        }

        if (message.contains("blocked") || message.contains("disabled")) {
            return "Tài khoản đã bị khóa.";
        }

        return "Thao tác thất bại: " + message;
    }

    /**
     * Đăng nhập
     */
    public void login(String email, String password, AuthCallback callback) {
        String cleanEmail = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
        auth.signInWithEmailAndPassword(cleanEmail, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser != null) {
                        checkUserStatusAndSaveSession(firebaseUser.getUid(), callback);
                    } else {
                        callback.onError("Không thể lấy thông tin tài khoản.");
                    }
                })
                .addOnFailureListener(e -> callback.onError(getVietnameseErrorMessage(e)));
    }

    /**
     * Kiểm tra trạng thái User trên Firestore và lưu vào Session
     */
    public void checkUserStatusAndSaveSession(String uid, AuthCallback callback) {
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
                                sessionManager.saveSession(user.userId != null ? user.userId : uid, user.fullName, user.role);
                                callback.onSuccess();
                            }
                        } else {
                            auth.signOut();
                            sessionManager.clearSession();
                            callback.onError("Lỗi parse dữ liệu người dùng.");
                        }
                    } else {
                        auth.signOut();
                        sessionManager.clearSession();
                        callback.onError("Tài khoản không tồn tại trên hệ thống dữ liệu.");
                    }
                })
                .addOnFailureListener(e -> {
                    auth.signOut();
                    sessionManager.clearSession();
                    callback.onError(getVietnameseErrorMessage(e));
                });
    }

    /**
     * Đăng ký
     */
    public void register(String email, String password, String fullName, String phone, String role, AuthCallback callback) {
        String cleanEmail = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
        String cleanName = ValidationUtils.capitalizeName(fullName);

        auth.createUserWithEmailAndPassword(cleanEmail, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser != null) {
                        saveNewUserToFirestore(firebaseUser.getUid(), cleanEmail, cleanName, phone, role, callback);
                    }
                })
                .addOnFailureListener(e -> callback.onError(getVietnameseErrorMessage(e)));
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

        db.collection(FirestoreCollections.USERS).document(uid)
                .set(newUser)
                .addOnSuccessListener(aVoid -> {
                    auth.signOut();
                    sessionManager.clearSession();
                    callback.onSuccess();
                })
                .addOnFailureListener(e -> {
                    if (auth.getCurrentUser() != null) {
                        auth.getCurrentUser().delete();
                    }
                    auth.signOut();
                    sessionManager.clearSession();
                    callback.onError(getVietnameseErrorMessage(e));
                });
    }

    /**
     * Quên mật khẩu
     */
    public void sendPasswordResetEmail(String email, AuthCallback callback) {
        String cleanEmail = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
        auth.sendPasswordResetEmail(cleanEmail)
                .addOnSuccessListener(aVoid -> callback.onSuccess())
                .addOnFailureListener(e -> callback.onError(getVietnameseErrorMessage(e)));
    }
}
