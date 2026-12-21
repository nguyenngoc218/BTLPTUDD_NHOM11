package com.example.btlptudd_nhm11.ui.settings;

import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.text.HtmlCompat;

import com.bumptech.glide.Glide;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.firebase.StaffRepository;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.utils.CloudinaryHelper;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AddStaffActivity extends AppCompatActivity {

    private ImageView ivBack, ivAvatar;
    private View btnUploadAvatar;
    private TextView tvLabelName, tvLabelPhone, tvLabelEmail, tvLabelPassword, tvLabelCccd, tvLabelBuildings;
    private EditText etName, etPhone, etEmail, etPassword, etCccd;
    private ChipGroup cgBuildings;
    private TextView tvSelectedBuildingsCount;
    private Button btnCancel, btnSave;

    private StaffRepository repository;
    private Uri selectedAvatarUri = null;
    private final List<String> buildingIds = new ArrayList<>();
    private final List<String> buildingNames = new ArrayList<>();

    private final ActivityResultLauncher<String> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    selectedAvatarUri = uri;
                    Glide.with(this).load(uri).circleCrop().into(ivAvatar);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_staff);

        repository = new StaffRepository(this);

        initViews();
        formatLabels();
        setupListeners();
        loadBuildings();
    }

    private void initViews() {
        ivBack = findViewById(R.id.iv_back);
        ivAvatar = findViewById(R.id.iv_avatar);
        btnUploadAvatar = findViewById(R.id.btn_upload_avatar);

        tvLabelName = findViewById(R.id.tv_label_name);
        tvLabelPhone = findViewById(R.id.tv_label_phone);
        tvLabelEmail = findViewById(R.id.tv_label_email);
        tvLabelPassword = findViewById(R.id.tv_label_password);
        tvLabelCccd = findViewById(R.id.tv_label_cccd);
        tvLabelBuildings = findViewById(R.id.tv_label_buildings);

        etName = findViewById(R.id.et_name);
        etPhone = findViewById(R.id.et_phone);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        etCccd = findViewById(R.id.et_cccd);

        cgBuildings = findViewById(R.id.cg_buildings);
        tvSelectedBuildingsCount = findViewById(R.id.tv_selected_buildings_count);

        btnCancel = findViewById(R.id.btn_cancel);
        btnSave = findViewById(R.id.btn_save);
    }

    private void formatLabels() {
        formatRequiredLabel(tvLabelName, "Họ và tên nhân viên *");
        formatRequiredLabel(tvLabelPhone, "Số điện thoại đăng nhập *");
        formatRequiredLabel(tvLabelEmail, "Email liên hệ *");
        formatRequiredLabel(tvLabelPassword, "Mật khẩu khởi tạo *");
        formatRequiredLabel(tvLabelCccd, "Số CCCD / Định danh *");
        formatRequiredLabel(tvLabelBuildings, "Tòa nhà phân công phụ trách *");
    }

    private void formatRequiredLabel(TextView tv, String text) {
        if (tv != null) {
            String htmlText = text.replace("*", "<font color='#D32F2F'>*</font>");
            tv.setText(HtmlCompat.fromHtml(htmlText, HtmlCompat.FROM_HTML_MODE_LEGACY));
        }
    }

    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());
        btnCancel.setOnClickListener(v -> finish());

        View.OnClickListener avatarListener = v -> imagePickerLauncher.launch("image/*");
        ivAvatar.setOnClickListener(avatarListener);
        btnUploadAvatar.setOnClickListener(avatarListener);

        btnSave.setOnClickListener(v -> processSave());
    }

    private void loadBuildings() {
        DialogUtils.showLoadingDialog(this, "Đang tải danh sách tòa nhà...");
        SessionManager sessionManager =
                new SessionManager(this);
        String currentUserId = sessionManager.getCurrentUserId();
        if (currentUserId == null) currentUserId = "";

        FirebaseHelper.getFirestore().collection(FirestoreCollections.BUILDINGS)
                .whereEqualTo("createdBy", currentUserId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    DialogUtils.dismissLoadingDialog();
                    buildingIds.clear();
                    buildingNames.clear();
                    cgBuildings.removeAllViews();

                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                            String id = doc.getId();
                            String name = doc.getString("buildingName");
                            if (name == null || name.isEmpty()) name = doc.getString("name");
                            if (name == null || name.isEmpty()) name = id;
                            
                            buildingIds.add(id);
                            buildingNames.add(name);

                            Chip chip = new Chip(this);
                            chip.setText(name);
                            chip.setCheckable(true);
                            chip.setTag(id);
                            chip.setChipBackgroundColorResource(R.color.surface);
                            chip.setCheckedIconVisible(true);
                            chip.setCheckedIconTint(ColorStateList.valueOf(getResources().getColor(R.color.primary)));
                            chip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                                if (isChecked) {
                                    chip.setTextColor(getResources().getColor(R.color.primary));
                                    chip.setChipStrokeColor(ColorStateList.valueOf(getResources().getColor(R.color.primary)));
                                    chip.setChipStrokeWidth(2f * getResources().getDisplayMetrics().density);
                                } else {
                                    chip.setTextColor(getResources().getColor(R.color.text_primary));
                                    chip.setChipStrokeColor(ColorStateList.valueOf(getResources().getColor(R.color.surface_tertiary)));
                                    chip.setChipStrokeWidth(1f * getResources().getDisplayMetrics().density);
                                }
                                updateSelectedBuildingsCount();
                            });
                            cgBuildings.addView(chip);
                        }
                    } else {
                        Toast.makeText(this, "Chưa có tòa nhà nào! Vui lòng tạo tòa nhà trước.", Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> {
                    DialogUtils.dismissLoadingDialog();
                    Toast.makeText(this, "Lỗi tải tòa nhà: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void updateSelectedBuildingsCount() {
        List<String> selected = getSelectedBuildingIds();
        tvSelectedBuildingsCount.setText("Đã chọn " + selected.size());
    }

    private List<String> getSelectedBuildingIds() {
        List<String> selected = new ArrayList<>();
        for (int i = 0; i < cgBuildings.getChildCount(); i++) {
            Chip chip = (Chip) cgBuildings.getChildAt(i);
            if (chip.isChecked()) {
                selected.add((String) chip.getTag());
            }
        }
        return selected;
    }

    private void processSave() {
        String rawName = etName.getText().toString();
        String phone = etPhone.getText().toString().trim();
        String rawEmail = etEmail.getText().toString();
        String password = etPassword.getText().toString().trim();
        String cccd = etCccd.getText().toString().trim();
        List<String> selectedBldgs = getSelectedBuildingIds();

        // Validate
        if (ValidationUtils.isEmpty(rawName) || ValidationUtils.isEmpty(phone)
                || ValidationUtils.isEmpty(rawEmail) || ValidationUtils.isEmpty(password)
                || ValidationUtils.isEmpty(cccd)) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ các trường bắt buộc (*)", Toast.LENGTH_SHORT).show();
            return;
        }

        String name = ValidationUtils.capitalizeName(rawName);
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);

        if (!ValidationUtils.isValidPhone(phone)) {
            etPhone.setError("SĐT không hợp lệ (Bắt đầu bằng 0, gồm 10 số)");
            etPhone.requestFocus();
            return;
        }

        if (!ValidationUtils.isValidEmail(email)) {
            etEmail.setError("Email không đúng định dạng");
            etEmail.requestFocus();
            return;
        }

        if (!ValidationUtils.isValidCCCD(cccd)) {
            etCccd.setError("Số CCCD phải bao gồm đúng 12 chữ số");
            etCccd.requestFocus();
            return;
        }

        if (password.length() < 6) {
            etPassword.setError("Mật khẩu tối thiểu 6 ký tự");
            etPassword.requestFocus();
            return;
        }

        if (selectedBldgs.isEmpty()) {
            Toast.makeText(this, "Phải chọn ít nhất 1 tòa nhà phân công", Toast.LENGTH_SHORT).show();
            return;
        }

        User newUser = new User();
        newUser.fullName = name;
        newUser.phone = phone;
        newUser.email = email;
        newUser.cccd = cccd;
        newUser.assignedBuildingIds = selectedBldgs;
        newUser.note = "Nhân viên vận hành";

        DialogUtils.showLoadingDialog(this, "Đang kiểm tra thông tin...");

        repository.checkDuplicatePhoneAndCccd(phone, cccd, null, (isDuplicate, errorMessage) -> {
            if (isDuplicate) {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(AddStaffActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                return;
            }

            DialogUtils.showLoadingDialog(AddStaffActivity.this, "Đang tạo tài khoản...");

            if (selectedAvatarUri != null) {
                CloudinaryHelper.initCloudinary(getApplicationContext());
                File compressedFile = CloudinaryHelper.compressImage(AddStaffActivity.this, selectedAvatarUri);
                if (compressedFile != null) {
                    CloudinaryHelper.uploadImage(compressedFile.getAbsolutePath(), new CloudinaryHelper.UploadCallbackListener() {
                        @Override
                        public void onSuccess(String imageUrl) {
                            newUser.avatarUrl = imageUrl;
                            createAuthUser(newUser, password);
                        }

                        @Override
                        public void onError(String errorMessage) {
                            DialogUtils.dismissLoadingDialog();
                            Toast.makeText(AddStaffActivity.this, "Lỗi tải ảnh: " + errorMessage, Toast.LENGTH_LONG).show();
                        }
                    });
                } else {
                    createAuthUser(newUser, password);
                }
            } else {
                createAuthUser(newUser, password);
            }
        });
    }

    private void createAuthUser(User user, String password) {
        repository.createStaff(user, password, new StaffRepository.AuthActionCallback() {
            @Override
            public void onSuccess() {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(AddStaffActivity.this, "Tạo nhân viên thành công!", Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String message) {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(AddStaffActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}