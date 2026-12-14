package com.example.btlptudd_nhm11.ui.tenants;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.models.RentalHistory;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;
import com.google.android.material.card.MaterialCardView;

import java.util.List;

/**
 * Adapter hiển thị từng lần lưu trú của khách trong popup dialog_rental_history_detail.xml
 * sử dụng layout item_tenant_stay_history.xml.
 */
public class TenantStayHistoryAdapter extends RecyclerView.Adapter<TenantStayHistoryAdapter.ViewHolder> {

    private final List<RentalHistory> stayList;

    public TenantStayHistoryAdapter(@NonNull List<RentalHistory> stayList) {
        this.stayList = stayList;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_tenant_stay_history, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RentalHistory item = stayList.get(position);
        if (item == null) return;

        Context context = holder.itemView.getContext();

        String room = nonEmptyOrDefault(item.getRoomName(), "Phòng");
        String building = nonEmptyOrDefault(item.getBuildingName(), "Tòa nhà");
        holder.tvHistoryRoomBuilding.setText(room + " • " + building);

        boolean active = RentalHistoryActivity.STATUS_ACTIVE.equalsIgnoreCase(safeTrim(item.getStatus()));
        if (active) {
            holder.cardHistoryStatusBadge.setCardBackgroundColor(
                    ContextCompat.getColor(context, R.color.success_container));
            holder.tvHistoryStatusText.setText("Đang lưu trú");
            holder.tvHistoryStatusText.setTextColor(
                    ContextCompat.getColor(context, R.color.success));
        } else {
            holder.cardHistoryStatusBadge.setCardBackgroundColor(
                    ContextCompat.getColor(context, R.color.warning_container));
            holder.tvHistoryStatusText.setText("Đã rời đi");
            holder.tvHistoryStatusText.setTextColor(
                    ContextCompat.getColor(context, R.color.warning));
        }

        String startDate = RentalHistoryActivity.formatTimestampDate(item.getCheckInDate());
        String endDate = active
                ? "Hiện tại"
                : RentalHistoryActivity.formatTimestampDate(item.getCheckOutDate());

        String durationText;
        if (!startDate.isEmpty() && !endDate.isEmpty()) {
            durationText = startDate + " - " + endDate;
        } else if (!startDate.isEmpty()) {
            durationText = startDate;
        } else {
            durationText = endDate;
        }

        String rawDuration = safeTrim(item.getDurationText());
        if (!rawDuration.isEmpty()) {
            durationText += " (" + rawDuration + ")";
        }
        holder.tvHistoryDuration.setText(durationText.isEmpty() ? "Chưa cập nhật" : durationText);

        String contractInfo = nonEmptyOrDefault(item.getContractDetail(), "Hợp đồng thuê phòng");
        holder.tvHistoryContractType.setText(contractInfo);

        if (item.getMonthlyRent() > 0) {
            holder.tvHistoryRentalPrice.setText(FormatUtils.formatCurrency(item.getMonthlyRent()) + "/tháng");
        } else {
            holder.tvHistoryRentalPrice.setText("—");
        }
    }

    @Override
    public int getItemCount() {
        return stayList.size();
    }

    @NonNull
    private String safeTrim(@Nullable String value) {
        return value != null ? value.trim() : "";
    }

    @NonNull
    private String nonEmptyOrDefault(@Nullable String value, @NonNull String fallback) {
        String trimmed = safeTrim(value);
        return trimmed.isEmpty() ? fallback : trimmed;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView cardStayHistoryItem;
        final TextView tvHistoryRoomBuilding;
        final MaterialCardView cardHistoryStatusBadge;
        final TextView tvHistoryStatusText;
        final TextView tvHistoryDuration;
        final TextView tvHistoryContractType;
        final TextView tvHistoryRentalPrice;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardStayHistoryItem = itemView.findViewById(R.id.cardStayHistoryItem);
            tvHistoryRoomBuilding = itemView.findViewById(R.id.tvHistoryRoomBuilding);
            cardHistoryStatusBadge = itemView.findViewById(R.id.cardHistoryStatusBadge);
            tvHistoryStatusText = itemView.findViewById(R.id.tvHistoryStatusText);
            tvHistoryDuration = itemView.findViewById(R.id.tvHistoryDuration);
            tvHistoryContractType = itemView.findViewById(R.id.tvHistoryContractType);
            tvHistoryRentalPrice = itemView.findViewById(R.id.tvHistoryRentalPrice);
        }
    }
}