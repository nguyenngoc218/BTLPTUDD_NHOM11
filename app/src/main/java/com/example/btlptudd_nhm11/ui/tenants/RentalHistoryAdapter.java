package com.example.btlptudd_nhm11.ui.tenants;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.models.RentalHistory;
import com.example.btlptudd_nhm11.core.models.Tenant;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.Timestamp;

import java.io.Serializable;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adapter cho danh sách lịch sử thuê phòng trên activity_rental_history.xml (item_admin_tenant.xml).
 */
public class RentalHistoryAdapter extends RecyclerView.Adapter<RentalHistoryAdapter.ViewHolder> {

    public interface OnTenantHistoryClickListener {
        void onViewDetailClick(@NonNull TenantHistoryRow row);
    }

    /**
     * Gom thông tin khách thuê (Tenant) + bản ghi lịch sử (RentalHistory) + toàn bộ lịch sử lưu trú.
     */
    public static class TenantHistoryRow implements Serializable {
        private final Tenant tenant;
        private final RentalHistory primaryHistory;
        private final ArrayList<RentalHistory> stayHistories;

        public TenantHistoryRow(@NonNull Tenant tenant,
                                @Nullable RentalHistory primaryHistory,
                                @NonNull List<RentalHistory> stayHistories) {
            this.tenant = tenant;
            this.primaryHistory = primaryHistory;
            this.stayHistories = new ArrayList<>(stayHistories);
        }

        @NonNull
        public Tenant getTenant() {
            return tenant;
        }

        @Nullable
        public RentalHistory getPrimaryHistory() {
            return primaryHistory;
        }

        @NonNull
        public ArrayList<RentalHistory> getStayHistories() {
            return stayHistories;
        }

        public boolean isStaying() {
            String rawStatus = primaryHistory != null && primaryHistory.getStatus() != null
                    ? primaryHistory.getStatus()
                    : tenant.getStatus();
            if (rawStatus == null) return false;
            String normalized = removeDiacritics(rawStatus.trim().toLowerCase(Locale.ROOT));
            return "active".equals(normalized) || normalized.contains("dang luu tru");
        }

        public boolean matchesQuery(@NonNull String query) {
            String normalizedQuery = normalizeForSearch(query);
            String compactQuery = compactForSearch(query);

            if (normalizedQuery.isEmpty() && compactQuery.isEmpty()) {
                return true;
            }

            return containsNormalized(tenant.getFullName(), normalizedQuery)
                    || containsCompact(tenant.getPhone(), compactQuery)
                    || containsCompact(tenant.getCccd(), compactQuery)
                    || containsCompact(tenant.getLicensePlate(), compactQuery)
                    || containsNormalized(tenant.getAddress(), normalizedQuery)
                    || (primaryHistory != null && (
                    containsNormalized(primaryHistory.getRoomName(), normalizedQuery)
                            || containsCompact(primaryHistory.getRoomName(), compactQuery)
                            || containsNormalized(primaryHistory.getBuildingName(), normalizedQuery)
                            || containsNormalized(primaryHistory.getContractDetail(), normalizedQuery)
            ));
        }

        private boolean containsNormalized(@Nullable String source, @NonNull String normalizedQuery) {
            if (source == null || normalizedQuery.isEmpty()) return false;
            return normalizeForSearch(source).contains(normalizedQuery);
        }

        private boolean containsCompact(@Nullable String source, @NonNull String compactQuery) {
            if (source == null || compactQuery.isEmpty()) return false;
            return compactForSearch(source).contains(compactQuery);
        }

        @NonNull
        private String normalizeForSearch(@NonNull String input) {
            String noDiacritics = removeVietnameseDiacritics(input.toLowerCase(Locale.ROOT));
            return noDiacritics.replaceAll("\\s+", " ").trim();
        }

        @NonNull
        private String compactForSearch(@NonNull String input) {
            String noDiacritics = removeVietnameseDiacritics(input.toLowerCase(Locale.ROOT));
            return noDiacritics.replaceAll("[\\s.\\-_/]", "");
        }

        @NonNull
        private String removeVietnameseDiacritics(@NonNull String input) {
            String temp = Normalizer.normalize(input, Normalizer.Form.NFD);
            return temp.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                    .replace('đ', 'd')
                    .replace('Đ', 'd');
        }
    }

    private final List<TenantHistoryRow> items;
    private final OnTenantHistoryClickListener listener;

