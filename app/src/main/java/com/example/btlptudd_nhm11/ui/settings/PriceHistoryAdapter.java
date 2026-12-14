package com.example.btlptudd_nhm11.ui.settings;

import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.models.PriceChangeDetail;
import com.example.btlptudd_nhm11.core.models.PriceHistory;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class PriceHistoryAdapter extends RecyclerView.Adapter<PriceHistoryAdapter.ViewHolder> {

    private final List<PriceHistory> historyList;

    public PriceHistoryAdapter(List<PriceHistory> historyList) {
        this.historyList = historyList;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_price_history, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PriceHistory history = historyList.get(position);

        // Header
        if (history.updatedAt != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault());
            String dateStr = sdf.format(history.updatedAt.toDate());
            holder.tvDate.setText(dateStr);
        } else {
            holder.tvDate.setText("Chưa xác định");
        }

        // Status Badge
        if (position == 0) {
            holder.tvStatus.setText("ĐANG ÁP DỤNG");
            holder.tvStatus.setBackgroundTintList(ColorStateList.valueOf(holder.itemView.getContext().getResources().getColor(R.color.primary)));
            holder.tvStatus.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.surface));
        } else {
            holder.tvStatus.setText(history.isInitial ? "KHỞI TẠO" : "ĐÃ KẾT THÚC");
            holder.tvStatus.setBackgroundTintList(ColorStateList.valueOf(holder.itemView.getContext().getResources().getColor(R.color.surface_secondary)));
            holder.tvStatus.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.text_secondary));
        }

        // Content
        holder.llDetailsContainer.removeAllViews();
        if (history.isInitial) {
            holder.tvSummary.setVisibility(View.VISIBLE);
            holder.tvSummary.setText(history.summaryNote != null ? history.summaryNote : "Thiết lập giá khởi tạo cho tòa nhà.");
            holder.llDetailsContainer.setVisibility(View.GONE);
        } else {
            holder.tvSummary.setVisibility(View.GONE);
            holder.llDetailsContainer.setVisibility(View.VISIBLE);

            if (history.changes != null && !history.changes.isEmpty()) {
                for (PriceChangeDetail detail : history.changes) {
                    View detailView = LayoutInflater.from(holder.itemView.getContext()).inflate(R.layout.item_price_change_detail, holder.llDetailsContainer, false);
                    
                    TextView tvLabel = detailView.findViewById(R.id.tv_detail_label);
                    TextView tvDelta = detailView.findViewById(R.id.tv_detail_delta);
                    TextView tvOld = detailView.findViewById(R.id.tv_detail_old);
                    TextView tvNew = detailView.findViewById(R.id.tv_detail_new);

                    tvLabel.setText(detail.label);
                    tvDelta.setText(detail.deltaText);
                    tvOld.setText(detail.oldValueText);
                    tvOld.setPaintFlags(tvOld.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                    tvNew.setText(detail.newValueText);

                    // Set delta color based on positive/negative
                    if (detail.deltaText.startsWith("+")) {
                        tvDelta.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.error));
                        tvDelta.setBackgroundTintList(ColorStateList.valueOf(holder.itemView.getContext().getResources().getColor(R.color.error_container)));
                    } else if (detail.deltaText.startsWith("-")) {
                        tvDelta.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.success));
                        tvDelta.setBackgroundTintList(ColorStateList.valueOf(holder.itemView.getContext().getResources().getColor(R.color.success_container)));
                    } else {
                        tvDelta.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.primary));
                        tvDelta.setBackgroundTintList(ColorStateList.valueOf(holder.itemView.getContext().getResources().getColor(R.color.surface_variant)));
                    }

                    holder.llDetailsContainer.addView(detailView);
                }
            } else {
                holder.tvSummary.setVisibility(View.VISIBLE);
                holder.tvSummary.setText("Cập nhật thông tin phụ (không đổi giá).");
            }
        }
    }

    @Override
    public int getItemCount() {
        return historyList != null ? historyList.size() : 0;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDate, tvStatus, tvSummary;
        LinearLayout llDetailsContainer;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tv_history_date);
            tvStatus = itemView.findViewById(R.id.tv_history_status);
            tvSummary = itemView.findViewById(R.id.tv_history_summary);
            llDetailsContainer = itemView.findViewById(R.id.ll_details_container);
        }
    }
}