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

public class AdminSettingsFragment extends Fragment {

    private TextView tvChipElectricity, tvChipAdminName, tvChipAdminPhone, tvChipStaffCount;
    private SettingsRepository settingsRepository;
    private SessionManager sessionManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_admin_settings, container, false);
        
        sessionManager = new SessionManager(requireContext());
        settingsRepository = new SettingsRepository(requireContext());

        initViews(view);
        setupListeners(view);
        loadData();

        return view;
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
        // 1. Load Admin info from SessionManager
        String name = sessionManager.getCurrentUserName();
        if (name != null && !name.isEmpty()) {
            tvChipAdminName.setText("👤 " + name);
        } else {
            tvChipAdminName.setText("👤 Chủ trọ (Admin)");
        }

        String userId = sessionManager.getCurrentUserId();
        if (userId != null) {
            FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS).document(userId)
                    .get()
                    .addOnSuccessListener(documentSnapshot -> {
                        if (isAdded() && documentSnapshot.exists()) {
                            String phone = documentSnapshot.getString("phone");
                            if (phone != null && !phone.isEmpty()) {
                                tvChipAdminPhone.setText("📱 " + phone);
                            } else {
                                tvChipAdminPhone.setText("📱 0984 892 368");
                            }
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (isAdded()) {
                            tvChipAdminPhone.setText("📱 0984 892 368");
                        }
                    });
        } else {
            tvChipAdminPhone.setText("📱 0984 892 368");
        }

        // 2. Load Real Electricity Price from Firestore
        settingsRepository.getPriceConfig("BUILDING_DEMO_01", new SettingsRepository.GetPriceConfigCallback() {
            @Override
            public void onSuccess(PriceConfig config) {
                if (isAdded() && config != null && config.electricityPrice > 0) {
                    tvChipElectricity.setText(String.format("⚡ Điện: %,d đ/kWh", (long) config.electricityPrice));
                }
            }

            @Override
            public void onError(String message) {
                // Keep default if error or empty
            }
        });

        // 3. Count Staff (EMP) from Firestore users collection
        FirebaseHelper.getFirestore().collection(FirestoreCollections.USERS)
                .whereEqualTo("role", "EMP")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (isAdded() && queryDocumentSnapshots != null) {
                        int staffCount = queryDocumentSnapshots.size();
                        tvChipStaffCount.setText(String.format("👥 %02d Nhân viên", staffCount));
                    }
                })
                .addOnFailureListener(e -> {
                    // Keep default 0
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        // Refresh price chip when returning from PriceConfigActivity
        loadData();
    }
}