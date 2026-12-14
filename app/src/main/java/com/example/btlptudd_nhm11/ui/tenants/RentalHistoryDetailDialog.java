package com.example.btlptudd_nhm11.ui.tenants;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.models.RentalHistory;
import com.example.btlptudd_nhm11.core.models.Tenant;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

/**
 * Popup chi tiết hồ sơ khách thuê & tra cứu lịch sử lưu trú (dialog_rental_history_detail.xml).
 */
public class RentalHistoryDetailDialog extends DialogFragment {

    private static final String ARG_TENANT = "arg_tenant";
    private static final String ARG_PRIMARY_HISTORY = "arg_primary_history";
    private static final String ARG_STAY_HISTORIES = "arg_stay_histories";

    private Tenant tenant;
    private RentalHistory primaryHistory;
    private ArrayList<RentalHistory> stayHistories = new ArrayList<>();

    public static RentalHistoryDetailDialog newInstance(@NonNull Tenant tenant,
                                                        @Nullable RentalHistory primaryHistory,
                                                        @NonNull ArrayList<RentalHistory> stayHistories) {
        RentalHistoryDetailDialog dialog = new RentalHistoryDetailDialog();
        Bundle args = new Bundle();
        args.putSerializable(ARG_TENANT, tenant);
        if (primaryHistory != null) {
            args.putSerializable(ARG_PRIMARY_HISTORY, primaryHistory);
        }
        args.putSerializable(ARG_STAY_HISTORIES, stayHistories);
        dialog.setArguments(args);
        return dialog;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            Object tObj = args.getSerializable(ARG_TENANT);
            if (tObj instanceof Tenant) {
                tenant = (Tenant) tObj;
            }
            Object pObj = args.getSerializable(ARG_PRIMARY_HISTORY);
            if (pObj instanceof RentalHistory) {
                primaryHistory = (RentalHistory) pObj;
            }
            Object hObj = args.getSerializable(ARG_STAY_HISTORIES);
            if (hObj instanceof ArrayList<?>) {
                ArrayList<?> rawList = (ArrayList<?>) hObj;
                stayHistories = new ArrayList<>();
                for (Object item : rawList) {
                    if (item instanceof RentalHistory) {
                        stayHistories.add((RentalHistory) item);
                    }
                }
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_rental_history_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView tvPopupTenantName = view.findViewById(R.id.tvPopupTenantName);
        TextView tvPopupTenantLocation = view.findViewById(R.id.tvPopupTenantLocation);
        MaterialCardView btnCloseTenantHistoryPopup = view.findViewById(R.id.btnCloseTenantHistoryPopup);

        TextView tvPopupTenantPhone = view.findViewById(R.id.tvPopupTenantPhone);
        TextView tvPopupTenantIdCard = view.findViewById(R.id.tvPopupTenantIdCard);
        TextView tvPopupTenantLicensePlate = view.findViewById(R.id.tvPopupTenantLicensePlate);
        TextView tvPopupTenantAddress = view.findViewById(R.id.tvPopupTenantAddress);

        TextView tvPopupStayHistoryTitle = view.findViewById(R.id.tvPopupStayHistoryTitle);
        RecyclerView rvPopupStayHistory = view.findViewById(R.id.rvPopupStayHistory);

        if (btnCloseTenantHistoryPopup != null) {
            btnCloseTenantHistoryPopup.setOnClickListener(v -> dismiss());
        }

        String name = (tenant != null && nonEmptyOrNull(tenant.getFullName()) != null)
                ? tenant.getFullName().trim()
                : (primaryHistory != null && nonEmptyOrNull(primaryHistory.getTenantName()) != null
                   ? primaryHistory.getTenantName().trim()
                   : "Khách thuê");
        tvPopupTenantName.setText(name);

        boolean isActive = primaryHistory != null
                && RentalHistoryActivity.STATUS_ACTIVE.equalsIgnoreCase(safeTrim(primaryHistory.getStatus()));
        String building = (primaryHistory != null && nonEmptyOrNull(primaryHistory.getBuildingName()) != null)
                ? primaryHistory.getBuildingName().trim() : "Chưa rõ tòa";
        String room = (primaryHistory != null && nonEmptyOrNull(primaryHistory.getRoomName()) != null)
                ? primaryHistory.getRoomName().trim() : "Chưa rõ phòng";

        if (isActive) {
            tvPopupTenantLocation.setText("Vị trí hiện tại: " + building + " • " + room);
        } else {
            tvPopupTenantLocation.setText("Hợp đồng đã kết thúc • " + building + " • " + room);
        }

        tvPopupTenantPhone.setText(safeText(tenant != null ? tenant.getPhone() : null, "Chưa có SĐT"));
        tvPopupTenantIdCard.setText(safeText(tenant != null ? tenant.getCccd() : null, "Chưa có CCCD"));
        tvPopupTenantLicensePlate.setText(safeText(tenant != null ? tenant.getLicensePlate() : null, "Không có"));
        tvPopupTenantAddress.setText(safeText(tenant != null ? tenant.getAddress() : null, "Chưa cập nhật"));

        List<RentalHistory> displayList = new ArrayList<>(stayHistories);
        if (displayList.isEmpty() && primaryHistory != null) {
            displayList.add(primaryHistory);
        }

        tvPopupStayHistoryTitle.setText("Tra Cứu Lịch Sử Lưu Trú (" + displayList.size() + ")");

        rvPopupStayHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvPopupStayHistory.setAdapter(new TenantStayHistoryAdapter(displayList));
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null && dialog.getWindow() != null) {
            Window window = dialog.getWindow();
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    private String safeText(@Nullable String value, String fallback) {
        String trimmed = nonEmptyOrNull(value);
        return trimmed != null ? trimmed : fallback;
    }

    @NonNull
    private String safeTrim(@Nullable String value) {
        return value != null ? value.trim() : "";
    }

    @Nullable
    private String nonEmptyOrNull(@Nullable String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}