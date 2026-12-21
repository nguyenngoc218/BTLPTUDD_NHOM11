package com.example.btlptudd_nhm11.ui.settings;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.text.HtmlCompat;

import com.bumptech.glide.Glide;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.utils.CloudinaryHelper;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import java.util.ArrayList;
import java.util.List;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.firestore.DocumentSnapshot;

import java.io.File;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class ProfileActivity extends AppCompatActivity {

    private ImageView ivBack, ivAvatar;
    private View btnChangeAvatar;
    private TextView tvProfileName, tvProfileRole, tvProfilePhone, tvProfileEmail;
    private TextView tvStatBuildings, tvStatRooms, tvStatRoomsSub;
    private TextView tvValueName, tvValuePhone, tvFooterUid, tvSettingsCount;
    private View cvEditName, cvEditPhone, cvChangePassword;

    private FirebaseAuth mAuth;
    private String currentUid;
    private String currentAvatarUrl = "";

    // Image Picker Launcher
    private final ActivityResultLauncher<String> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    showPreviewAvatarDialog(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        mAuth = FirebaseAuth.getInstance();
        SessionManager sessionManager = new SessionManager(this);
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            currentUid = currentUser.getUid();
        } else {
            currentUid = sessionManager.getCurrentUserId();
        }

        initViews();
        setupListeners();
        loadUserData();
        loadStatistics();
    }

    private void initViews() {
        ivBack = findViewById(R.id.iv_back);
        ivAvatar = findViewById(R.id.iv_avatar);
        btnChangeAvatar = findViewById(R.id.btn_change_avatar);
        tvProfileName = findViewById(R.id.tv_profile_name);
        tvProfileRole = findViewById(R.id.tv_profile_role);
        tvProfilePhone = findViewById(R.id.tv_profile_phone);
        tvProfileEmail = findViewById(R.id.tv_profile_email);
        tvStatBuildings = findViewById(R.id.tv_stat_buildings);
        tvStatRooms = findViewById(R.id.tv_stat_rooms);
        tvStatRoomsSub = findViewById(R.id.tv_stat_rooms_sub);
        tvValueName = findViewById(R.id.tv_value_name);
        tvValuePhone = findViewById(R.id.tv_value_phone);
        tvFooterUid = findViewById(R.id.tv_footer_uid);
        tvSettingsCount = findViewById(R.id.tv_settings_count);

        cvEditName = findViewById(R.id.cv_edit_name);
        cvEditPhone = findViewById(R.id.cv_edit_phone);
        cvChangePassword = findViewById(R.id.cv_change_password);
    }

    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());
        
        ivAvatar.setOnClickListener(v -> {
            if (currentAvatarUrl != null && !currentAvatarUrl.isEmpty()) {
                BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(this);
                View sheetView = LayoutInflater.from(this).inflate(R.layout.dialog_avatar_options, null);
                bottomSheetDialog.setContentView(sheetView);

                sheetView.findViewById(R.id.option_view_avatar).setOnClickListener(sView -> {
                    bottomSheetDialog.dismiss();
                    showViewAvatarDialog();
                });

                sheetView.findViewById(R.id.option_upload_avatar).setOnClickListener(sView -> {
                    bottomSheetDialog.dismiss();
                    imagePickerLauncher.launch("image/*");
                });

                bottomSheetDialog.show();
            } else {
                imagePickerLauncher.launch("image/*");
            }
        });

        btnChangeAvatar.setOnClickListener(v -> imagePickerLauncher.launch("image/*"));

        cvEditName.setOnClickListener(v -> showEditNameDialog());
        cvEditPhone.setOnClickListener(v -> showEditPhoneDialog());
        cvChangePassword.setOnClickListener(v -> showChangePasswordDialog());
    }

    private void showViewAvatarDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_view_avatar, null);
        ImageView ivFullAvatar = view.findViewById(R.id.iv_full_avatar);
        ImageView btnClose = view.findViewById(R.id.btn_close_dialog);

        Glide.with(this).load(currentAvatarUrl).into(ivFullAvatar);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.parseColor("#CC000000")));
        }

        btnClose.setOnClickListener(v -> dialog.dismiss());
        ivFullAvatar.setOnClickListener(v -> dialog.dismiss());
        view.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private void showPreviewAvatarDialog(Uri selectedUri) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_preview_avatar, null);
        ImageView ivPreview = view.findViewById(R.id.iv_preview_avatar);
        Button btnCancel = view.findViewById(R.id.btn_cancel_preview);
        Button btnSave = view.findViewById(R.id.btn_save_preview);

        Glide.with(this)
                .load(selectedUri)
                .circleCrop()
                .into(ivPreview);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .setCancelable(false)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            dialog.dismiss();
            uploadAvatarToCloudinary(selectedUri);
        });

        dialog.show();
    }

    private void loadUserData() {
        if (currentUid == null) return;

        DialogUtils.showLoadingDialog(this, "Đang tải thông tin...");
        FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS)
                .document(currentUid)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    DialogUtils.dismissLoadingDialog();
                    if (documentSnapshot.exists()) {
                        String name = documentSnapshot.getString("fullName");
                        String role = documentSnapshot.getString("role");
                        String phone = documentSnapshot.getString("phone");
                        String email = documentSnapshot.getString("email");
                        String avatarUrl = documentSnapshot.getString("avatarUrl");

                        if (name != null) {
                            tvProfileName.setText(name);
                            tvValueName.setText(name);
                        }
                        if (phone != null) {
                            tvProfilePhone.setText(phone);
                            tvValuePhone.setText(phone);
                        } else {
                            tvProfilePhone.setText("Chưa cập nhật SĐT");
                            tvValuePhone.setText("Chưa cập nhật SĐT");
                        }
                        if (email != null) {
                            tvProfileEmail.setText(email.trim().toLowerCase(Locale.ROOT));
                        }

                        if ("ADMIN".equals(role)) {
                            tvProfileRole.setText("CHỦ TRỌ / QUẢN TRỊ VIÊN");
                        } else {
                            tvProfileRole.setText("NHÂN VIÊN");
                        }

                        tvFooterUid.setText("Mã tài khoản ID: " + currentUid);

                        if (avatarUrl != null && !avatarUrl.isEmpty()) {
                            currentAvatarUrl = avatarUrl;
                            Glide.with(this)
                                    .load(avatarUrl)
                                    .placeholder(R.drawable.ic_account)
                                    .error(R.drawable.ic_account)
                                    .into(ivAvatar);
                        } else {
                            currentAvatarUrl = "";
                        }
                        
                        boolean hasPasswordProvider = false;
                        FirebaseUser firebaseUser = mAuth.getCurrentUser();
                        if (firebaseUser != null) {
                            for (UserInfo info : firebaseUser.getProviderData()) {
                                if (EmailAuthProvider.PROVIDER_ID.equals(info.getProviderId())) {
                                    hasPasswordProvider = true;
                                    break;
                                }
                            }
                        }

                        cvChangePassword.setVisibility(hasPasswordProvider ? View.VISIBLE : View.GONE);
                        int visibleCount = hasPasswordProvider ? 3 : 2;
                        if (tvSettingsCount != null) {
                            tvSettingsCount.setText("• " + visibleCount + " mục thiết lập");
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    DialogUtils.dismissLoadingDialog();
                    Toast.makeText(this, "Lỗi tải thông tin: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private interface OnRoomCountFetchedListener {
        void onFetched(int count);
    }

    private void fetchRoomCountForBuildings(List<String> bIds, OnRoomCountFetchedListener listener) {
        if (bIds == null || bIds.isEmpty()) {
            listener.onFetched(0);
            return;
        }

        List<List<String>> chunks = new ArrayList<>();
        int chunkSize = 10;
        for (int i = 0; i < bIds.size(); i += chunkSize) {
            chunks.add(bIds.subList(i, Math.min(i + chunkSize, bIds.size())));
        }

        int[] totalRooms = {0};
        int[] completedChunks = {0};

        for (List<String> chunk : chunks) {
            FirebaseHelper.getFirestore().collection(FirestoreCollections.ROOMS)
                    .whereIn("buildingId", chunk)
                    .get()
                    .addOnSuccessListener(roomSnap -> {
                        if (roomSnap != null) {
                            totalRooms[0] += roomSnap.size();
                        }
                        completedChunks[0]++;
                        if (completedChunks[0] == chunks.size()) {
                            listener.onFetched(totalRooms[0]);
                        }
                    })
                    .addOnFailureListener(e -> {
                        completedChunks[0]++;
                        if (completedChunks[0] == chunks.size()) {
                            listener.onFetched(totalRooms[0]);
                        }
                    });
        }
    }

    private void loadStatistics() {
        SessionManager sessionManager = new SessionManager(this);
        boolean isAdmin = sessionManager.isAdmin();
        String currentUserId = sessionManager.getCurrentUserId();
        if (currentUserId == null || currentUserId.isEmpty()) {
            currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : "";
        }

        if (currentUserId.isEmpty()) {
            tvStatBuildings.setText("0 Tòa Nhà");
            tvStatRooms.setText("0 Phòng");
            return;
        }

        final String userId = currentUserId;

        if (tvStatRoomsSub != null) {
            tvStatRoomsSub.setText(isAdmin ? "Toàn bộ hệ thống" : "Đang phụ trách");
        }

        if (isAdmin) {
            // ADMIN: Đếm số tòa nhà do ADMIN tạo
            FirebaseHelper.getFirestore().collection(FirestoreCollections.BUILDINGS)
                    .whereEqualTo("createdBy", userId)
                    .get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        int count = queryDocumentSnapshots != null ? queryDocumentSnapshots.size() : 0;
                        tvStatBuildings.setText(count + " Tòa Nhà");

                        if (queryDocumentSnapshots == null || queryDocumentSnapshots.isEmpty()) {
                            tvStatRooms.setText("0 Phòng");
                            return;
                        }

                        List<String> bIds = new ArrayList<>();
                        for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                            bIds.add(doc.getId());
                        }

                        fetchRoomCountForBuildings(bIds, rCount -> tvStatRooms.setText(rCount + " Phòng"));
                    })
                    .addOnFailureListener(e -> {
                        tvStatBuildings.setText("0 Tòa Nhà");
                        tvStatRooms.setText("0 Phòng");
                    });
        } else {
            // EMP: Đếm số tòa nhà được phân công (buildings có employeeIds chứa userId, fallback theo users/{userId}.assignedBuildingIds)
            FirebaseHelper.getFirestore().collection(FirestoreCollections.BUILDINGS)
                    .whereArrayContains("employeeIds", userId)
                    .get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        List<String> bIds = new ArrayList<>();
                        if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                            for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                                bIds.add(doc.getId());
                            }
                        }

                        if (!bIds.isEmpty()) {
                            tvStatBuildings.setText(bIds.size() + " Tòa Nhà");
                            fetchRoomCountForBuildings(bIds, rCount -> tvStatRooms.setText(rCount + " Phòng"));
                        } else {
                            // Fallback truy vấn từ document user
                            FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS)
                                    .document(userId)
                                    .get()
                                    .addOnSuccessListener(userDoc -> {
                                        List<String> fallbackBIds = new ArrayList<>();
                                        if (userDoc.exists()) {
                                            Object rawList = userDoc.get("assignedBuildingIds");
                                            if (rawList instanceof List) {
                                                for (Object item : (List<?>) rawList) {
                                                    if (item != null) {
                                                        fallbackBIds.add(item.toString());
                                                    }
                                                }
                                            }
                                        }

                                        if (fallbackBIds.isEmpty()) {
                                            tvStatBuildings.setText("0 Tòa Nhà");
                                            tvStatRooms.setText("0 Phòng");
                                        } else {
                                            tvStatBuildings.setText(fallbackBIds.size() + " Tòa Nhà");
                                            fetchRoomCountForBuildings(fallbackBIds, rCount -> tvStatRooms.setText(rCount + " Phòng"));
                                        }
                                    })
                                    .addOnFailureListener(e -> {
                                        tvStatBuildings.setText("0 Tòa Nhà");
                                        tvStatRooms.setText("0 Phòng");
                                    });
                        }
                    })
                    .addOnFailureListener(e -> {
                        tvStatBuildings.setText("0 Tòa Nhà");
                        tvStatRooms.setText("0 Phòng");
                    });
        }
    }

    private void uploadAvatarToCloudinary(Uri imageUri) {
        CloudinaryHelper.initCloudinary(getApplicationContext());
        DialogUtils.showLoadingDialog(this, "Đang tải ảnh lên...");
        File compressedFile = CloudinaryHelper.compressImage(this, imageUri);
        if (compressedFile == null) {
            DialogUtils.dismissLoadingDialog();
            Toast.makeText(this, "Không thể đọc file ảnh!", Toast.LENGTH_SHORT).show();
            return;
        }

        CloudinaryHelper.uploadImage(compressedFile.getAbsolutePath(), new CloudinaryHelper.UploadCallbackListener() {
            @Override
            public void onSuccess(String imageUrl) {
                Map<String, Object> updates = new HashMap<>();
                updates.put("avatarUrl", imageUrl);

                FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS)
                        .document(currentUid)
                        .update(updates)
                        .addOnSuccessListener(aVoid -> {
                            DialogUtils.dismissLoadingDialog();
                            currentAvatarUrl = imageUrl;
                            Glide.with(ProfileActivity.this)
                                    .load(imageUrl)
                                    .into(ivAvatar);
                            Toast.makeText(ProfileActivity.this, "Cập nhật ảnh đại diện thành công", Toast.LENGTH_SHORT).show();
                        })
                        .addOnFailureListener(e -> {
                            DialogUtils.dismissLoadingDialog();
                            Toast.makeText(ProfileActivity.this, "Lỗi lưu vào hệ thống: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            }

            @Override
            public void onError(String errorMessage) {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(ProfileActivity.this, "Lỗi tải ảnh lên mây: " + errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void formatRequiredLabel(TextView tv, String text) {
        if (tv != null) {
            String htmlText = text.replace("*", "<font color='#D32F2F'>*</font>");
            tv.setText(HtmlCompat.fromHtml(htmlText, HtmlCompat.FROM_HTML_MODE_LEGACY));
        }
    }

    private void showEditNameDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_field, null);
        TextView tvTitle = view.findViewById(R.id.tv_dialog_title);
        TextView tvLabel = view.findViewById(R.id.tv_field_label);
        EditText input = view.findViewById(R.id.et_dialog_input);
        Button btnCancel = view.findViewById(R.id.btn_dialog_cancel);
        Button btnSave = view.findViewById(R.id.btn_dialog_save);

        tvTitle.setText("Chỉnh sửa Họ và tên");
        formatRequiredLabel(tvLabel, "Họ và tên *");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setText(tvValueName.getText().toString());
        input.setSelection(input.getText().length());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            String newName = input.getText().toString().trim();
            if (newName.isEmpty()) {
                Toast.makeText(this, "Họ và tên không được để trống", Toast.LENGTH_SHORT).show();
                return;
            }

            dialog.dismiss();
            DialogUtils.showLoadingDialog(this, "Đang cập nhật...");
            Map<String, Object> updates = new HashMap<>();
            updates.put("fullName", newName);

            FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS)
                    .document(currentUid)
                    .update(updates)
                    .addOnSuccessListener(aVoid -> {
                        DialogUtils.dismissLoadingDialog();
                        tvProfileName.setText(newName);
                        tvValueName.setText(newName);
                        Toast.makeText(this, "Cập nhật tên thành công!", Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> {
                        DialogUtils.dismissLoadingDialog();
                        Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        });

        dialog.show();
    }

    private void showEditPhoneDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_field, null);
        TextView tvTitle = view.findViewById(R.id.tv_dialog_title);
        TextView tvLabel = view.findViewById(R.id.tv_field_label);
        EditText input = view.findViewById(R.id.et_dialog_input);
        Button btnCancel = view.findViewById(R.id.btn_dialog_cancel);
        Button btnSave = view.findViewById(R.id.btn_dialog_save);

        tvTitle.setText("Chỉnh sửa Số điện thoại");
        formatRequiredLabel(tvLabel, "Số điện thoại *");
        input.setInputType(InputType.TYPE_CLASS_PHONE);
        input.setText(tvValuePhone.getText().toString());
        input.setSelection(input.getText().length());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            String newPhone = input.getText().toString().trim();
            if (newPhone.length() != 10 || !newPhone.startsWith("0")) {
                Toast.makeText(this, "Số điện thoại không hợp lệ (phải có 10 số và bắt đầu bằng số 0)", Toast.LENGTH_LONG).show();
                return;
            }

            dialog.dismiss();
            DialogUtils.showLoadingDialog(this, "Đang cập nhật...");
            Map<String, Object> updates = new HashMap<>();
            updates.put("phone", newPhone);

            FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS)
                    .document(currentUid)
                    .update(updates)
                    .addOnSuccessListener(aVoid -> {
                        DialogUtils.dismissLoadingDialog();
                        tvProfilePhone.setText(newPhone);
                        tvValuePhone.setText(newPhone);
                        Toast.makeText(this, "Cập nhật số điện thoại thành công!", Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> {
                        DialogUtils.dismissLoadingDialog();
                        Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        });

        dialog.show();
    }

    private void showChangePasswordDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_change_password, null);
        TextView tvLabelCurr = view.findViewById(R.id.tv_label_current_pass);
        TextView tvLabelNew = view.findViewById(R.id.tv_label_new_pass);
        TextView tvLabelConf = view.findViewById(R.id.tv_label_confirm_pass);
        EditText etCurrentPass = view.findViewById(R.id.et_current_password);
        EditText etNewPass = view.findViewById(R.id.et_new_password);
        EditText etConfirmPass = view.findViewById(R.id.et_confirm_password);
        Button btnCancel = view.findViewById(R.id.btn_dialog_cancel);
        Button btnSave = view.findViewById(R.id.btn_dialog_save);

        formatRequiredLabel(tvLabelCurr, "Mật khẩu hiện tại *");
        formatRequiredLabel(tvLabelNew, "Mật khẩu mới (tối thiểu 6 ký tự) *");
        formatRequiredLabel(tvLabelConf, "Xác nhận mật khẩu mới *");

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            String currentPass = etCurrentPass.getText().toString().trim();
            String newPass = etNewPass.getText().toString().trim();
            String confirmPass = etConfirmPass.getText().toString().trim();

            if (currentPass.isEmpty() || newPass.isEmpty() || confirmPass.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin mật khẩu", Toast.LENGTH_SHORT).show();
                return;
            }

            if (newPass.length() < 6) {
                Toast.makeText(this, "Mật khẩu mới phải có ít nhất 6 ký tự", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!Objects.equals(newPass, confirmPass)) {
                Toast.makeText(this, "Xác nhận mật khẩu mới không khớp", Toast.LENGTH_SHORT).show();
                return;
            }

            FirebaseUser user = mAuth.getCurrentUser();
            if (user == null || user.getEmail() == null) {
                Toast.makeText(this, "Không tìm thấy thông tin xác thực người dùng", Toast.LENGTH_SHORT).show();
                return;
            }

            dialog.dismiss();
            DialogUtils.showLoadingDialog(this, "Đang xác thực bảo mật...");
            AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), currentPass);
            
            user.reauthenticate(credential).addOnSuccessListener(authResult -> 
                user.updatePassword(newPass).addOnSuccessListener(aVoid -> {
                    DialogUtils.dismissLoadingDialog();
                    Toast.makeText(this, "Đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                }).addOnFailureListener(e -> {
                    DialogUtils.dismissLoadingDialog();
                    Toast.makeText(this, "Lỗi đổi mật khẩu: " + e.getMessage(), Toast.LENGTH_LONG).show();
                })
            ).addOnFailureListener(e -> {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(this, "Mật khẩu hiện tại không chính xác", Toast.LENGTH_LONG).show();
            });
        });

        dialog.show();
    }
}