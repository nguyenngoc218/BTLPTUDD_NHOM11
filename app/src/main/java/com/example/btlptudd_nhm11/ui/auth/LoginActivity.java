package com.example.btlptudd_nhm11.ui.auth;

import android.app.ProgressDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.btlptudd_nhm11.MainActivity;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.firebase.AuthRepository;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private LinearLayout llRoleAdmin, llRoleStaff, llRoleInfo;
    private Button btnLogin;
    private TextView tvRegisterLink, tvForgotPassword, tvRoleInfoMessage;
    private ImageView ivTogglePassword, ivRoleInfo;
    private LinearLayout llDividerOr, llRegisterLink;
    private View cvGoogleLogin;
    
    private boolean isPasswordVisible = false;
    
    private AuthRepository authRepository;
    private SessionManager sessionManager;
    private ProgressDialog progressDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        sessionManager = new SessionManager(this);
        // Nếu đã login rồi thì vào thẳng MainActivity
        if (sessionManager.isLoggedIn()) {
            goToMainActivity();
            return;
        }
        
        setContentView(R.layout.activity_login);
        
        authRepository = new AuthRepository(this);

        initViews();
        setupListeners();
    }

    private void initViews() {
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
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