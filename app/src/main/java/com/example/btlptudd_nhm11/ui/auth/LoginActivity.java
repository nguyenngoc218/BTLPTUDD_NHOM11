package com.example.btlptudd_nhm11.ui.auth;

import android.app.ProgressDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import com.example.btlptudd_nhm11.MainActivity;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.AuthRepository;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private CheckBox cbRemember;
    private LinearLayout llRoleAdmin, llRoleStaff, llRoleInfo;
    private Button btnLogin;
    private TextView tvRegisterLink, tvForgotPassword, tvRoleInfoMessage;
    private ImageView ivTogglePassword, ivRoleInfo;
    private LinearLayout llDividerOr, llRegisterLink;
    private View cvGoogleLogin;
    
    private boolean isPasswordVisible = false;
    private boolean selectedRoleIsAdmin = true;
    
    private AuthRepository authRepository;
    private SessionManager sessionManager;
    private ProgressDialog progressDialog;

    private GoogleSignInClient googleSignInClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        sessionManager = new SessionManager(this);
        authRepository = new AuthRepository(this);

        // Kiểm tra phiên đăng nhập sẵn có
        if (sessionManager.isLoggedIn() || FirebaseAuth.getInstance().getCurrentUser() != null) {
            if (!sessionManager.isRememberMe() && !SessionManager.isSessionActiveInProcess()) {
                // Phiên trước KHÔNG tick "Ghi nhớ đăng nhập" VÀ vừa tắt hẳn app mở lại
                FirebaseAuth.getInstance().signOut();
                sessionManager.clearSession();
                if (googleSignInClient != null) {
                    try {
                        googleSignInClient.signOut();
                    } catch (Exception ignored) {}
                }
            } else {
                // Đã chọn "Ghi nhớ đăng nhập" hoặc session active trong tiến trình -> Kiểm tra trạng thái tài khoản và vào Main
                checkExistingSessionStatus();
                return;
            }
        }
        
        setContentView(R.layout.activity_login);

        initViews();
        setupListeners();
    }

    private void checkExistingSessionStatus() {
        setContentView(R.layout.activity_login);
        initViews();
        setupListeners();

        progressDialog.setMessage("Đang kiểm tra trạng thái tài khoản...");
        progressDialog.show();

        String currentUserId = sessionManager.getCurrentUserId();
        if (currentUserId == null || currentUserId.isEmpty()) {
            currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : "";
        }

        if (currentUserId.isEmpty()) {
            progressDialog.dismiss();
            FirebaseAuth.getInstance().signOut();
            sessionManager.clearSession();
            return;
        }

        authRepository.checkUserStatusAndSaveSession(currentUserId, new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess() {
                progressDialog.dismiss();
                goToMainActivity();
            }

            @Override
            public void onError(String message) {
                progressDialog.dismiss();
                FirebaseAuth.getInstance().signOut();
                sessionManager.clearSession();
                if (googleSignInClient != null) {
                    googleSignInClient.signOut();
                }
                Toast.makeText(LoginActivity.this, "Tài khoản đã bị khóa", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void initViews() {
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        cbRemember = findViewById(R.id.cb_remember);
        llRoleAdmin = findViewById(R.id.ll_role_admin);
        llRoleStaff = findViewById(R.id.ll_role_staff);
        llRoleInfo = findViewById(R.id.ll_role_info);
        ivRoleInfo = findViewById(R.id.iv_role_info);
        btnLogin = findViewById(R.id.btn_login);
        tvRegisterLink = findViewById(R.id.tv_register_link);
        tvForgotPassword = findViewById(R.id.tv_forgot_password);
        ivTogglePassword = findViewById(R.id.iv_toggle_password);
        tvRoleInfoMessage = findViewById(R.id.tv_role_info_message);
        llDividerOr = findViewById(R.id.ll_divider_or);
        cvGoogleLogin = findViewById(R.id.cv_google_login);
        llRegisterLink = findViewById(R.id.ll_register_link);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Đang đăng nhập...");
        progressDialog.setCancelable(false);
        
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        // Mặc định chọn Admin
        setAdminRoleUI();
    }

    private void setupListeners() {
        etEmail.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                String email = etEmail.getText().toString().trim();
                if (!email.isEmpty() && !ValidationUtils.isValidEmail(email)) {
                    etEmail.setError("Email không đúng định dạng");
                }
            }
        });

        ivTogglePassword.setOnClickListener(v -> {
            isPasswordVisible = !isPasswordVisible;
            if (isPasswordVisible) {
                // Show password
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                ivTogglePassword.setImageResource(R.drawable.ic_eye);
                ivTogglePassword.setColorFilter(getResources().getColor(R.color.primary));
            } else {
                // Hide password
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                ivTogglePassword.setImageResource(R.drawable.ic_eye_off);
                ivTogglePassword.setColorFilter(getResources().getColor(R.color.text_muted));
            }
            // Move cursor to the end
            etPassword.setSelection(etPassword.getText().length());
        });

        llRoleAdmin.setOnClickListener(v -> setAdminRoleUI());

        llRoleStaff.setOnClickListener(v -> setStaffRoleUI());

        btnLogin.setOnClickListener(v -> handleLogin());

        tvRegisterLink.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, RegisterActivity.class));
        });

        if (llRegisterLink != null) {
            llRegisterLink.setOnClickListener(v -> {
                startActivity(new Intent(LoginActivity.this, RegisterActivity.class));
            });
        }

        if (cvGoogleLogin != null) {
            cvGoogleLogin.setOnClickListener(v -> {
                googleSignInClient.signOut().addOnCompleteListener(this, task -> {
                    Intent signInIntent = googleSignInClient.getSignInIntent();
                    googleSignInLauncher.launch(signInIntent);
                });
            });
        }

        tvForgotPassword.setOnClickListener(v -> {
            forgotPasswordLauncher.launch(new Intent(LoginActivity.this, ForgotPasswordActivity.class));
        });
    }

    private final ActivityResultLauncher<Intent> forgotPasswordLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String email = result.getData().getStringExtra("email");
                    if (email != null && !email.isEmpty()) {
                        etEmail.setText(email);
                        etPassword.requestFocus();
                    }
                }
            }
    );

    private void setAdminRoleUI() {
        selectedRoleIsAdmin = true;
        llRoleAdmin.setBackgroundResource(R.drawable.bg_pill_secondary);
        llRoleStaff.setBackgroundResource(android.R.color.transparent);
        
        tvRoleInfoMessage.setText(R.string.login_admin_info);
        etEmail.setHint("example@gmail.com");
        
        if (llRoleInfo != null) {
            llRoleInfo.setBackgroundResource(R.drawable.bg_input);
            llRoleInfo.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_variant)));
        }
        if (ivRoleInfo != null) ivRoleInfo.setColorFilter(getResources().getColor(R.color.primary));
        tvRoleInfoMessage.setTextColor(getResources().getColor(R.color.text_primary));
        
        ImageView ivAdmin = llRoleAdmin.findViewById(R.id.iv_role_admin);
        TextView tvAdminTitle = llRoleAdmin.findViewById(R.id.tv_role_admin_title);
        if(ivAdmin != null) ivAdmin.setColorFilter(getResources().getColor(R.color.primary));
        if(tvAdminTitle != null) tvAdminTitle.setTextColor(getResources().getColor(R.color.primary));
        
        ImageView ivStaff = llRoleStaff.findViewById(R.id.iv_role_staff);
        TextView tvStaffTitle = llRoleStaff.findViewById(R.id.tv_role_staff_title);
        if(ivStaff != null) ivStaff.setColorFilter(getResources().getColor(R.color.text_secondary));
        if(tvStaffTitle != null) tvStaffTitle.setTextColor(getResources().getColor(R.color.text_secondary));

        llDividerOr.setVisibility(View.VISIBLE);
        cvGoogleLogin.setVisibility(View.VISIBLE);
        llRegisterLink.setVisibility(View.VISIBLE);
    }

    private void setStaffRoleUI() {
        selectedRoleIsAdmin = false;
        llRoleStaff.setBackgroundResource(R.drawable.bg_pill_secondary);
        llRoleAdmin.setBackgroundResource(android.R.color.transparent);
        
        tvRoleInfoMessage.setText(R.string.login_staff_info);
        etEmail.setHint("nhanvien_tuan@cozykey.vn");
        
        if (llRoleInfo != null) {
            llRoleInfo.setBackgroundResource(R.drawable.bg_input);
            llRoleInfo.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_variant)));
        }
        if (ivRoleInfo != null) ivRoleInfo.setColorFilter(getResources().getColor(R.color.primary));
        tvRoleInfoMessage.setTextColor(getResources().getColor(R.color.text_primary));
        
        ImageView ivAdmin = llRoleAdmin.findViewById(R.id.iv_role_admin);
        TextView tvAdminTitle = llRoleAdmin.findViewById(R.id.tv_role_admin_title);
        if(ivAdmin != null) ivAdmin.setColorFilter(getResources().getColor(R.color.text_secondary));
        if(tvAdminTitle != null) tvAdminTitle.setTextColor(getResources().getColor(R.color.text_secondary));
        
        ImageView ivStaff = llRoleStaff.findViewById(R.id.iv_role_staff);
        TextView tvStaffTitle = llRoleStaff.findViewById(R.id.tv_role_staff_title);
        if(ivStaff != null) ivStaff.setColorFilter(getResources().getColor(R.color.primary));
        if(tvStaffTitle != null) tvStaffTitle.setTextColor(getResources().getColor(R.color.primary));

        llDividerOr.setVisibility(View.GONE);
        cvGoogleLogin.setVisibility(View.GONE);
        llRegisterLink.setVisibility(View.GONE);
    }

    private final ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    try {
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        if (account != null) {
                            firebaseAuthWithGoogle(account.getIdToken());
                        }
                    } catch (ApiException e) {
                        Toast.makeText(this, "Đăng nhập Google thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            }
    );

    private void firebaseAuthWithGoogle(String idToken) {
        DialogUtils.showLoadingDialog(this, "Đang đăng nhập bằng Google...");
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        FirebaseAuth.getInstance().signInWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = authResult.getUser();
                    if (user != null) {
                        String uid = user.getUid();
                        FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS).document(uid)
                                .get()
                                .addOnSuccessListener(documentSnapshot -> {
                                    if (documentSnapshot.exists()) {
                                        User existingUser = documentSnapshot.toObject(User.class);
                                        if (existingUser != null) {
                                            if (!existingUser.isActive) { // assuming isActive == !LOCKED
                                                DialogUtils.dismissLoadingDialog();
                                                FirebaseAuth.getInstance().signOut();
                                                googleSignInClient.signOut();
                                                Toast.makeText(LoginActivity.this, "Tài khoản của bạn đã bị khóa!", Toast.LENGTH_SHORT).show();
                                                return;
                                            }
                                            if (!"ADMIN".equals(existingUser.role)) {
                                                DialogUtils.dismissLoadingDialog();
                                                FirebaseAuth.getInstance().signOut();
                                                googleSignInClient.signOut();
                                                Toast.makeText(LoginActivity.this, "Tài khoản không thuộc vai trò Chủ trọ!", Toast.LENGTH_SHORT).show();
                                                return;
                                            }
                                            // Valid user
                                            sessionManager.saveSession(uid, existingUser.fullName, existingUser.role);
                                            sessionManager.setRememberMe(true);
                                            SessionManager.markSessionActiveInProcess(true);
                                            DialogUtils.dismissLoadingDialog();
                                            goToMainActivity();
                                        }
                                    } else {
                                        // Create new user for first time Google login
                                        User newUser = new User();
                                        newUser.userId = uid;
                                        newUser.fullName = user.getDisplayName() != null ? user.getDisplayName().trim() : "Chủ Trọ";
                                        newUser.email = user.getEmail() != null ? user.getEmail().toLowerCase() : "";
                                        newUser.phone = "";
                                        newUser.role = "ADMIN";
                                        newUser.isActive = true;
                                        newUser.createdAt = Timestamp.now();
                                        
                                        FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS).document(uid)
                                                .set(newUser)
                                                .addOnSuccessListener(aVoid -> {
                                                    sessionManager.saveSession(uid, newUser.fullName, newUser.role);
                                                    sessionManager.setRememberMe(true);
                                                    SessionManager.markSessionActiveInProcess(true);
                                                    DialogUtils.dismissLoadingDialog();
                                                    goToMainActivity();
                                                })
                                                .addOnFailureListener(e -> {
                                                    DialogUtils.dismissLoadingDialog();
                                                    FirebaseAuth.getInstance().signOut();
                                                    googleSignInClient.signOut();
                                                    Toast.makeText(LoginActivity.this, "Lỗi tạo tài khoản: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                                });
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    DialogUtils.dismissLoadingDialog();
                                    FirebaseAuth.getInstance().signOut();
                                    googleSignInClient.signOut();
                                    Toast.makeText(LoginActivity.this, "Lỗi kiểm tra dữ liệu: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    DialogUtils.dismissLoadingDialog();
                    Toast.makeText(LoginActivity.this, "Xác thực Firebase thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void handleLogin() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        
        if (ValidationUtils.isEmpty(email)) {
            etEmail.setError("Vui lòng nhập Email");
            etEmail.requestFocus();
            return;
        }
        
        if (!ValidationUtils.isValidEmail(email)) {
             etEmail.setError("Email không đúng định dạng");
             etEmail.requestFocus();
             return;
        }

        if (ValidationUtils.isEmpty(password)) {
            etPassword.setError("Vui lòng nhập mật khẩu");
            etPassword.requestFocus();
            return;
        }

        progressDialog.show();
        authRepository.login(email, password, new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess() {
                progressDialog.dismiss();
                if (selectedRoleIsAdmin && !sessionManager.isAdmin()) {
                    SessionManager.logout(LoginActivity.this);
                    Toast.makeText(LoginActivity.this, "Tài khoản không thuộc vai trò Chủ trọ (ADMIN)! Vui lòng chọn tab Nhân viên.", Toast.LENGTH_LONG).show();
                    return;
                }
                if (!selectedRoleIsAdmin && !sessionManager.isEmployee()) {
                    SessionManager.logout(LoginActivity.this);
                    Toast.makeText(LoginActivity.this, "Tài khoản không thuộc vai trò Nhân viên (EMP)! Vui lòng chọn tab Chủ trọ.", Toast.LENGTH_LONG).show();
                    return;
                }

                boolean remember = cbRemember != null && cbRemember.isChecked();
                sessionManager.setRememberMe(remember);
                SessionManager.markSessionActiveInProcess(true);

                Toast.makeText(LoginActivity.this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show();
                goToMainActivity();
            }

            @Override
            public void onError(String message) {
                progressDialog.dismiss();
                Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void goToMainActivity() {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        startActivity(intent);
        finish();
    }
}