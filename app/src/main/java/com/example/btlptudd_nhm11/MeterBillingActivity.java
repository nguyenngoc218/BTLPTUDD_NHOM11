package com.example.btlptudd_nhm11;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.BillingFirestoreRepository;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.firebase.TenantContractFirestoreRepository;
import com.example.btlptudd_nhm11.core.models.Contract;
import com.example.btlptudd_nhm11.core.models.Invoice;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.models.Tenant;
import com.example.btlptudd_nhm11.core.models.UtilityReading;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.NumberFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import com.example.btlptudd_nhm11.core.models.PriceConfig;
public class MeterBillingActivity extends AppCompatActivity {

    public static final String EXTRA_ROOM_ID = IntentsKey.EXTRA_ROOM_ID;
    public static final String EXTRA_ROOM_NAME = IntentsKey.EXTRA_ROOM_NAME;
    public static final String EXTRA_FLOOR = IntentsKey.EXTRA_FLOOR_NUMBER;
    public static final String EXTRA_BUILDING_ID = IntentsKey.EXTRA_BUILDING_ID;
    public static final String EXTRA_TENANT_INFO = "extra_tenant_info";
    public static final String EXTRA_ROOM_RENT = IntentsKey.EXTRA_ROOM_PRICE;
    public static final String EXTRA_SERVICE_FEE = "extra_service_fee";
    public static final String EXTRA_MONTH = IntentsKey.EXTRA_MONTH;
    public static final String EXTRA_YEAR = IntentsKey.EXTRA_YEAR;

    public static final String EXTRA_OLD_ELEC = "extra_old_elec";
    public static final String EXTRA_NEW_ELEC = "extra_new_elec";
    public static final String EXTRA_ELEC_PRICE = "extra_elec_price";

    public static final String EXTRA_OLD_WATER = "extra_old_water";
    public static final String EXTRA_NEW_WATER = "extra_new_water";
    public static final String EXTRA_WATER_PRICE = "extra_water_price";

    // Top bar & Hero card
    private MaterialButton btnBackMeterScreen;
    private TextView tvTopUserBadge;
    private TextView tvBillingRoomStatusBadge;
    private TextView tvBillingRoomBadge;
    private TextView tvSelectedRoomLocation;
    private TextView tvSelectedTenantInfo;
    private TextView tvBillingCycleRange;
    private TextView tvMeterClosingDateBadge;

    // Electric card
    private TextView tvElectricUnitPrice;
    private TextView tvElectricOldReading;
    private EditText etElectricNewReading;
    private TextView tvElectricUsageFormula;
    private TextView tvElectricSubtotal;
    private TextView tvElectricComparisonNote;

    // Water card
    private TextView tvWaterUnitPrice;
    private TextView tvWaterOldReading;
    private EditText etWaterNewReading;
    private TextView tvWaterUsageFormula;
    private TextView tvWaterSubtotal;
    private TextView tvWaterQuotaNote;

    // Totals & Breakdown
    private TextView tvUtilityTotalAmount;
    private TextView tvBreakdownTitle;
    private TextView tvBreakdownDueDate;
    private TextView tvBreakdownRoomRent;
    private TextView tvBreakdownElectricLabel;
    private TextView tvBreakdownElectricAmount;
    private TextView tvBreakdownWaterLabel;
    private TextView tvBreakdownWaterAmount;
    private TextView tvBreakdownServiceFee;
    private TextView tvGrandTotalAmount;
    private MaterialButton btnAttachVietQr;

    // Bottom actions
    private MaterialButton btnSaveInvoiceBill;
    private MaterialButton btnShareMeterInvoice;

    // Repositories
    private final FirebaseFirestore db = FirebaseHelper.getFirestore();
    private final BillingFirestoreRepository billingRepo = new BillingFirestoreRepository();
    private final TenantContractFirestoreRepository tenantContractRepo = new TenantContractFirestoreRepository();

    // Dữ liệu kỳ & đơn giá
    private boolean isAdmin = true;
    @Nullable
    private String invoiceId;
    private String roomId;
    private String roomName;
    private int floor;
    private String buildingId;
    private String contractId;
    private String tenantId;
    private String tenantInfo;
    private int month;
    private int year;

