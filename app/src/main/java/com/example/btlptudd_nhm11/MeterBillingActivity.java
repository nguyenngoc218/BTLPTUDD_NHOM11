package com.example.btlptudd_nhm11;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.BillingFirestoreRepository;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.firebase.SettingsRepository;
import com.example.btlptudd_nhm11.core.firebase.TenantContractFirestoreRepository;
import com.example.btlptudd_nhm11.core.models.Contract;
import com.example.btlptudd_nhm11.core.models.Invoice;
import com.example.btlptudd_nhm11.core.models.PriceConfig;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.models.Tenant;
import com.example.btlptudd_nhm11.core.models.UtilityReading;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.io.InputStream;
import java.net.URL;
import java.text.NumberFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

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
    private SettingsRepository settingsRepo;

    // Dữ liệu kỳ & đơn giá
    private boolean isAdmin = true;
    @Nullable
    private String invoiceId;
    private String roomId = "";
    private String roomName = "";
    private int floor = 0;
    private String buildingId = "";
    private String contractId = "";
    private String tenantId = "";
    private String tenantInfo = "";
    private int month;
    private int year;

    private double roomRent;
    private double serviceFee;
    private double oldElec;
    private double elecPrice;
    private double oldWater;
    private double waterPrice;

    private boolean hasExplicitRoomRent = false;
    private boolean hasExplicitServiceFee = false;
    private boolean hasExplicitElecPrice = false;
    private boolean hasExplicitWaterPrice = false;
    private boolean isBillingContextLoaded = false;

    private boolean hasSavedResult = false;
    @Nullable
    private Intent lastResultIntent = null;

    private static final int METER_OPEN_DAY = 25;
    private boolean allowEarlyEntryForAdmin = true;
    private boolean isMeterWindowOpen = true;

    // Kết quả tính toán hiện tại
    private double lastElecUsed;
    private double lastWaterUsed;
    private double lastElecAmount;
    private double lastWaterAmount;
    private double lastGrandTotal;

    // Cấu hình VietQR (đồng bộ qua SettingsRepository + fallback 3 tầng)
    private boolean includeVietQr = false;
    private String qrImageUrl = "";
    private String bankName = "";
    private String bankAccountNumber = "";
    private String bankAccountHolder = "";

    private final NumberFormat nf = NumberFormat.getInstance(Locale.GERMANY);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meter_billing);
        settingsRepo = new SettingsRepository(this);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finishWithResult();
            }
        });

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
            roomId = "";
            roomName = "";
            floor = 0;
            buildingId = "";
            contractId = "";
            tenantId = "";
            tenantInfo = "";
            month = currentMonth;
            year = currentYear;
            roomRent = 0;
            serviceFee = 0;
            oldElec = 0;
            elecPrice = 0;
            oldWater = 0;
            waterPrice = 0;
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
        roomId = rId != null ? rId.trim() : "";

        String rName = intent.getStringExtra(IntentsKey.EXTRA_ROOM_NAME);
        roomName = rName != null ? rName.trim() : "";

        floor = intent.getIntExtra(IntentsKey.EXTRA_FLOOR_NUMBER,
                intent.getIntExtra("extra_floor", 0));

        String bId = intent.getStringExtra(IntentsKey.EXTRA_BUILDING_ID);
        buildingId = bId != null ? bId.trim() : "";

        String cId = intent.getStringExtra(IntentsKey.EXTRA_CONTRACT_ID);
        contractId = cId != null ? cId.trim() : "";

        String tId = intent.getStringExtra(IntentsKey.EXTRA_TENANT_ID);
        tenantId = tId != null ? tId.trim() : "";

        String tName = intent.getStringExtra(IntentsKey.EXTRA_TENANT_NAME);
        String tInfo = intent.getStringExtra(EXTRA_TENANT_INFO);
        if (!TextUtils.isEmpty(tName)) {
            tenantInfo = "Khách: " + tName.trim();
        } else if (!TextUtils.isEmpty(tInfo)) {
            tenantInfo = tInfo.trim();
        } else {
            tenantInfo = "";
        }

        month = intent.getIntExtra(EXTRA_MONTH, currentMonth);
        year = intent.getIntExtra(EXTRA_YEAR, currentYear);

        hasExplicitRoomRent = intent.hasExtra(IntentsKey.EXTRA_ROOM_PRICE)
                || intent.hasExtra("extra_room_rent");
        roomRent = hasExplicitRoomRent
                ? Math.max(0, intent.getDoubleExtra(IntentsKey.EXTRA_ROOM_PRICE,
                intent.getDoubleExtra("extra_room_rent", 0)))
                : 0;

        hasExplicitServiceFee = intent.hasExtra(EXTRA_SERVICE_FEE);
        serviceFee = hasExplicitServiceFee ? Math.max(0, intent.getDoubleExtra(EXTRA_SERVICE_FEE, 0)) : 0;

        oldElec = Math.max(0, intent.getDoubleExtra(EXTRA_OLD_ELEC, 0));
        hasExplicitElecPrice = intent.hasExtra(EXTRA_ELEC_PRICE);
        elecPrice = hasExplicitElecPrice ? Math.max(0, intent.getDoubleExtra(EXTRA_ELEC_PRICE, 0)) : 0;

        oldWater = Math.max(0, intent.getDoubleExtra(EXTRA_OLD_WATER, 0));
        hasExplicitWaterPrice = intent.hasExtra(EXTRA_WATER_PRICE);
        waterPrice = hasExplicitWaterPrice ? Math.max(0, intent.getDoubleExtra(EXTRA_WATER_PRICE, 0)) : 0;
    }

    private void loadBillingContextFromFirestore() {
        if (TextUtils.isEmpty(roomId)) {
            Toast.makeText(this, "Thiếu roomId để đồng bộ dữ liệu hóa đơn", Toast.LENGTH_SHORT).show();
            return;
        }

        final double[] invoiceRentHolder = {-1};
        final double[] invoiceServiceHolder = {-1};
        final double[] contractRentHolder = {-1};
        final double[] roomRentHolder = {-1};
        final double[] configRentHolder = {-1};
        final double[] configServiceHolder = {-1};
        final int[] pendingSteps = {3};

        Runnable trySyncAndRender = () -> {
            if (pendingSteps[0] > 0) return;

            if (invoiceRentHolder[0] > 0) {
                roomRent = invoiceRentHolder[0];
            } else if (contractRentHolder[0] > 0) {
                roomRent = contractRentHolder[0];
            } else if (roomRentHolder[0] > 0) {
                roomRent = roomRentHolder[0];
            } else if (configRentHolder[0] > 0) {
                roomRent = configRentHolder[0];
            } else if (!hasExplicitRoomRent) {
                roomRent = 0;
            }

            if (invoiceServiceHolder[0] >= 0) {
                serviceFee = invoiceServiceHolder[0];
            } else if (configServiceHolder[0] >= 0 && !hasExplicitServiceFee) {
                serviceFee = configServiceHolder[0];
            }

            isBillingContextLoaded = true;
            runOnUiThread(() -> {
                bindInitialInfo();
                recalculateAndRender();
                applyBillingCycleGate();
            });
        };

        // 1. Room + PriceConfig + Bundle dịch vụ + QR fallback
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
                            if (r.roomPrice > 0) roomRentHolder[0] = r.roomPrice;
                            if (!TextUtils.isEmpty(r.currentContractId) && TextUtils.isEmpty(contractId)) {
                                contractId = r.currentContractId;
                            }
                        }
                    }
                    pendingSteps[0]--;
                    trySyncAndRender.run();

                    if (!TextUtils.isEmpty(buildingId)) {
                        loadQrConfigWithFallback(buildingId);
                    }

                    fetchPriceConfigForBuilding(configRentHolder, () -> {
                        billingRepo.resolveRatesForRoom(buildingId, roomId,
                                new BillingFirestoreRepository.DataCallback<BillingFirestoreRepository.BillingRateBundle>() {
                                    @Override
                                    public void onSuccess(BillingFirestoreRepository.BillingRateBundle rates) {
                                        if (rates != null) {
                                            if (rates.electricityPrice > 0 && !hasExplicitElecPrice) {
                                                elecPrice = rates.electricityPrice;
                                            }
                                            if (rates.waterPrice > 0 && !hasExplicitWaterPrice) {
                                                waterPrice = rates.waterPrice;
                                            }
                                            if (rates.totalServiceFee >= 0) {
                                                configServiceHolder[0] = rates.totalServiceFee;
                                            }
                                        }
                                        pendingSteps[0]--;
                                        trySyncAndRender.run();
                                    }

                                    @Override
                                    public void onError(@NonNull Exception e) {
                                        pendingSteps[0]--;
                                        trySyncAndRender.run();
                                    }
                                });
                    });
                })
                .addOnFailureListener(e -> {
                    pendingSteps[0] -= 2;
                    trySyncAndRender.run();
                });

        // 2. Contract + Tenant
        tenantContractRepo.fetchContractsByRoom(roomId, new BillingFirestoreRepository.DataCallback<List<Contract>>() {
            @Override
            public void onSuccess(List<Contract> contracts) {
                if (contracts != null) {
                    for (Contract c : contracts) {
                        if (c == null) continue;
                        boolean matchContract = !TextUtils.isEmpty(contractId) && contractId.equals(c.contractId);
                        if ("ACTIVE".equalsIgnoreCase(c.status) || matchContract) {
                            if (TextUtils.isEmpty(contractId)) contractId = c.contractId;
                            if (TextUtils.isEmpty(tenantId)) tenantId = c.tenantId;
                            if (c.roomPrice > 0) contractRentHolder[0] = c.roomPrice;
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
                                    runOnUiThread(() -> tvSelectedTenantInfo.setText(tenantInfo));
                                    break;
                                }
                            }
                        }

                        @Override
                        public void onError(@NonNull Exception e) {
                        }
                    });
                }
                pendingSteps[0]--;
                trySyncAndRender.run();
            }

            @Override
            public void onError(@NonNull Exception e) {
                pendingSteps[0]--;
                trySyncAndRender.run();
            }
        });

        // 3. Invoice hiện tại (nếu có) + UtilityReading kỳ hiện tại / kỳ trước
        if (!TextUtils.isEmpty(invoiceId)) {
            db.collection(FirestoreCollections.INVOICES)
                    .document(invoiceId)
                    .get()
                    .addOnSuccessListener(invDoc -> {
                        if (invDoc != null && invDoc.exists()) {
                            Invoice inv = invDoc.toObject(Invoice.class);
                            if (inv != null) {
                                if (inv.roomAmount > 0) invoiceRentHolder[0] = inv.roomAmount;
                                invoiceServiceHolder[0] = Math.max(0, inv.serviceFee);
                            }
                        }
                        fetchPreviousReadingIfNeeded();
                    })
                    .addOnFailureListener(e -> fetchPreviousReadingIfNeeded());
        } else {
            fetchPreviousReadingIfNeeded();
        }
    }

    private void fetchPriceConfigForBuilding(double[] configRentHolder, Runnable onDone) {
        if (TextUtils.isEmpty(buildingId)) {
            onDone.run();
            return;
        }

        db.collection(FirestoreCollections.PRICE_CONFIGS)
                .whereEqualTo("buildingId", buildingId.trim())
                .limit(1)
                .get()
                .addOnSuccessListener(query -> {
                    if (query != null && !query.isEmpty()) {
                        PriceConfig cfg = query.getDocuments().get(0).toObject(PriceConfig.class);
                        if (cfg != null) {
                            if (cfg.electricityPrice > 0) elecPrice = cfg.electricityPrice;
                            if (cfg.waterPrice > 0) waterPrice = cfg.waterPrice;
                            if (cfg.defaultRoomPrice > 0 && configRentHolder != null) {
                                configRentHolder[0] = cfg.defaultRoomPrice;
                            }
                            if (!TextUtils.isEmpty(cfg.qrImageUrl)) {
                                applyQrConfig(cfg);
                            }
                        }
                    }
                    onDone.run();
                })
                .addOnFailureListener(e -> onDone.run());
    }

    private void loadQrConfigWithFallback(@NonNull String targetBuildingId) {
        if (settingsRepo == null) return;
        settingsRepo.getPriceConfig(targetBuildingId.trim(), new SettingsRepository.GetPriceConfigCallback() {
            @Override
            public void onSuccess(PriceConfig config) {
                if (config != null && !TextUtils.isEmpty(config.qrImageUrl)) {
                    applyQrConfig(config);
                    return;
                }
                // Tầng 2: fallback lấy QR từ cấu hình tòa đầu tiên nếu chủ trọ dùng 1 mã chung
                db.collection(FirestoreCollections.PRICE_CONFIGS)
                        .limit(1)
                        .get()
                        .addOnSuccessListener(snap -> {
                            if (snap != null && !snap.isEmpty()) {
                                PriceConfig fallback = snap.getDocuments().get(0).toObject(PriceConfig.class);
                                if (fallback != null && !TextUtils.isEmpty(fallback.qrImageUrl)) {
                                    applyQrConfig(fallback);
                                }
                            }
                        });
            }

            @Override
            public void onError(String message) {
                // Tầng 3: giữ rỗng để không chặn luồng chốt hóa đơn
            }
        });
    }

    private void applyQrConfig(@NonNull PriceConfig cfg) {
        if (!TextUtils.isEmpty(cfg.qrImageUrl)) {
            qrImageUrl = cfg.qrImageUrl.trim();
        }
        if (!TextUtils.isEmpty(cfg.bankName)) {
            bankName = cfg.bankName.trim();
        }
        if (!TextUtils.isEmpty(cfg.bankAccountNumber)) {
            bankAccountNumber = cfg.bankAccountNumber.trim();
        }
        if (!TextUtils.isEmpty(cfg.bankAccountHolder)) {
            bankAccountHolder = cfg.bankAccountHolder.trim();
        }
    }

    private void fetchPreviousReadingIfNeeded() {
        Intent intent = getIntent();
        boolean hasExplicitOldElec = intent != null && intent.hasExtra(EXTRA_OLD_ELEC);
        boolean hasExplicitOldWater = intent != null && intent.hasExtra(EXTRA_OLD_WATER);
        boolean hasExplicitNewElec = intent != null && intent.hasExtra(EXTRA_NEW_ELEC);
        boolean hasExplicitNewWater = intent != null && intent.hasExtra(EXTRA_NEW_WATER);

        final int targetPeriodKey = year * 100 + month;
        db.collection(FirestoreCollections.UTILITY_READINGS)
                .whereEqualTo("roomId", roomId)
                .get()
                .addOnSuccessListener(query -> {
                    int bestPrevPeriodKey = -1;
                    UtilityReading bestPrevReading = null;
                    UtilityReading currentPeriodReading = null;

                    for (QueryDocumentSnapshot doc : query) {
                        UtilityReading ur = doc.toObject(UtilityReading.class);
                        if (ur == null) continue;
                        int periodKey = ur.year * 100 + ur.month;
                        if (periodKey == targetPeriodKey) {
                            currentPeriodReading = ur;
                        } else if (periodKey < targetPeriodKey && periodKey > bestPrevPeriodKey) {
                            bestPrevPeriodKey = periodKey;
                            bestPrevReading = ur;
                        }
                    }

                    final UtilityReading finalPrev = bestPrevReading;
                    final UtilityReading finalCurrent = currentPeriodReading;
                    runOnUiThread(() -> {
                        if (finalPrev != null && !hasExplicitOldElec) {
                            oldElec = Math.max(0, finalPrev.newElectricIndex);
                            tvElectricOldReading.setText(nf.format(Math.round(oldElec)) + " kWh");
                        }
                        if (finalPrev != null && !hasExplicitOldWater) {
                            oldWater = Math.max(0, finalPrev.newWaterIndex);
                            tvWaterOldReading.setText(nf.format(Math.round(oldWater)) + " m³");
                        }

                        if (finalCurrent != null) {
                            if (!hasExplicitOldElec) {
                                oldElec = Math.max(0, finalCurrent.oldElectricIndex);
                                tvElectricOldReading.setText(nf.format(Math.round(oldElec)) + " kWh");
                            }
                            if (!hasExplicitOldWater) {
                                oldWater = Math.max(0, finalCurrent.oldWaterIndex);
                                tvWaterOldReading.setText(nf.format(Math.round(oldWater)) + " m³");
                            }
                            if (!hasExplicitNewElec) {
                                etElectricNewReading.setText(String.valueOf(Math.round(finalCurrent.newElectricIndex)));
                            }
                            if (!hasExplicitNewWater) {
                                etWaterNewReading.setText(String.valueOf(Math.round(finalCurrent.newWaterIndex)));
                            }
                        }
                        recalculateAndRender();
                    });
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

        tvBillingRoomStatusBadge.setText(hasSavedResult ? "Đã chốt hóa đơn" : "Chưa chốt hóa đơn");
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
        if (intent != null && intent.hasExtra(EXTRA_NEW_ELEC)) {
            double extraNewElec = Math.max(0, intent.getDoubleExtra(EXTRA_NEW_ELEC, oldElec));
            etElectricNewReading.setText(String.valueOf(Math.round(extraNewElec)));
        } else if (TextUtils.isEmpty(etElectricNewReading.getText().toString().trim())) {
            etElectricNewReading.setText(String.valueOf(Math.round(oldElec)));
        }

        if (intent != null && intent.hasExtra(EXTRA_NEW_WATER)) {
            double extraNewWater = Math.max(0, intent.getDoubleExtra(EXTRA_NEW_WATER, oldWater));
            etWaterNewReading.setText(String.valueOf(Math.round(extraNewWater)));
        } else if (TextUtils.isEmpty(etWaterNewReading.getText().toString().trim())) {
            etWaterNewReading.setText(String.valueOf(Math.round(oldWater)));
        }
    }

    private void setupListeners() {
        btnBackMeterScreen.setOnClickListener(v -> finishWithResult());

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

        btnAttachVietQr.setOnClickListener(v -> showVietQrPreviewDialog());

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

    private void showVietQrPreviewDialog() {
        if (TextUtils.isEmpty(qrImageUrl)) {
            includeVietQr = false;
            btnAttachVietQr.setText("Kèm mã VietQR");
            Toast.makeText(this,
                    "Chưa có mã VietQR trong cấu hình hệ thống (priceConfigs).",
                    Toast.LENGTH_LONG).show();
            return;
        }

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad, pad, pad);

        ImageView ivQr = new ImageView(this);
        ivQr.setAdjustViewBounds(true);
        container.addView(ivQr);

        if (!TextUtils.isEmpty(bankName) || !TextUtils.isEmpty(bankAccountNumber)) {
            TextView tvBank = new TextView(this);
            tvBank.setPadding(0, pad / 2, 0, 0);
            StringBuilder bankInfo = new StringBuilder();
            if (!TextUtils.isEmpty(bankName)) bankInfo.append(bankName);
            if (!TextUtils.isEmpty(bankAccountNumber)) {
                if (bankInfo.length() > 0) bankInfo.append(" - ");
                bankInfo.append(bankAccountNumber);
            }
            if (!TextUtils.isEmpty(bankAccountHolder)) {
                if (bankInfo.length() > 0) bankInfo.append("\n");
                bankInfo.append(bankAccountHolder);
            }
            tvBank.setText(bankInfo.toString());
            container.addView(tvBank);
        }

        new Thread(() -> {
            try (InputStream in = new URL(qrImageUrl).openStream()) {
                Bitmap bmp = BitmapFactory.decodeStream(in);
                if (bmp != null) {
                    runOnUiThread(() -> ivQr.setImageBitmap(bmp));
                }
            } catch (Exception ignored) {
                runOnUiThread(() -> Toast.makeText(this,
                        "Không tải được ảnh xem trước, vẫn có thể đính kèm link VietQR.",
                        Toast.LENGTH_SHORT).show());
            }
        }).start();

        new AlertDialog.Builder(this)
                .setTitle("Xác nhận mã VietQR")
                .setView(container)
                .setPositiveButton(includeVietQr ? "Giữ kèm QR" : "Đính kèm QR", (d, w) -> {
                    includeVietQr = true;
                    btnAttachVietQr.setText("Đã kèm VietQR ✓");
                    Toast.makeText(this, "Đã đính kèm mã VietQR cho hóa đơn", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Bỏ kèm", (d, w) -> {
                    includeVietQr = false;
                    btnAttachVietQr.setText("Kèm mã VietQR");
                    Toast.makeText(this, "Đã bỏ đính kèm VietQR", Toast.LENGTH_SHORT).show();
                })
                .show();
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
        tvBreakdownServiceFee.setText(formatVnd(serviceFee));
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
        if (!isBillingContextLoaded) {
            Toast.makeText(this, "Đang đồng bộ dữ liệu từ Firestore, vui lòng đợi...", Toast.LENGTH_SHORT).show();
            return;
        }
        if (roomRent <= 0 || elecPrice <= 0 || waterPrice <= 0) {
            Toast.makeText(this, "Thiếu dữ liệu giá đồng bộ (tiền phòng/điện/nước) từ Firestore", Toast.LENGTH_LONG).show();
            return;
        }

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
                serviceFee,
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

                        invoiceId = finalInvoiceId;
                        if (savedInv != null) {
                            if (savedInv.roomAmount > 0) roomRent = savedInv.roomAmount;
                            if (savedInv.serviceFee >= 0) serviceFee = savedInv.serviceFee;
                        }

                        double finalTotal = savedInv != null ? savedInv.totalAmount : totalAmount;
                        double finalElecAmt = savedInv != null ? savedInv.electricAmount : elecAmount;
                        double finalWaterAmt = savedInv != null ? savedInv.waterAmount : waterAmount;

                        hasSavedResult = true;
                        lastResultIntent = buildResultIntent(
                                finalInvoiceId, newElecVal, newWaterVal, finalElecAmt, finalWaterAmt, finalTotal);
                        tvBillingRoomStatusBadge.setText("Đã chốt hóa đơn");
                        recalculateAndRender();

                        Toast.makeText(MeterBillingActivity.this,
                                "Đã lưu hóa đơn " + finalInvoiceId + ". Bạn có thể bấm Chia sẻ ngay.",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(@NonNull Exception e) {
                        DialogUtils.dismissLoadingDialog();
                        Toast.makeText(MeterBillingActivity.this,
                                "Lỗi lưu hóa đơn lên Firestore: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }
        );
    }

    private Intent buildResultIntent(@NonNull String finalInvoiceId,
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
        resultIntent.putExtra("extra_qr_image_url", qrImageUrl);
        return resultIntent;
    }

    private void finishWithResult() {
        if (hasSavedResult && lastResultIntent != null) {
            setResult(RESULT_OK, lastResultIntent);
        }
        finish();
    }

    private String buildInvoiceSummaryText() {
        String cycleStr = String.format(Locale.getDefault(), "%02d/%d", month, year);
        StringBuilder sb = new StringBuilder();
        sb.append("HÓA ĐƠN PHÒNG ").append(roomName).append(" - KỲ ").append(cycleStr).append("\n")
                .append("- Tiền phòng: ").append(formatVnd(roomRent)).append("\n")
                .append("- Điện (").append(nf.format(Math.round(lastElecUsed))).append(" kWh): ").append(formatVnd(lastElecAmount)).append("\n")
                .append("- Nước (").append(nf.format(Math.round(lastWaterUsed))).append(" m³): ").append(formatVnd(lastWaterAmount)).append("\n")
                .append("- Dịch vụ: ").append(formatVnd(serviceFee)).append("\n")
                .append("TỔNG CỘNG: ").append(formatVnd(lastGrandTotal));
        if (includeVietQr) {
            if (!TextUtils.isEmpty(bankName) || !TextUtils.isEmpty(bankAccountNumber)) {
                sb.append("\nSố tài khoản thụ hưởng: ");
                if (!TextUtils.isEmpty(bankName)) sb.append(bankName);
                if (!TextUtils.isEmpty(bankAccountNumber)) {
                    if (!TextUtils.isEmpty(bankName)) sb.append(" - ");
                    sb.append(bankAccountNumber);
                }
                if (!TextUtils.isEmpty(bankAccountHolder)) {
                    sb.append(" (").append(bankAccountHolder).append(")");
                }
            }
            if (!TextUtils.isEmpty(qrImageUrl)) {
                sb.append("\nMã VietQR: ").append(qrImageUrl);
            } else {
                sb.append("\n(Đã kèm mã VietQR)");
            }
        }
        return sb.toString();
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
            tvBillingRoomStatusBadge.setText(hasSavedResult ? "Đã chốt hóa đơn" : "Mở chốt từ ngày " + METER_OPEN_DAY);
            if (!isMeterWindowOpen) {
                Toast.makeText(this,
                        "Chưa đến ngày chốt điện nước (mở từ ngày " + METER_OPEN_DAY + " hàng tháng)",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }
}