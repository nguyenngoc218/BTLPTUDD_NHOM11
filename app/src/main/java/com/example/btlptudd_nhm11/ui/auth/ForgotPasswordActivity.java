package com.example.btlptudd_nhm11.ui.auth;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.firebase.AuthRepository;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;

public class ForgotPasswordActivity extends AppCompatActivity {

    private ImageView ivBack;
    private EditText etEmail;
    private Button btnResetPassword;

    private AuthRepository authRepository;
    private ProgressDialog progressDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        authRepository = new AuthRepository(this);
        
        ivBack = findViewById(R.id.iv_back);
        etEmail = findViewById(R.id.et_forgot_email);
        btnResetPassword = findViewById(R.id.btn_reset_password);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Đang gửi yêu cầu...");
        progressDialog.setCancelable(false);

        ivBack.setOnClickListener(v -> finish());
        
        LinearLayout llBackLogin = findViewById(R.id.ll_back_login);
        if(llBackLogin != null) {
            llBackLogin.setOnClickListener(v -> finish());
        }

        btnResetPassword.setOnClickListener(v -> {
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
        });
    }
}