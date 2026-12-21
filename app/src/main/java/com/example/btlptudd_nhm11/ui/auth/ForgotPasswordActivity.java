package com.example.btlptudd_nhm11.ui.auth;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.firebase.AuthRepository;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;

public class ForgotPasswordActivity extends AppCompatActivity {

    private ImageView ivBack;
    private EditText etEmail;
    private Button btnResetPassword;
    private NestedScrollView svContent;
    private View rootView;

    private AuthRepository authRepository;
    private ProgressDialog progressDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        authRepository = new AuthRepository(this);
        
        rootView = findViewById(R.id.root_view);
        ivBack = findViewById(R.id.iv_back);
        etEmail = findViewById(R.id.et_forgot_email);
        btnResetPassword = findViewById(R.id.btn_reset_password);
        svContent = findViewById(R.id.sv_content);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Đang gửi yêu cầu...");
        progressDialog.setCancelable(false);

        setupWindowInsets();
        setupKeyboardInteractions();

        ivBack.setOnClickListener(v -> finish());
        
        LinearLayout llBackLogin = findViewById(R.id.ll_back_login);
        if (llBackLogin != null) {
            llBackLogin.setOnClickListener(v -> finish());
        }

        btnResetPassword.setOnClickListener(v -> performPasswordReset());
    }

    private void setupWindowInsets() {
        if (rootView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());

                v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);

                int bottomInset = Math.max(systemBars.bottom, ime.bottom);
                if (svContent != null) {
                    svContent.setPadding(0, 0, 0, bottomInset + (int) (24 * getResources().getDisplayMetrics().density));
                }
                return insets;
            });
        }
    }

    private void setupKeyboardInteractions() {
        if (etEmail != null) {
            etEmail.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    hideKeyboard();
                    etEmail.clearFocus();
                    return true;
                }
                return false;
            });

            etEmail.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus && svContent != null) {
                    svContent.postDelayed(() -> {
                        if (btnResetPassword != null) {
                            svContent.smoothScrollTo(0, btnResetPassword.getBottom() + 120);
                        }
                    }, 250);
                }
            });
        }

        if (rootView != null) {
            rootView.setOnClickListener(v -> {
                hideKeyboard();
                if (etEmail != null) etEmail.clearFocus();
            });
        }

        if (svContent != null) {
            svContent.setOnClickListener(v -> {
                hideKeyboard();
                if (etEmail != null) etEmail.clearFocus();
            });
        }
    }

    private void hideKeyboard() {
        View current = getCurrentFocus();
        View target = current != null ? current : etEmail;
        if (target != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(target.getWindowToken(), 0);
            }
        }
    }

    private void performPasswordReset() {
        hideKeyboard();
        if (etEmail == null) return;
        etEmail.clearFocus();

        String email = etEmail.getText().toString().trim();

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

        DialogUtils.showLoadingDialog(ForgotPasswordActivity.this, "Đang gửi liên kết...");

        authRepository.sendPasswordResetEmail(email, new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess() {
                DialogUtils.dismissLoadingDialog();

                new AlertDialog.Builder(ForgotPasswordActivity.this)
                        .setTitle("Đã gửi liên kết khôi phục")
                        .setMessage("Chúng tôi đã gửi đường dẫn đặt lại mật khẩu tới " + email + ". Vui lòng kiểm tra hộp thư đến (hoặc mục Thư rác/Spam), đổi mật khẩu mới rồi đăng nhập lại.")
                        .setCancelable(false)
                        .setPositiveButton("Quay lại đăng nhập", (dialog, which) -> {
                            Intent intent = new Intent();
                            intent.putExtra("email", email);
                            setResult(RESULT_OK, intent);
                            finish();
                        })
                        .show();
            }

            @Override
            public void onError(String message) {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(ForgotPasswordActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
