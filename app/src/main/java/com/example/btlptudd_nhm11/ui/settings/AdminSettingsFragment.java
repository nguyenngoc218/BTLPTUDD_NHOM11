package com.example.btlptudd_nhm11.ui.settings;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.firebase.SettingsRepository;
import com.example.btlptudd_nhm11.core.models.PriceConfig;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.ui.auth.LoginActivity;
import com.google.firebase.firestore.DocumentSnapshot;

public class AdminSettingsFragment extends Fragment {

    private TextView tvChipElectricity, tvChipAdminName, tvChipAdminPhone, tvChipStaffCount;
    private SettingsRepository settingsRepository;
    private SessionManager sessionManager;

    private View cvPriceConfig, cvStaffManagement;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_admin_settings, container, false);
        
        sessionManager = new SessionManager(requireContext());
        settingsRepository = new SettingsRepository(requireContext());

        initViews(view);
        setupListeners(view);
        applyRoleVisibility(view);
        loadData();

        return view;
    }

    private void applyRoleVisibility(View view) {
        boolean isAdmin = sessionManager.isAdmin();
        cvPriceConfig = view.findViewById(R.id.cv_price_config);
        cvStaffManagement = view.findViewById(R.id.cv_staff_management);

        if (!isAdmin) {
            if (cvPriceConfig != null) cvPriceConfig.setVisibility(View.GONE);
            if (cvStaffManagement != null) cvStaffManagement.setVisibility(View.GONE);

            TextView tvTopBarTitle = view.findViewById(R.id.ll_top_bar) != null
                    ? (TextView) ((ViewGroup) view.findViewById(R.id.ll_top_bar)).getChildAt(0)
                    : null;
            if (tvTopBarTitle != null) {
                tvTopBarTitle.setText("Tài Khoản Nhân Viên");
            }
        }
    }

    private void initViews(View view) {
        tvChipElectricity = view.findViewById(R.id.tv_chip_electricity);
        tvChipAdminName = view.findViewById(R.id.tv_chip_admin_name);
        tvChipAdminPhone = view.findViewById(R.id.tv_chip_admin_phone);
        tvChipStaffCount = view.findViewById(R.id.tv_chip_staff_count);
    }

    private void setupListeners(View view) {
        view.findViewById(R.id.cv_price_config).setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), PriceConfigActivity.class));
        });

        View.OnClickListener profileListener = v -> {
            startActivity(new Intent(requireContext(), ProfileActivity.class));
        };
        view.findViewById(R.id.cv_admin_profile).setOnClickListener(profileListener);
        view.findViewById(R.id.btn_admin_profile).setOnClickListener(profileListener);

        View.OnClickListener staffListener = v -> {
            startActivity(new Intent(requireContext(), StaffListActivity.class));
        };
        view.findViewById(R.id.cv_staff_management).setOnClickListener(staffListener);
        view.findViewById(R.id.btn_staff_management).setOnClickListener(staffListener);

        view.findViewById(R.id.cv_logout).setOnClickListener(v -> {
            DialogUtils.showConfirmDialog(requireContext(), "Đăng xuất", "Bạn có chắc chắn muốn đăng xuất tài khoản này không?", () -> {
                SessionManager.logout(requireContext());
                startActivity(new Intent(requireContext(), LoginActivity.class));
                requireActivity().finish();
            });
        });
    }

    private void loadData() {
        boolean isAdmin = sessionManager.isAdmin();
        String name = sessionManager.getCurrentUserName();
        if (name != null && !name.isEmpty()) {
            tvChipAdminName.setText("👤 " + name + (isAdmin ? "" : " (Nhân viên)"));
        } else {
            tvChipAdminName.setText(isAdmin ? "👤 Chủ trọ (Admin)" : "👤 Nhân viên (EMP)");
        }

        if (!isAdmin) {
            if (tvChipElectricity != null) tvChipElectricity.setVisibility(View.GONE);
            if (tvChipStaffCount != null) tvChipStaffCount.setVisibility(View.GONE);
        }

        String userId = sessionManager.getCurrentUserId();
        if (userId != null && !userId.isEmpty()) {
            FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS).document(userId)
                    .get()
                    .addOnSuccessListener(documentSnapshot -> {
                        if (isAdded() && documentSnapshot.exists()) {
                            String phone = documentSnapshot.getString("phone");
                            if (phone != null && !phone.isEmpty()) {
                                tvChipAdminPhone.setText("📱 " + phone);
                            } else {
                                tvChipAdminPhone.setText("📱 Chưa cập nhật");
                            }
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (isAdded()) {
                            tvChipAdminPhone.setText("📱 Chưa cập nhật");
                        }
                    });

            if (isAdmin) {
                // 2. Load Real Electricity Price from Admin's first building
                FirebaseHelper.getFirestore().collection(FirestoreCollections.BUILDINGS)
                        .whereEqualTo("createdBy", userId)
                        .limit(1)
                        .get()
                        .addOnSuccessListener(buildingSnap -> {
                            if (isAdded() && buildingSnap != null && !buildingSnap.isEmpty()) {
                                String firstBuildingId = buildingSnap.getDocuments().get(0).getId();
                                settingsRepository.getPriceConfig(firstBuildingId, new SettingsRepository.GetPriceConfigCallback() {
                                    @Override
                                    public void onSuccess(PriceConfig config) {
                                        if (isAdded() && config != null && config.electricityPrice > 0) {
                                            tvChipElectricity.setText(String.format("⚡ Điện: %,d đ/kWh", (long) config.electricityPrice));
                                        } else if (isAdded()) {
                                            tvChipElectricity.setText("⚡ Điện: Chưa cấu hình");
                                        }
                                    }

                                    @Override
                                    public void onError(String message) {
                                        if (isAdded()) {
                                            tvChipElectricity.setText("⚡ Điện: Chưa cấu hình");
                                        }
                                    }
                                });
                            } else if (isAdded()) {
                                tvChipElectricity.setText("⚡ Điện: Chưa cấu hình");
                            }
                        })
                        .addOnFailureListener(e -> {
                            if (isAdded()) {
                                tvChipElectricity.setText("⚡ Điện: Chưa cấu hình");
                            }
                        });

                // 3. Count Staff (EMP) created by this Admin
                FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS)
                        .whereEqualTo("createdBy", userId)
                        .get()
                        .addOnSuccessListener(queryDocumentSnapshots -> {
                            if (isAdded() && queryDocumentSnapshots != null) {
                                int staffCount = 0;
                                for (DocumentSnapshot doc : queryDocumentSnapshots) {
                                    String role = doc.getString("role");
                                    if ("EMP".equalsIgnoreCase(role)) {
                                        staffCount++;
                                    }
                                }
                                tvChipStaffCount.setText(String.format("👥 %02d Nhân viên", staffCount));
                            }
                        })
                        .addOnFailureListener(e -> {
                            if (isAdded()) {
                                tvChipStaffCount.setText("👥 00 Nhân viên");
                            }
                        });
            }
        } else {
            tvChipAdminPhone.setText("📱 Chưa cập nhật");
            if (isAdmin) {
                tvChipElectricity.setText("⚡ Điện: Chưa cấu hình");
                tvChipStaffCount.setText("👥 00 Nhân viên");
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        // Refresh price chip when returning from PriceConfigActivity
        loadData();
    }
}