    public RentalHistoryAdapter(@NonNull List<TenantHistoryRow> items,
                                @NonNull OnTenantHistoryClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_tenant, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TenantHistoryRow row = items.get(position);
        Context context = holder.itemView.getContext();
        Tenant tenant = row.getTenant();
        RentalHistory history = row.getPrimaryHistory();

        String roomCode = extractRoomCode(history != null ? history.getRoomName() : null);
        holder.tvTenantRoomCodeBadge.setText(roomCode);
        holder.tvTenantFloorLabel.setText(extractFloorText(history));

        String fullName = nonEmptyOrNull(tenant.getFullName());
        if (fullName == null && history != null) {
            fullName = nonEmptyOrNull(history.getTenantName());
        }
        holder.tvTenantName.setText(fullName != null ? fullName : "Chưa cập nhật tên");
        holder.tvTenantPhone.setText(nonEmptyOrDefault(tenant.getPhone(), "Chưa có SĐT"));

        boolean staying = row.isStaying();
        holder.tvTenantStayRange.setText(buildStayRangeText(history, staying));
        holder.tvTenantOldRent.setText(buildOldRentText(history));

        bindDepositAndHandover(context, holder, history);

        View.OnClickListener openDetail = v -> listener.onViewDetailClick(row);
        holder.cardTenantItem.setOnClickListener(openDetail);
        holder.btnViewTenantDetailHistory.setOnClickListener(openDetail);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private void bindDepositAndHandover(@NonNull Context context,
                                        @NonNull ViewHolder holder,
                                        @Nullable RentalHistory history) {
        String detail = history != null ? nonEmptyOrNull(history.getContractDetail()) : null;
        String normalized = detail != null
                ? removeDiacritics(detail.toLowerCase(Locale.ROOT))
                : "";

        int accentColor;
        int containerColor;
        String depositStatusText;

        double baseDeposit = history != null ? history.getMonthlyRent() : 0;
        String formattedFullDeposit = formatCurrency(baseDeposit);

        boolean isTransfer = normalized.contains("chuyen nhuong") || normalized.contains("chuyen coc");
        boolean isFullRefund = normalized.contains("hoan coc 100") || normalized.contains("hoan 100%");
        boolean isPartialRefund = !isFullRefund && (
                normalized.contains("hoan mot phan")
                        || normalized.contains("mot phan")
                        || normalized.contains("khau tru")
                        || normalized.contains("tru coc")
        );

        if (isTransfer) {
            accentColor = ContextCompat.getColor(context, R.color.primary);
            containerColor = ContextCompat.getColor(context, R.color.primary_container);
            depositStatusText = "Chuyển nhượng cọc";
        } else if (isPartialRefund) {
            accentColor = ContextCompat.getColor(context, R.color.warning);
            containerColor = ContextCompat.getColor(context, R.color.warning_container);
            double actualRefund = extractPartialRefundAmount(normalized, baseDeposit);
            String formattedActualRefund = formatCurrency(actualRefund);
            depositStatusText = formattedActualRefund != null
                    ? "Hoàn cọc một phần\n(" + formattedActualRefund + ")"
                    : "Hoàn cọc một phần";
        } else {
            accentColor = ContextCompat.getColor(context, R.color.success);
            containerColor = ContextCompat.getColor(context, R.color.success_container);
            depositStatusText = formattedFullDeposit != null
                    ? "Hoàn cọc 100%\n(" + formattedFullDeposit + ")"
                    : "Hoàn cọc 100%";
        }

        holder.tvTenantDepositStatus.setText(depositStatusText);
        holder.tvTenantDepositStatus.setTextColor(accentColor);

        if (detail != null) {
            holder.cardHandoverNote.setVisibility(View.VISIBLE);
            holder.cardHandoverNote.setStrokeColor(containerColor);
            holder.tvTenantHandoverNote.setText(detail);
            holder.ivHandoverNoteIcon.setImageResource(R.drawable.ic_tick);
            ImageViewCompat.setImageTintList(holder.ivHandoverNoteIcon, ColorStateList.valueOf(accentColor));
        } else {
            holder.cardHandoverNote.setVisibility(View.GONE);
        }
    }

    private double extractPartialRefundAmount(@NonNull String normalizedDetail, double baseDeposit) {
        Matcher directMatcher = Pattern
                .compile("hoan[^()]*\\(([0-9.,]+)\\s*d")
                .matcher(normalizedDetail);
        if (directMatcher.find()) {
            double parsed = parseCurrencyNumber(directMatcher.group(1));
            if (parsed > 0) return parsed;
        }

        Matcher deductMatcher = Pattern
                .compile("(?:khau tru|tru)\\s+([0-9.,]+)\\s*d")
                .matcher(normalizedDetail);
        if (deductMatcher.find() && baseDeposit > 0) {
            double deducted = parseCurrencyNumber(deductMatcher.group(1));
            if (deducted > 0 && baseDeposit > deducted) {
                return baseDeposit - deducted;
            }
        }

        return 0;
    }

    private double parseCurrencyNumber(@Nullable String rawNumber) {
        if (rawNumber == null) return 0;
        String digitsOnly = rawNumber.replaceAll("[^0-9]", "");
        if (digitsOnly.isEmpty()) return 0;
        try {
            return Double.parseDouble(digitsOnly);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String extractRoomCode(@Nullable String roomName) {
        if (roomName == null || roomName.trim().isEmpty()) return "--";
        String cleaned = roomName.trim().replaceFirst("(?i)^p\\.?\\s*", "");
        return cleaned.isEmpty() ? roomName.trim() : cleaned;
    }

    private String extractFloorText(@Nullable RentalHistory history) {
        if (history != null) {
            String roomCode = extractRoomCode(history.getRoomName());
            String digits = roomCode.replaceAll("\\D+", "");
            if (!digits.isEmpty()) {
                int floor = Character.getNumericValue(digits.charAt(0));
                if (floor > 0) {
                    return "Tầng " + floor;
                }
            }
        }
        return "Tầng 1";
    }

    private String buildOldRentText(@Nullable RentalHistory history) {
        if (history == null) return "—";
        String formatted = formatCurrency(history.getMonthlyRent());
        return formatted != null ? formatted + "/th" : "—";
    }

    @Nullable
    private String formatCurrency(double amount) {
        if (amount <= 0) return null;
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.GERMANY);
        DecimalFormat formatter = new DecimalFormat("#,###", symbols);
        return formatter.format(Math.round(amount)) + " đ";
    }

    @NonNull
    private String formatTimestamp(@Nullable Timestamp timestamp) {
        if (timestamp == null || timestamp.toDate() == null) return "";
        return FormatUtils.formatDate(timestamp.toDate().getTime());
    }

    private String buildStayRangeText(@Nullable RentalHistory history, boolean staying) {
        if (history == null) {
            return staying ? "Đang lưu trú" : "Đã rời đi";
        }
        String start = formatTimestamp(history.getCheckInDate());
        String end = staying
                ? "Hiện tại"
                : formatTimestamp(history.getCheckOutDate());

        String range;
        if (!start.isEmpty() && !end.isEmpty()) {
            range = start + " - " + end;
        } else if (!start.isEmpty()) {
            range = start;
        } else if (!end.isEmpty()) {
            range = end;
        } else {
            range = staying ? "Đang lưu trú" : "Đã rời đi";
        }

        if (history.getDurationText() != null && !history.getDurationText().trim().isEmpty()) {
            range += " (" + history.getDurationText().trim() + ")";
        }
        return range;
    }

    @Nullable
    private String nonEmptyOrNull(@Nullable String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String nonEmptyOrDefault(@Nullable String value, String fallback) {
        String result = nonEmptyOrNull(value);
        return result != null ? result : fallback;
    }

    @NonNull
    private static String removeDiacritics(@NonNull String input) {
        String temp = Normalizer.normalize(input, Normalizer.Form.NFD);
        return temp.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd');
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView cardTenantItem;
        final TextView tvTenantRoomCodeBadge;
        final TextView tvTenantFloorLabel;
        final TextView tvTenantName;
        final TextView tvTenantPhone;
        final TextView tvTenantStayRange;
        final TextView tvTenantOldRent;
        final TextView tvTenantDepositStatus;
        final MaterialCardView cardHandoverNote;
        final ImageView ivHandoverNoteIcon;
        final TextView tvTenantHandoverNote;
        final MaterialButton btnViewTenantDetailHistory;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardTenantItem = itemView.findViewById(R.id.cardTenantItem);
            tvTenantRoomCodeBadge = itemView.findViewById(R.id.tvTenantRoomCodeBadge);
            tvTenantFloorLabel = itemView.findViewById(R.id.tvTenantFloorLabel);
            tvTenantName = itemView.findViewById(R.id.tvTenantName);
            tvTenantPhone = itemView.findViewById(R.id.tvTenantPhone);
            tvTenantStayRange = itemView.findViewById(R.id.tvTenantStayRange);
            tvTenantOldRent = itemView.findViewById(R.id.tvTenantOldRent);
            tvTenantDepositStatus = itemView.findViewById(R.id.tvTenantDepositStatus);
            cardHandoverNote = itemView.findViewById(R.id.cardHandoverNote);
            ivHandoverNoteIcon = itemView.findViewById(R.id.ivHandoverNoteIcon);
            tvTenantHandoverNote = itemView.findViewById(R.id.tvTenantHandoverNote);
            btnViewTenantDetailHistory = itemView.findViewById(R.id.btnViewTenantDetailHistory);
        }
    }
}