    private double roomRent;
    private double serviceFee;
    private double oldElec;
    private double elecPrice;
    private double oldWater;
    private double waterPrice;

    private static final int METER_OPEN_DAY = 25;
    private boolean allowEarlyEntryForAdmin = true;
    private boolean isMeterWindowOpen = true;
    // Kết quả tính toán hiện tại
    private double lastElecUsed;
    private double lastWaterUsed;
    private double lastElecAmount;
    private double lastWaterAmount;
    private double lastGrandTotal;
    private boolean includeVietQr = false;

    private final NumberFormat nf = NumberFormat.getInstance(Locale.GERMANY);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meter_billing);

        readIntentExtras();
        initViews();
        bindInitialInfo();
        setupListeners();
        recalculateAndRender();
        loadBillingContextFromFirestore();
    }

    private void readIntentExtras() {
        Intent intent = getIntent();
        Calendar nowCal = Calendar.getInstance();
        int currentMonth = nowCal.get(Calendar.MONTH) + 1;
        int currentYear = nowCal.get(Calendar.YEAR);

        if (intent == null) {
            isAdmin = true;
            invoiceId = null;
            roomId = "R201";
            roomName = "201";
            floor = 2;
            buildingId = "B01";
            contractId = "";
            tenantId = "";
            tenantInfo = "Khách thuê phòng 201";
            month = currentMonth;
            year = currentYear;
            roomRent = 4500000;
            serviceFee = 200000;
            oldElec = 0;
            elecPrice = 3800;
            oldWater = 0;
            waterPrice = 25000;
            return;
        }

        if (intent.hasExtra(IntentsKey.EXTRA_IS_ADMIN)) {
            isAdmin = intent.getBooleanExtra(IntentsKey.EXTRA_IS_ADMIN, true);
        } else if (intent.hasExtra(IntentsKey.EXTRA_USER_ROLE)) {
            String role = intent.getStringExtra(IntentsKey.EXTRA_USER_ROLE);
            isAdmin = role != null && "ADMIN".equalsIgnoreCase(role.trim());
        }

        String invId = intent.getStringExtra(IntentsKey.EXTRA_INVOICE_ID);
        invoiceId = (invId != null && !invId.trim().isEmpty()) ? invId.trim() : null;

        String rId = intent.getStringExtra(IntentsKey.EXTRA_ROOM_ID);
        roomId = (rId != null && !rId.isEmpty()) ? rId : "R201";

        String rName = intent.getStringExtra(IntentsKey.EXTRA_ROOM_NAME);
        roomName = (rName != null && !rName.isEmpty()) ? rName : "201";

        floor = intent.getIntExtra(IntentsKey.EXTRA_FLOOR_NUMBER,
                intent.getIntExtra("extra_floor", 2));

        String bId = intent.getStringExtra(IntentsKey.EXTRA_BUILDING_ID);
        buildingId = (bId != null && !bId.isEmpty()) ? bId : "B01";

        String cId = intent.getStringExtra(IntentsKey.EXTRA_CONTRACT_ID);
        contractId = cId != null ? cId.trim() : "";

        String tId = intent.getStringExtra(IntentsKey.EXTRA_TENANT_ID);
        tenantId = tId != null ? tId.trim() : "";

        String tName = intent.getStringExtra(IntentsKey.EXTRA_TENANT_NAME);
        String tInfo = intent.getStringExtra(EXTRA_TENANT_INFO);
        if (tName != null && !tName.isEmpty()) {
            tenantInfo = "Khách: " + tName;
        } else if (tInfo != null && !tInfo.isEmpty()) {
            tenantInfo = tInfo;
        } else {
            tenantInfo = "Khách thuê phòng " + roomName;
        }

        month = intent.getIntExtra(EXTRA_MONTH, currentMonth);
        year = intent.getIntExtra(EXTRA_YEAR, currentYear);

        roomRent = intent.getDoubleExtra(IntentsKey.EXTRA_ROOM_PRICE,
                intent.getDoubleExtra("extra_room_rent", 4500000));
        serviceFee = intent.getDoubleExtra(EXTRA_SERVICE_FEE, 200000);

        oldElec = intent.getDoubleExtra(EXTRA_OLD_ELEC, 0);
        double ep = intent.getDoubleExtra(EXTRA_ELEC_PRICE, 3800);
        elecPrice = ep > 0 ? ep : 3800;

        oldWater = intent.getDoubleExtra(EXTRA_OLD_WATER, 0);
        double wp = intent.getDoubleExtra(EXTRA_WATER_PRICE, 25000);
        waterPrice = wp > 0 ? wp : 25000;
    }

    private void loadBillingContextFromFirestore() {
        if (TextUtils.isEmpty(roomId)) return;

        db.collection(FirestoreCollections.ROOMS)
                .document(roomId)
                .get()
                .addOnSuccessListener(roomDoc -> {
                    if (roomDoc != null && roomDoc.exists()) {
                        Room r = roomDoc.toObject(Room.class);
                        if (r != null) {
                            if (!TextUtils.isEmpty(r.roomName)) roomName = r.roomName;
                            if (r.floor > 0) floor = r.floor;
                            if (!TextUtils.isEmpty(r.buildingId)) buildingId = r.buildingId;
                            if (r.roomPrice > 0 && roomRent <= 0) roomRent = r.roomPrice;
                            if (!TextUtils.isEmpty(r.currentContractId) && TextUtils.isEmpty(contractId)) {
                                contractId = r.currentContractId;
                            }
                        }
                    }

                    fetchPriceConfigForBuilding();
                    fetchContractAndTenantInfo();
                    fetchPreviousReadingIfNeeded();
                    bindInitialInfo();
                    recalculateAndRender();
                    applyBillingCycleGate();
                })
                .addOnFailureListener(e -> {
                    fetchPriceConfigForBuilding();
                    fetchContractAndTenantInfo();
                    fetchPreviousReadingIfNeeded();
                    bindInitialInfo();
                    recalculateAndRender();
                    applyBillingCycleGate();
                });
    }

    private void fetchContractAndTenantInfo() {
        tenantContractRepo.fetchContractsByRoom(roomId, new BillingFirestoreRepository.DataCallback<List<Contract>>() {
            @Override
            public void onSuccess(List<Contract> contracts) {
                if (contracts != null) {
                    for (Contract c : contracts) {
                        if (c == null) continue;
                        if ("ACTIVE".equalsIgnoreCase(c.status) || c.contractId.equals(contractId)) {
                            if (TextUtils.isEmpty(contractId)) contractId = c.contractId;
                            if (TextUtils.isEmpty(tenantId)) tenantId = c.tenantId;
                            if (c.roomPrice > 0) roomRent = c.roomPrice;
                            break;
                        }
                    }
                }

                if (!TextUtils.isEmpty(tenantId)) {
                    tenantContractRepo.fetchTenants(null, new BillingFirestoreRepository.DataCallback<List<Tenant>>() {
                        @Override
                        public void onSuccess(List<Tenant> tenants) {
                            if (tenants == null) return;
                            for (Tenant t : tenants) {
                                if (t != null && tenantId.equals(t.tenantId) && !TextUtils.isEmpty(t.fullName)) {
                                    tenantInfo = "Khách: " + t.fullName;
                                    tvSelectedTenantInfo.setText(tenantInfo);
                                    break;
                                }
                            }
                        }

                        @Override
                        public void onError(@NonNull Exception e) {
                        }
                    });
                }
            }

            @Override
            public void onError(@NonNull Exception e) {
            }
        });
    }

    private void fetchPreviousReadingIfNeeded() {
        Intent intent = getIntent();
        boolean hasExplicitOldElec = intent != null && intent.hasExtra(EXTRA_OLD_ELEC);
        boolean hasExplicitOldWater = intent != null && intent.hasExtra(EXTRA_OLD_WATER);
        if (hasExplicitOldElec && hasExplicitOldWater) return;

        db.collection(FirestoreCollections.UTILITY_READINGS)
                .whereEqualTo("roomId", roomId)
                .get()
                .addOnSuccessListener(query -> {
                    int bestPeriodKey = -1;
                    UtilityReading bestReading = null;
                    for (QueryDocumentSnapshot doc : query) {
                        UtilityReading ur = doc.toObject(UtilityReading.class);
                        if (ur == null) continue;
                        int periodKey = ur.year * 100 + ur.month;
                        if (periodKey > bestPeriodKey) {
                            bestPeriodKey = periodKey;
                            bestReading = ur;
                        }
                    }
                    if (bestReading != null) {
                        if (!hasExplicitOldElec && bestReading.newElectricIndex > 0) {
                            oldElec = bestReading.newElectricIndex;
                            tvElectricOldReading.setText(nf.format(Math.round(oldElec)) + " kWh");
                            if (TextUtils.isEmpty(etElectricNewReading.getText().toString().trim())
                                    || "0".equals(etElectricNewReading.getText().toString().trim())) {
                                etElectricNewReading.setText(String.valueOf(Math.round(oldElec)));
                            }
                        }
                        if (!hasExplicitOldWater && bestReading.newWaterIndex > 0) {
                            oldWater = bestReading.newWaterIndex;
                            tvWaterOldReading.setText(nf.format(Math.round(oldWater)) + " m³");
                            if (TextUtils.isEmpty(etWaterNewReading.getText().toString().trim())
                                    || "0".equals(etWaterNewReading.getText().toString().trim())) {
                                etWaterNewReading.setText(String.valueOf(Math.round(oldWater)));
                            }
                        }
                        recalculateAndRender();
                    }
                });
    }

    private void initViews() {
        btnBackMeterScreen = findViewById(R.id.btnBackMeterScreen);
        tvTopUserBadge = findViewById(R.id.tvTopUserBadge);
        tvBillingRoomStatusBadge = findViewById(R.id.tvBillingRoomStatusBadge);
        tvBillingRoomBadge = findViewById(R.id.tvBillingRoomBadge);
        tvSelectedRoomLocation = findViewById(R.id.tvSelectedRoomLocation);
        tvSelectedTenantInfo = findViewById(R.id.tvSelectedTenantInfo);
        tvBillingCycleRange = findViewById(R.id.tvBillingCycleRange);
        tvMeterClosingDateBadge = findViewById(R.id.tvMeterClosingDateBadge);

        tvElectricUnitPrice = findViewById(R.id.tvElectricUnitPrice);
        tvElectricOldReading = findViewById(R.id.tvElectricOldReading);
        etElectricNewReading = findViewById(R.id.etElectricNewReading);
        tvElectricUsageFormula = findViewById(R.id.tvElectricUsageFormula);
        tvElectricSubtotal = findViewById(R.id.tvElectricSubtotal);
        tvElectricComparisonNote = findViewById(R.id.tvElectricComparisonNote);

        tvWaterUnitPrice = findViewById(R.id.tvWaterUnitPrice);
        tvWaterOldReading = findViewById(R.id.tvWaterOldReading);
        etWaterNewReading = findViewById(R.id.etWaterNewReading);
        tvWaterUsageFormula = findViewById(R.id.tvWaterUsageFormula);
        tvWaterSubtotal = findViewById(R.id.tvWaterSubtotal);
        tvWaterQuotaNote = findViewById(R.id.tvWaterQuotaNote);

        tvUtilityTotalAmount = findViewById(R.id.tvUtilityTotalAmount);
        tvBreakdownTitle = findViewById(R.id.tvBreakdownTitle);
        tvBreakdownDueDate = findViewById(R.id.tvBreakdownDueDate);
        tvBreakdownRoomRent = findViewById(R.id.tvBreakdownRoomRent);
        tvBreakdownElectricLabel = findViewById(R.id.tvBreakdownElectricLabel);
        tvBreakdownElectricAmount = findViewById(R.id.tvBreakdownElectricAmount);
        tvBreakdownWaterLabel = findViewById(R.id.tvBreakdownWaterLabel);
        tvBreakdownWaterAmount = findViewById(R.id.tvBreakdownWaterAmount);
        tvBreakdownServiceFee = findViewById(R.id.tvBreakdownServiceFee);
        tvGrandTotalAmount = findViewById(R.id.tvGrandTotalAmount);
        btnAttachVietQr = findViewById(R.id.btnAttachVietQr);

        btnSaveInvoiceBill = findViewById(R.id.btnSaveInvoiceBill);
        btnShareMeterInvoice = findViewById(R.id.btnShareMeterInvoice);
    }

    private void bindInitialInfo() {
        String cycleStr = String.format(Locale.getDefault(), "%02d/%d", month, year);
        String monthOnlyStr = String.format(Locale.getDefault(), "%02d", month);
        int nextMonth = (month == 12) ? 1 : (month + 1);
        int nextYear = (month == 12) ? (year + 1) : year;
        String dueStr = String.format(Locale.getDefault(), "Hạn nộp: 05/%02d/%d", nextMonth, nextYear);

        if (tvTopUserBadge != null) {
            tvTopUserBadge.setText(isAdmin ? "Quản trị" : "Nhân viên");
        }

        tvBillingRoomStatusBadge.setText("Chưa chốt hóa đơn");
        tvBillingRoomBadge.setText(roomName);
        tvSelectedRoomLocation.setText("Phòng " + roomName + " • Tầng " + floor);
        tvSelectedTenantInfo.setText(tenantInfo);
        tvBillingCycleRange.setText("Tháng " + cycleStr);
        tvMeterClosingDateBadge.setText("Kỳ " + cycleStr);

        tvElectricUnitPrice.setText("Đơn giá: " + nf.format(Math.round(elecPrice)) + " đ/kWh");
        tvElectricOldReading.setText(nf.format(Math.round(oldElec)) + " kWh");

        tvWaterUnitPrice.setText("Đơn giá: " + nf.format(Math.round(waterPrice)) + " đ/m³");
        tvWaterOldReading.setText(nf.format(Math.round(oldWater)) + " m³");

        tvBreakdownTitle.setText("Bảng kê chi phí tháng " + monthOnlyStr);
        tvBreakdownDueDate.setText(dueStr);
        tvBreakdownRoomRent.setText(formatVnd(roomRent));
        tvBreakdownServiceFee.setText(formatVnd(serviceFee));

        Intent intent = getIntent();
        if (TextUtils.isEmpty(etElectricNewReading.getText().toString().trim())) {
            if (intent != null && intent.hasExtra(EXTRA_NEW_ELEC) && intent.getDoubleExtra(EXTRA_NEW_ELEC, -1) >= oldElec) {
                etElectricNewReading.setText(String.valueOf(Math.round(intent.getDoubleExtra(EXTRA_NEW_ELEC, oldElec))));
            } else {
                etElectricNewReading.setText(String.valueOf(Math.round(oldElec)));
            }
        }

        if (TextUtils.isEmpty(etWaterNewReading.getText().toString().trim())) {
            if (intent != null && intent.hasExtra(EXTRA_NEW_WATER) && intent.getDoubleExtra(EXTRA_NEW_WATER, -1) >= oldWater) {
                etWaterNewReading.setText(String.valueOf(Math.round(intent.getDoubleExtra(EXTRA_NEW_WATER, oldWater))));
            } else {
                etWaterNewReading.setText(String.valueOf(Math.round(oldWater)));
            }
        }
    }

    private void setupListeners() {
        btnBackMeterScreen.setOnClickListener(v -> finish());

        TextWatcher recalculator = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                recalculateAndRender();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        };

        etElectricNewReading.addTextChangedListener(recalculator);
        etWaterNewReading.addTextChangedListener(recalculator);

        btnAttachVietQr.setOnClickListener(v -> {
            includeVietQr = !includeVietQr;
            btnAttachVietQr.setText(includeVietQr ? "Đã kèm VietQR ✓" : "Kèm mã VietQR");
            Toast.makeText(this,
                    includeVietQr ? "Đã bật đính kèm thông tin VietQR cho hóa đơn" : "Đã bỏ đính kèm VietQR",
                    Toast.LENGTH_SHORT).show();
        });

        btnShareMeterInvoice.setOnClickListener(v -> {
            recalculateAndRender();
            String shareText = buildInvoiceSummaryText();
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, shareText);
            startActivity(Intent.createChooser(shareIntent, "Chia sẻ hóa đơn phòng " + roomName));
        });

        btnSaveInvoiceBill.setOnClickListener(v -> saveAndReturnResult());
    }

    private void recalculateAndRender() {
        double rawNewElec = parseNumber(etElectricNewReading.getText().toString());
        double rawNewWater = parseNumber(etWaterNewReading.getText().toString());

        lastElecUsed = Math.max(0, rawNewElec - oldElec);
        lastWaterUsed = Math.max(0, rawNewWater - oldWater);

        lastElecAmount = lastElecUsed * elecPrice;
        lastWaterAmount = lastWaterUsed * waterPrice;
        double utilityTotal = lastElecAmount + lastWaterAmount;
        lastGrandTotal = roomRent + utilityTotal + serviceFee;

        tvElectricUsageFormula.setText(String.format(Locale.getDefault(),
                "Tiêu thụ: %s kWh × %s đ",
                nf.format(Math.round(lastElecUsed)),
                nf.format(Math.round(elecPrice))));
        tvElectricSubtotal.setText(formatVnd(lastElecAmount));
        if (rawNewElec < oldElec) {
            tvElectricComparisonNote.setText("Lưu ý: Chỉ số điện mới đang nhỏ hơn chỉ số cũ");
        } else {
            tvElectricComparisonNote.setText("Số điện tiêu thụ kỳ này: " + nf.format(Math.round(lastElecUsed)) + " kWh");
        }

        tvWaterUsageFormula.setText(String.format(Locale.getDefault(),
                "Tiêu thụ: %s m³ × %s đ",
                nf.format(Math.round(lastWaterUsed)),
                nf.format(Math.round(waterPrice))));
        tvWaterSubtotal.setText(formatVnd(lastWaterAmount));
        if (rawNewWater < oldWater) {
            tvWaterQuotaNote.setText("Lưu ý: Chỉ số nước mới đang nhỏ hơn chỉ số cũ");
        } else {
            tvWaterQuotaNote.setText("Số nước tiêu thụ kỳ này: " + nf.format(Math.round(lastWaterUsed)) + " m³");
        }

        tvUtilityTotalAmount.setText(formatVnd(utilityTotal));
        tvBreakdownElectricLabel.setText("Tiền điện (" + nf.format(Math.round(lastElecUsed)) + " kWh)");
        tvBreakdownElectricAmount.setText(formatVnd(lastElecAmount));
        tvBreakdownWaterLabel.setText("Tiền nước (" + nf.format(Math.round(lastWaterUsed)) + " m³)");
        tvBreakdownWaterAmount.setText(formatVnd(lastWaterAmount));
        tvGrandTotalAmount.setText(formatVnd(lastGrandTotal));
    }

    private void saveAndReturnResult() {
        double rawNewElec = parseNumber(etElectricNewReading.getText().toString());
        double rawNewWater = parseNumber(etWaterNewReading.getText().toString());

        if (rawNewElec < oldElec) {
            new AlertDialog.Builder(this)
                    .setTitle("Chỉ số điện thấp hơn chỉ số cũ")
                    .setMessage("Chỉ số điện mới (" + nf.format(Math.round(rawNewElec))
                            + ") nhỏ hơn chỉ số cũ (" + nf.format(Math.round(oldElec))
                            + "). Bạn vẫn muốn lưu?")
                    .setNegativeButton("Nhập lại", null)
                    .setPositiveButton("Vẫn lưu", (d, w) -> persistBillingToFirestore(rawNewElec, rawNewWater))
                    .show();
            return;
        }

        if (rawNewWater < oldWater) {
            new AlertDialog.Builder(this)
                    .setTitle("Chỉ số nước thấp hơn chỉ số cũ")
                    .setMessage("Chỉ số nước mới (" + nf.format(Math.round(rawNewWater))
                            + ") nhỏ hơn chỉ số cũ (" + nf.format(Math.round(oldWater))
                            + "). Bạn vẫn muốn lưu?")
                    .setNegativeButton("Nhập lại", null)
                    .setPositiveButton("Vẫn lưu", (d, w) -> persistBillingToFirestore(rawNewElec, rawNewWater))
                    .show();
            return;
        }

        persistBillingToFirestore(rawNewElec, rawNewWater);
    }

    private Timestamp buildDefaultDueDate(int billingMonth, int billingYear) {
        Calendar cal = Calendar.getInstance();
        cal.clear();
        cal.set(Calendar.YEAR, billingYear);
        cal.set(Calendar.MONTH, Math.max(0, billingMonth - 1));
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.add(Calendar.MONTH, 1);
        cal.set(Calendar.DAY_OF_MONTH, 5);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 0);
        return new Timestamp(cal.getTime());
    }

    private void persistBillingToFirestore(double newElecVal, double newWaterVal) {
        double elecUsed = Math.max(0, newElecVal - oldElec);
        double waterUsed = Math.max(0, newWaterVal - oldWater);
        double elecAmount = elecUsed * elecPrice;
        double waterAmount = waterUsed * waterPrice;
        double totalAmount = roomRent + elecAmount + waterAmount + serviceFee;

        String recordedBy = isAdmin ? "ADMIN" : "STAFF";
        Timestamp dueDate = buildDefaultDueDate(month, year);

        DialogUtils.showLoadingDialog(this, "Đang lưu chỉ số & chốt hóa đơn...");

        billingRepo.saveReadingAndGenerateInvoice(
                invoiceId,
                buildingId,
                roomId,
                month,
                year,
                oldElec,
                newElecVal,
                oldWater,
                newWaterVal,
                recordedBy,
                dueDate,
                new BillingFirestoreRepository.DataCallback<BillingFirestoreRepository.InvoiceGenerationResult>() {
                    @Override
                    public void onSuccess(BillingFirestoreRepository.InvoiceGenerationResult result) {
                        DialogUtils.dismissLoadingDialog();
                        Invoice savedInv = result != null ? result.invoice : null;
                        String finalInvoiceId = (savedInv != null && !TextUtils.isEmpty(savedInv.invoiceId))
                                ? savedInv.invoiceId
                                : ("INV_" + roomId + "_" + year + "_" + String.format(Locale.getDefault(), "%02d", month));
                        double finalTotal = savedInv != null ? savedInv.totalAmount : totalAmount;
                        double finalElecAmt = savedInv != null ? savedInv.electricAmount : elecAmount;
                        double finalWaterAmt = savedInv != null ? savedInv.waterAmount : waterAmount;

                        Toast.makeText(MeterBillingActivity.this,
                                "Đã lưu chỉ số & hóa đơn " + finalInvoiceId, Toast.LENGTH_SHORT).show();
                        doReturnResult(finalInvoiceId, newElecVal, newWaterVal, finalElecAmt, finalWaterAmt, finalTotal);
                    }

                    @Override
                    public void onError(@NonNull Exception e) {
                        DialogUtils.dismissLoadingDialog();
                        Toast.makeText(MeterBillingActivity.this,
                                "Lỗi lưu hóa đơn lên Firestore: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        String fallbackInvoiceId = !TextUtils.isEmpty(invoiceId)
                                ? invoiceId
                                : ("INV_" + roomId + "_" + year + "_" + String.format(Locale.getDefault(), "%02d", month));
                        doReturnResult(fallbackInvoiceId, newElecVal, newWaterVal, elecAmount, waterAmount, totalAmount);
                    }
                }
        );
    }

    private void doReturnResult(@NonNull String finalInvoiceId,
                                double newElecVal,
                                double newWaterVal,
                                double elecAmount,
                                double waterAmount,
                                double totalAmount) {
        Intent resultIntent = new Intent();
        resultIntent.putExtra(IntentsKey.EXTRA_INVOICE_ID, finalInvoiceId);
        resultIntent.putExtra(IntentsKey.EXTRA_IS_ADMIN, isAdmin);
        resultIntent.putExtra(IntentsKey.EXTRA_ROOM_ID, roomId);
        resultIntent.putExtra(IntentsKey.EXTRA_ROOM_NAME, roomName);
        resultIntent.putExtra(IntentsKey.EXTRA_BUILDING_ID, buildingId);
        resultIntent.putExtra(IntentsKey.EXTRA_MONTH, month);
        resultIntent.putExtra(IntentsKey.EXTRA_YEAR, year);
        resultIntent.putExtra(IntentsKey.EXTRA_ROOM_PRICE, roomRent);

        resultIntent.putExtra(EXTRA_OLD_ELEC, oldElec);
        resultIntent.putExtra(EXTRA_NEW_ELEC, newElecVal);
        resultIntent.putExtra(EXTRA_ELEC_PRICE, elecPrice);

        resultIntent.putExtra(EXTRA_OLD_WATER, oldWater);
        resultIntent.putExtra(EXTRA_NEW_WATER, newWaterVal);
        resultIntent.putExtra(EXTRA_WATER_PRICE, waterPrice);

        resultIntent.putExtra(EXTRA_SERVICE_FEE, serviceFee);
        resultIntent.putExtra("extra_elec_amount", elecAmount);
        resultIntent.putExtra("extra_water_amount", waterAmount);
        resultIntent.putExtra("extra_total_amount", totalAmount);
        resultIntent.putExtra("extra_include_vietqr", includeVietQr);

        setResult(RESULT_OK, resultIntent);
        finish();
    }

    private String buildInvoiceSummaryText() {
        String cycleStr = String.format(Locale.getDefault(), "%02d/%d", month, year);
        return "HÓA ĐƠN PHÒNG " + roomName + " - KỲ " + cycleStr + "\n"
                + "- Tiền phòng: " + formatVnd(roomRent) + "\n"
                + "- Điện (" + nf.format(Math.round(lastElecUsed)) + " kWh): " + formatVnd(lastElecAmount) + "\n"
                + "- Nước (" + nf.format(Math.round(lastWaterUsed)) + " m³): " + formatVnd(lastWaterAmount) + "\n"
                + "- Dịch vụ: " + formatVnd(serviceFee) + "\n"
                + "TỔNG CỘNG: " + formatVnd(lastGrandTotal)
                + (includeVietQr ? "\n(Đã kèm mã VietQR)" : "");
    }

    private double parseNumber(String text) {
        if (text == null) return 0;
        String cleaned = text.replaceAll("[^0-9.]", "").trim();
        if (cleaned.isEmpty()) return 0;
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String formatVnd(double amount) {
        return nf.format(Math.round(amount)) + " đ";
    }
    private void fetchPriceConfigForBuilding() {
        if (TextUtils.isEmpty(buildingId)) return;

        db.collection(FirestoreCollections.PRICE_CONFIGS)
                .whereEqualTo("buildingId", buildingId.trim())
                .limit(1)
                .get()
                .addOnSuccessListener(query -> {
                    if (query == null || query.isEmpty()) return;
                    PriceConfig cfg = query.getDocuments().get(0).toObject(PriceConfig.class);
                    if (cfg == null) return;

                    if (cfg.electricityPrice > 0) {
                        elecPrice = cfg.electricityPrice;
                    }
                    if (cfg.waterPrice > 0) {
                        waterPrice = cfg.waterPrice;
                    }
                    bindInitialInfo();
                    recalculateAndRender();
                    applyBillingCycleGate();
                });
    }

    private boolean isMeterOpeningDay() {
        int dayOfMonth = Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
        return dayOfMonth >= METER_OPEN_DAY;
    }

    private void applyBillingCycleGate() {
        boolean openByDate = isMeterOpeningDay();
        isMeterWindowOpen = openByDate || (isAdmin && allowEarlyEntryForAdmin);

        etElectricNewReading.setEnabled(isMeterWindowOpen);
        etWaterNewReading.setEnabled(isMeterWindowOpen);
        btnSaveInvoiceBill.setEnabled(isMeterWindowOpen);

        if (!openByDate) {
            tvBillingRoomStatusBadge.setText("Mở chốt từ ngày " + METER_OPEN_DAY);
            if (!isMeterWindowOpen) {
                Toast.makeText(this,
                        "Chưa đến ngày chốt điện nước (mở từ ngày " + METER_OPEN_DAY + " hàng tháng)",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }
}