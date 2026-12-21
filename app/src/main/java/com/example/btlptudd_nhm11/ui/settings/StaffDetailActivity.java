package com.example.btlptudd_nhm11.ui.settings;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.text.HtmlCompat;

import com.bumptech.glide.Glide;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.firebase.StaffRepository;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class StaffDetailActivity extends AppCompatActivity {

    private ImageView ivBack, ivAvatar;
    private TextView tvNameHeader, tvIdHeader, tvSelectedBuildingsCount;
    private TextView tvLabelName, tvLabelPhone, tvLabelCccd, tvLabelBuildings;
    private EditText etName, etPhone, etEmail, etCccd, etAddress;
    private ChipGroup cgBuildings;
    private Button btnStatusActive, btnStatusInactive, btnSave;

    private StaffRepository repository;
    private String staffId;
    private User currentUser;
    private boolean isCurrentlyActive = true;
    private final List<String> buildingIds = new ArrayList<>();
    private final List<String> buildingNames = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_staff_detail);

        staffId = getIntent().getStringExtra("user_id");
        if (staffId == null || staffId.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy thông tin nhân viên", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        repository = new StaffRepository(this);

        initViews();
        formatLabels();
        setupListeners();
        loadBuildingsAndStaffInfo();
    }

    private void initViews() {
        ivBack = findViewById(R.id.iv_back);
        ivAvatar = findViewById(R.id.iv_avatar);
        tvNameHeader = findViewById(R.id.tv_name_header);
        tvIdHeader = findViewById(R.id.tv_id_header);

        tvLabelName = findViewById(R.id.tv_label_name);
        tvLabelPhone = findViewById(R.id.tv_label_phone);
        tvLabelCccd = findViewById(R.id.tv_label_cccd);
        tvLabelBuildings = findViewById(R.id.tv_label_buildings);
        tvSelectedBuildingsCount = findViewById(R.id.tv_selected_buildings_count);

        etName = findViewById(R.id.et_name);
        etPhone = findViewById(R.id.et_phone);
        etEmail = findViewById(R.id.et_email);
        etCccd = findViewById(R.id.et_cccd);
        etAddress = findViewById(R.id.et_address);

        cgBuildings = findViewById(R.id.cg_buildings);
        btnStatusActive = findViewById(R.id.btn_status_active);
        btnStatusInactive = findViewById(R.id.btn_status_inactive);
        btnSave = findViewById(R.id.btn_save);
    }

    private void formatLabels() {
        formatRequiredLabel(tvLabelName, "Họ và tên nhân viên *");
        formatRequiredLabel(tvLabelPhone, "Số điện thoại *");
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
        
        btnStatusActive.setOnClickListener(v -> updateStatusUI(true));
        btnStatusInactive.setOnClickListener(v -> updateStatusUI(false));

        btnSave.setOnClickListener(v -> saveStaffInfo());
    }

    private void loadBuildingsAndStaffInfo() {
        DialogUtils.showLoadingDialog(this, "Đang tải dữ liệu...");
        SessionManager sessionManager =
                new SessionManager(this);
        String currentUserId = sessionManager.getCurrentUserId();
        if (currentUserId == null || currentUserId.isEmpty()) {
            currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : "";
        }

        FirebaseHelper.getFirestore().collection(FirestoreCollections.BUILDINGS)
                .whereEqualTo("createdBy", currentUserId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    buildingIds.clear();
                    buildingNames.clear();
                    cgBuildings.removeAllViews();

                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                            String id = doc.getId();
                            String name = doc.getString("buildingName");
                            if (name == null || name.isEmpty()) {
                                name = doc.getString("name");
                            }
                            if (name == null || name.isEmpty()) {
                                name = id;
                            }
                            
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
                                    chip.setChipStrokeWidth(getResources().getDisplayMetrics().density);
                                }
                                updateSelectedBuildingsCount();
                            });
                            cgBuildings.addView(chip);
                        }
                    }

                    // Tải xong Tòa nhà thì tải User info
                    loadStaffInfo();
                })
                .addOnFailureListener(e -> {
                    DialogUtils.dismissLoadingDialog();
                    Toast.makeText(this, "Lỗi tải tòa nhà: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void loadStaffInfo() {
        FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS).document(staffId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    DialogUtils.dismissLoadingDialog();
                    if (documentSnapshot.exists()) {
                        currentUser = documentSnapshot.toObject(User.class);
                        if (currentUser != null) {
                            currentUser.userId = documentSnapshot.getId();
                            fillDataToUI();
                        }
                    } else {
                        Toast.makeText(this, "Không tìm thấy dữ liệu nhân viên", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    DialogUtils.dismissLoadingDialog();
                    Toast.makeText(this, "Lỗi tải dữ liệu: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void fillDataToUI() {
        tvNameHeader.setText(currentUser.fullName != null ? currentUser.fullName : "Chưa cập nhật tên");
        tvIdHeader.setText("Mã NV: " + currentUser.userId.substring(0, Math.min(currentUser.userId.length(), 6)));

        if (currentUser.avatarUrl != null && !currentUser.avatarUrl.isEmpty()) {
            Glide.with(this).load(currentUser.avatarUrl).circleCrop().into(ivAvatar);
        }

        etName.setText(currentUser.fullName);
        etPhone.setText(currentUser.phone);
        etEmail.setText(currentUser.email);
        etCccd.setText(currentUser.cccd);
        etAddress.setText(currentUser.address);

        isCurrentlyActive = currentUser.isActive;
        updateStatusUI(isCurrentlyActive);

        // Đánh dấu các tòa nhà đã phân công
        if (currentUser.assignedBuildingIds != null) {
            for (int i = 0; i < cgBuildings.getChildCount(); i++) {
                Chip chip = (Chip) cgBuildings.getChildAt(i);
                String id = (String) chip.getTag();
                if (currentUser.assignedBuildingIds.contains(id)) {
                    chip.setChecked(true);
                }
            }
        }
        updateSelectedBuildingsCount();
    }

    private void updateStatusUI(boolean isActive) {
        isCurrentlyActive = isActive;
        if (isActive) {
            btnStatusActive.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnStatusActive.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.success)));
            btnStatusActive.setTextColor(getResources().getColor(R.color.surface));

            btnStatusInactive.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnStatusInactive.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_secondary)));
            btnStatusInactive.setTextColor(getResources().getColor(R.color.text_secondary));
        } else {
            btnStatusInactive.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnStatusInactive.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.error)));
            btnStatusInactive.setTextColor(getResources().getColor(R.color.surface));

            btnStatusActive.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnStatusActive.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_secondary)));
            btnStatusActive.setTextColor(getResources().getColor(R.color.text_secondary));
        }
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

    private void saveStaffInfo() {
        if (currentUser == null) return;

        String rawName = etName.getText().toString();
        String phone = etPhone.getText().toString().trim();
        String cccd = etCccd.getText().toString().trim();
        String address = etAddress.getText().toString().trim();
        List<String> selectedBldgs = getSelectedBuildingIds();

        // Validate
        if (ValidationUtils.isEmpty(rawName) || ValidationUtils.isEmpty(phone) || ValidationUtils.isEmpty(cccd)) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ các trường bắt buộc (*)", Toast.LENGTH_SHORT).show();
            return;
        }

        String name = ValidationUtils.capitalizeName(rawName);

        if (!ValidationUtils.isValidPhone(phone)) {
            etPhone.setError("SĐT không hợp lệ (Bắt đầu bằng 0, gồm 10 số)");
            etPhone.requestFocus();
            return;
        }

        if (!ValidationUtils.isValidCCCD(cccd)) {
            etCccd.setError("Số CCCD phải bao gồm đúng 12 chữ số");
            etCccd.requestFocus();
            return;
        }

        if (selectedBldgs.isEmpty()) {
            Toast.makeText(this, "Phải chọn ít nhất 1 tòa nhà phân công", Toast.LENGTH_SHORT).show();
            return;
        }

        currentUser.fullName = name;
        currentUser.phone = phone;
        currentUser.cccd = cccd;
        currentUser.address = address;
        currentUser.assignedBuildingIds = selectedBldgs;
        currentUser.isActive = isCurrentlyActive;

        DialogUtils.showLoadingDialog(this, "Đang kiểm tra thông tin...");
        repository.checkDuplicatePhoneAndCccd(phone, cccd, currentUser.userId, (isDuplicate, errorMessage) -> {
            if (isDuplicate) {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(StaffDetailActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                return;
            }

            DialogUtils.showLoadingDialog(StaffDetailActivity.this, "Đang lưu thay đổi...");
            repository.updateStaff(currentUser, new StaffRepository.AuthActionCallback() {
                @Override
                public void onSuccess() {
                    DialogUtils.dismissLoadingDialog();
                    Toast.makeText(StaffDetailActivity.this, "Cập nhật thành công!", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onError(String message) {
                    DialogUtils.dismissLoadingDialog();
                    Toast.makeText(StaffDetailActivity.this, message, Toast.LENGTH_LONG).show();
                }
            });
        });
    }
}