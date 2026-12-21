package com.example.btlptudd_nhm11.ui.auth;

import android.app.ProgressDialog;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.firebase.AuthRepository;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;

import java.util.Locale;

public class RegisterActivity extends AppCompatActivity {

    private EditText etFullName, etPhone, etEmail, etPassword, etPasswordConfirm;
    private CheckBox cbTerms;
    private Button btnRegister;
    private TextView tvLoginLink;
    private ImageView ivTogglePasswordReg, ivTogglePasswordConfirm;

    private boolean isPasswordVisible = false;
    private boolean isPasswordConfirmVisible = false;

    private AuthRepository authRepository;
    private ProgressDialog progressDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        authRepository = new AuthRepository(this);
        initViews();
        setupListeners();
    }

    private void initViews() {
        etFullName = findViewById(R.id.et_full_name);
        etPhone = findViewById(R.id.et_phone);
        etEmail = findViewById(R.id.et_email_register);
        etPassword = findViewById(R.id.et_password_register);
        etPasswordConfirm = findViewById(R.id.et_password_confirm);
        ivTogglePasswordReg = findViewById(R.id.iv_toggle_password_reg);
        ivTogglePasswordConfirm = findViewById(R.id.iv_toggle_password_confirm);
        cbTerms = findViewById(R.id.cb_terms);
        btnRegister = findViewById(R.id.btn_register);
        tvLoginLink = findViewById(R.id.tv_login_link);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Đang đăng ký...");
        progressDialog.setCancelable(false);
    }

    private void setupListeners() {
        btnRegister.setOnClickListener(v -> handleRegister());

        tvLoginLink.setOnClickListener(v -> finish());
        
        ivTogglePasswordReg.setOnClickListener(v -> {
            isPasswordVisible = !isPasswordVisible;
            if (isPasswordVisible) {
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                ivTogglePasswordReg.setImageResource(R.drawable.ic_eye);
                ivTogglePasswordReg.setColorFilter(getResources().getColor(R.color.primary));
            } else {
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                ivTogglePasswordReg.setImageResource(R.drawable.ic_eye_off);
                ivTogglePasswordReg.setColorFilter(getResources().getColor(R.color.text_muted));
            }
            etPassword.setSelection(etPassword.getText().length());
        });

        ivTogglePasswordConfirm.setOnClickListener(v -> {
            isPasswordConfirmVisible = !isPasswordConfirmVisible;
            if (isPasswordConfirmVisible) {
                etPasswordConfirm.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                ivTogglePasswordConfirm.setImageResource(R.drawable.ic_eye);
                ivTogglePasswordConfirm.setColorFilter(getResources().getColor(R.color.primary));
            } else {
                etPasswordConfirm.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                ivTogglePasswordConfirm.setImageResource(R.drawable.ic_eye_off);
                ivTogglePasswordConfirm.setColorFilter(getResources().getColor(R.color.text_muted));
            }
            etPasswordConfirm.setSelection(etPasswordConfirm.getText().length());
        });
    }

    private void handleRegister() {
        String rawFullName = etFullName.getText().toString();
        String rawEmail = etEmail.getText().toString();
        String phone = etPhone.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String passwordConfirm = etPasswordConfirm.getText().toString().trim();

        // Mặc định luôn là Admin (Chủ Trọ)
        String role = "ADMIN";

        if (ValidationUtils.isEmpty(rawFullName)) {
            etFullName.setError("Vui lòng nhập họ và tên");
            etFullName.requestFocus();
            return;
        }

        String fullName = ValidationUtils.capitalizeName(rawFullName);
        String email = rawEmail != null ? rawEmail.trim().toLowerCase(Locale.ROOT) : "";

        if (!ValidationUtils.isValidPhone(phone)) {
            etPhone.setError("Số điện thoại không hợp lệ (Bắt đầu bằng 0, gồm 10 số)");
            etPhone.requestFocus();
            return;
        }

        if (!ValidationUtils.isValidEmail(email)) {
            etEmail.setError("Email không đúng định dạng");
            etEmail.requestFocus();
            return;
        }

        if (ValidationUtils.isEmpty(password) || password.length() < 8) {
            etPassword.setError("Mật khẩu phải chứa ít nhất 8 ký tự");
            etPassword.requestFocus();
            return;
        }

        if (!password.equals(passwordConfirm)) {
            etPasswordConfirm.setError("Mật khẩu xác nhận không khớp");
            etPasswordConfirm.requestFocus();
            return;
        }

        if (!cbTerms.isChecked()) {
            Toast.makeText(this, "Bạn cần đồng ý với Điều khoản dịch vụ", Toast.LENGTH_SHORT).show();
            return;
        }

        progressDialog.show();
        authRepository.register(email, password, fullName, phone, role, new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess() {
                progressDialog.dismiss();
                Toast.makeText(RegisterActivity.this, "Đăng ký tài khoản thành công! Vui lòng đăng nhập.", Toast.LENGTH_LONG).show();
                finish();
            }

            @Override
            public void onError(String message) {
                progressDialog.dismiss();
                Toast.makeText(RegisterActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}