package com.example.btlptudd_nhm11;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.BillingFirestoreRepository;
import com.example.btlptudd_nhm11.core.firebase.MaintenanceRepository;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.models.Building;
import com.example.btlptudd_nhm11.core.models.Invoice;
import com.example.btlptudd_nhm11.core.models.Maintenance;
import com.example.btlptudd_nhm11.core.models.Contract;
import com.example.btlptudd_nhm11.core.models.Payment;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.models.UtilityReading;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.ui.maintenance.MaintenanceHistoryFragment;
import com.example.btlptudd_nhm11.ui.maintenance.MaintenanceReportFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.Timestamp;

import java.util.Calendar;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public class InvoiceMainActivity extends AppCompatActivity {

    public static final String EXTRA_ROLE = "extra_role";
    public static final String EXTRA_TARGET_TAB = "target_tab";
    public static final String REQUEST_KEY_MAINTENANCE = "request_maintenance_update";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_STAFF = "STAFF";

    private String currentRole = ROLE_ADMIN;
    @Nullable
    private String selectedBuildingId = null; // Để null nghĩa là đang chọn tất cả các tòa

    private boolean filterUnpaid = false;
    private boolean filterPaid = false;

    // Phần đầu trang và banner tổng quan
    private FrameLayout headerCommonContainer;
    private TextView tvShortcutPaymentHistoryTop;
    private MaterialButton btnSelectBuildingCycle;
    private TextView tvDashboardTitle;
    private TextView tvDashboardSubtitle;

    // Chỉ số KPI cho Admin và Nhân viên
    private LinearLayout layoutKpiAdminOverview;
    private TextView tvKpiExpectedAmount;
    private TextView tvKpiRecordedRooms;
    private TextView tvKpiPendingIssues;

    private LinearLayout layoutKpiStaffOperations;
    private TextView tvStatUncollectedAmount;
    private TextView tvStatUncollectedSub;
    private TextView tvStatCollectedAmount;
    private TextView tvStatCollectedSub;
    private TextView tvStatUnrecordedRooms;
    private TextView tvStatUnrecordedSub;

    // Khu vực ghi chỉ số điện nước
    private LinearLayout layoutMeterSection;
    private TextView tvPendingMeterBadge;
    private RecyclerView rvPendingMeterRooms;

    // Khu vực hóa đơn và bộ lọc
    private LinearLayout layoutInvoiceListSection;
    private TextView tvSectionInvoiceTitle;
    private TextView tvRecordedBadge;
    private Chip chipFilterCycle;
    private Chip chipFilterBuilding;
    private Chip chipFilterUnpaid;
    private Chip chipFilterPaid;
    private RecyclerView rvInvoices;
    private MaterialCardView cardPreviewUnpaidRoom;
    private MaterialButton btnPreviewConfirmPayment;

    // Khu vực thu chi, công nợ và lịch sử thanh toán
    private LinearLayout layoutCollectionDebt;
    private TextView tvCollectionRate;
    private MaterialCardView cardCollectedActual;
    private TextView tvCollectedAmount;
    private TextView tvCollectedNote;
    private MaterialCardView cardOutstandingDebt;
    private TextView tvDebtAmount;
    private TextView tvDebtNote;
    private LinearLayout btnOpenPaymentHistory;
    private RecyclerView rvRecentPayments;

    // Khu vực bảo trì và sửa chữa
    private LinearLayout layoutMaintenanceSection;
    private TextView tvMaintenanceCountBadge;
    private MaterialButton btnAddMaintenanceSv3;
    private LinearLayout btnOpenMaintenanceHistory;
    private TextView tvMaintenanceTotalAmount;
    @Nullable
    private TextView tvMaintenanceExpenseCount;
    private RecyclerView rvMaintenanceExpenses;

    // Thanh điều hướng dưới cùng
    private BottomNavigationView bottomNavInvoice;
    @Nullable
    private View fragmentOverlayContainer;

    // Trình khởi chạy kết quả Activity
    private ActivityResultLauncher<Intent> meterBillingLauncher;

    // Đối tượng Firebase và Repository
    private final FirebaseFirestore db = FirebaseHelper.getFirestore();
    private final BillingFirestoreRepository billingRepo = new BillingFirestoreRepository();
    private final MaintenanceRepository maintenanceRepository = new MaintenanceRepository();

    // Dữ liệu nguồn đồng bộ trực tiếp từ Firestore
    private final List<Building> allBuildings = new ArrayList<>();
    private final List<Room> allRooms = new ArrayList<>();
    private final List<UtilityReading> allReadings = new ArrayList<>();
    private final List<Invoice> allInvoices = new ArrayList<>();
    private final List<Payment> allPayments = new ArrayList<>();
    private final List<Contract> allContracts = new ArrayList<>();
    private final List<Maintenance> allMaintenances = new ArrayList<>();

    private final Map<String, Building> buildingMap = new HashMap<>();
    private final Map<String, Room> roomMap = new HashMap<>();
    private final Map<String, UtilityReading> readingByRoomMap = new HashMap<>();

    private final InvoiceDataHelper dataHelper = new InvoiceDataHelper();

    // Các Adapter hiển thị danh sách
    private PendingMeterAdapter meterAdapter;
    private InvoiceRoomAdapter invoiceAdapter;
    private RecentPaymentAdapter recentPaymentAdapter;
    private MaintenanceExpenseAdapter maintenanceAdapter;

    private final NumberFormat currencyFormat = NumberFormat.getInstance(Locale.GERMANY);
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invoice_main);

        if (getIntent() != null) {
            if (getIntent().hasExtra(IntentsKey.EXTRA_IS_ADMIN)) {
                boolean adminFlag = getIntent().getBooleanExtra(IntentsKey.EXTRA_IS_ADMIN, true);
                currentRole = adminFlag ? ROLE_ADMIN : ROLE_STAFF;
            } else if (getIntent().hasExtra(IntentsKey.EXTRA_USER_ROLE)) {
                String roleKeyExtra = getIntent().getStringExtra(IntentsKey.EXTRA_USER_ROLE);
                if ("EMP".equalsIgnoreCase(roleKeyExtra) || ROLE_STAFF.equalsIgnoreCase(roleKeyExtra)) {
                    currentRole = ROLE_STAFF;
                } else if (ROLE_ADMIN.equalsIgnoreCase(roleKeyExtra)) {
                    currentRole = ROLE_ADMIN;
                }
            } else if (getIntent().hasExtra(EXTRA_ROLE)) {
                String roleExtra = getIntent().getStringExtra(EXTRA_ROLE);
                if (ROLE_STAFF.equalsIgnoreCase(roleExtra) || "EMP".equalsIgnoreCase(roleExtra)) {
                    currentRole = ROLE_STAFF;
                }
            }
        }

        registerLaunchers();
        initViews();
        setupFragmentNavigation();
        setupRecyclerViews();
        setupListeners();
        applyRoleVisibility();
        resetFiltersToDefault();
        loadDataFromFirestore();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAllSections();
        dataHelper.syncAllFromFirestore();
    }

    private void registerLaunchers() {
        meterBillingLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        dataHelper.syncAllFromFirestore();
                        showFeedback("Đã cập nhật dữ liệu từ hệ thống");
                    }
                }
        );
    }

    private void setupFragmentNavigation() {
        FragmentManager fm = getSupportFragmentManager();

        fm.setFragmentResultListener(REQUEST_KEY_MAINTENANCE, this, (requestKey, bundle) -> {
            dataHelper.syncAllFromFirestore();
            String msg = bundle.getString("message");
            if (!TextUtils.isEmpty(msg)) {
                showFeedback(msg);
            }
        });

        fm.addOnBackStackChangedListener(() -> {
            boolean hasFragment = fm.getBackStackEntryCount() > 0;
            if (fragmentOverlayContainer != null) {
                fragmentOverlayContainer.setVisibility(hasFragment ? View.VISIBLE : View.GONE);
            }
            if (!hasFragment) {
                dataHelper.syncAllFromFirestore();
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (fm.getBackStackEntryCount() > 0) {
                    fm.popBackStack();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }


    private void openMaintenanceFragment(@NonNull Fragment fragment, @Nullable Bundle args) {
        Bundle finalArgs = new Bundle();
        // Giữ lại arguments được tạo từ newInstance()
        Bundle existingArgs = fragment.getArguments();
        if (existingArgs != null) {
            finalArgs.putAll(existingArgs);
        }
        // Bổ sung arguments truyền từ bên ngoài
        if (args != null) {
            finalArgs.putAll(args);
        }
        boolean isAdmin = ROLE_ADMIN.equalsIgnoreCase(currentRole);
        finalArgs.putBoolean(IntentsKey.EXTRA_IS_ADMIN, isAdmin);
        finalArgs.putString(
                IntentsKey.EXTRA_USER_ROLE,
                isAdmin ? "ADMIN" : "EMP"
        );

        if (!TextUtils.isEmpty(selectedBuildingId)
                && !finalArgs.containsKey(IntentsKey.EXTRA_BUILDING_ID)) {
            finalArgs.putString(
                    IntentsKey.EXTRA_BUILDING_ID,
                    selectedBuildingId
            );
        }

        fragment.setArguments(finalArgs);
        int containerId = resolveFragmentContainerId();
        if (fragmentOverlayContainer != null) {
            fragmentOverlayContainer.setVisibility(View.VISIBLE);
        }
        getSupportFragmentManager()
                .beginTransaction()
                .replace(containerId, fragment)
                .addToBackStack(fragment.getClass().getSimpleName())
                .commit();
    }

    private int resolveFragmentContainerId() {
        if (fragmentOverlayContainer != null && fragmentOverlayContainer.getId() != View.NO_ID) {
            return fragmentOverlayContainer.getId();
        }
        ViewGroup root = findViewById(android.R.id.content);
        androidx.fragment.app.FragmentContainerView containerView =
                new androidx.fragment.app.FragmentContainerView(this);
        int generatedId = View.generateViewId();
        containerView.setId(generatedId);
        containerView.setBackgroundColor(Color.WHITE);
        containerView.setClickable(true);
        containerView.setFocusable(true);
        containerView.setElevation(16f * getResources().getDisplayMetrics().density);
        root.addView(containerView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        fragmentOverlayContainer = containerView;
        return generatedId;
    }

    private void resetFiltersToDefault() {
        selectedBuildingId = null;
        filterUnpaid = false;
        filterPaid = false;
        if (chipFilterUnpaid != null) {
            chipFilterUnpaid.setChecked(false);
        }
        if (chipFilterPaid != null) {
            chipFilterPaid.setChecked(false);
        }
    }

    private void loadDataFromFirestore() {
        refreshAllSections();
        dataHelper.syncAllFromFirestore();
    }

    private void confirmInvoicePayment(Invoice invoice, String paymentMethod, String note, String roomLabel) {
        if (invoice == null) return;
        dataHelper.recordPaymentToFirestore(invoice, paymentMethod, note, roomLabel);
    }

    private void deleteMaintenanceItem(Maintenance item) {
        if (item == null) return;
        dataHelper.deleteMaintenanceFromFirestore(item);
    }

    private class InvoiceDataHelper {
        private final AtomicInteger syncVersion = new AtomicInteger(0);

        void syncAllFromFirestore() {
            int gen = syncVersion.incrementAndGet();

            SessionManager sessionManager =
                    new SessionManager(InvoiceMainActivity.this);
            boolean isAdmin = sessionManager.isAdmin();
            String currentUserId = sessionManager.getCurrentUserId();
            if (TextUtils.isEmpty(currentUserId)) {
                currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                        ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                        : "";
            }

            if (TextUtils.isEmpty(currentUserId)) {
                clearAllData();
                refreshAllSections();
                return;
            }

            Query buildingQuery = isAdmin
                    ? db.collection(FirestoreCollections.BUILDINGS).whereEqualTo("createdBy", currentUserId)
                    : db.collection(FirestoreCollections.BUILDINGS).whereArrayContains("employeeIds", currentUserId);

            buildingQuery.get().addOnSuccessListener(query -> {
                if (gen != syncVersion.get()) return;

                allBuildings.clear();
                buildingMap.clear();
                List<String> userBuildingIds = new ArrayList<>();

                for (DocumentSnapshot doc : query.getDocuments()) {
                    Building b = doc.toObject(Building.class);
                    if (b == null) continue;
                    if (TextUtils.isEmpty(b.buildingId)) {
                        b.buildingId = doc.getId();
                    }
                    allBuildings.add(b);
                    buildingMap.put(b.buildingId.trim(), b);
                    userBuildingIds.add(b.buildingId.trim());
                }

                if (!TextUtils.isEmpty(selectedBuildingId) && !buildingMap.containsKey(selectedBuildingId.trim())) {
                    selectedBuildingId = null;
                }

                if (userBuildingIds.isEmpty()) {
                    clearAllData();
                    refreshAllSections();
                    return;
                }

                fetchDependentDataForBuildings(userBuildingIds, gen);
            }).addOnFailureListener(e -> {
                if (gen != syncVersion.get()) return;
                clearAllData();
                refreshAllSections();
            });
        }

        private void clearAllData() {
            allBuildings.clear();
            buildingMap.clear();
            allRooms.clear();
            roomMap.clear();
            allContracts.clear(); // <-- THÊM
            allReadings.clear();
            allInvoices.clear();
            allPayments.clear();
            allMaintenances.clear();
        }

        private void fetchDependentDataForBuildings(List<String> userBuildingIds, int gen) {
            allRooms.clear();
            roomMap.clear();
            allContracts.clear(); // <-- THÊM
            allReadings.clear();
            allInvoices.clear();
            allPayments.clear();
            allMaintenances.clear();

            List<List<String>> chunks = partitionList(userBuildingIds, 10);
            int totalChunks = chunks.size();

            AtomicInteger roomsDone = new AtomicInteger(0);
            for (List<String> chunk : chunks) {
                db.collection(FirestoreCollections.ROOMS)
                        .whereIn("buildingId", chunk)
                        .get()
                        .addOnSuccessListener(query -> {
                            if (gen != syncVersion.get()) return;
                            for (DocumentSnapshot doc : query.getDocuments()) {
                                Room r = doc.toObject(Room.class);
                                if (r == null) continue;
                                if (TextUtils.isEmpty(r.roomId)) {
                                    r.roomId = doc.getId();
                                }
                                synchronized (allRooms) {
                                    allRooms.add(r);
                                    roomMap.put(r.roomId.trim(), r);
                                }
                            }
                            if (roomsDone.incrementAndGet() == totalChunks) {
                                refreshAllSections();
                            }
                        })
                        .addOnFailureListener(e -> {
                            if (gen != syncVersion.get()) return;
                            if (roomsDone.incrementAndGet() == totalChunks) {
                                refreshAllSections();
                            }
                        });
            }

            // <-- THÊM: kéo hợp đồng để biết phòng đang thuê hoặc vừa trả trong kỳ
            AtomicInteger contractsDone = new AtomicInteger(0);
            for (List<String> chunk : chunks) {
                db.collection(FirestoreCollections.CONTRACTS)
                        .whereIn("buildingId", chunk)
                        .get()
                        .addOnSuccessListener(query -> {
                            if (gen != syncVersion.get()) return;
                            for (DocumentSnapshot doc : query.getDocuments()) {
                                Contract c = doc.toObject(Contract.class);
                                if (c == null) continue;
                                synchronized (allContracts) {
                                    allContracts.add(c);
                                }
                            }
                            if (contractsDone.incrementAndGet() == totalChunks) {
                                refreshAllSections();
                            }
                        })
                        .addOnFailureListener(e -> {
                            if (gen != syncVersion.get()) return;
                            if (contractsDone.incrementAndGet() == totalChunks) {
                                refreshAllSections();
                            }
                        });
            }

            AtomicInteger readingsDone = new AtomicInteger(0);
            for (List<String> chunk : chunks) {
                db.collection(FirestoreCollections.UTILITY_READINGS)
                        .whereIn("buildingId", chunk)
                        .get()
                        .addOnSuccessListener(query -> {
                            if (gen != syncVersion.get()) return;
                            for (DocumentSnapshot doc : query.getDocuments()) {
                                UtilityReading ur = doc.toObject(UtilityReading.class);
                                if (ur == null) continue;
                                if (TextUtils.isEmpty(ur.readingId)) {
                                    ur.readingId = doc.getId();
                                }
                                synchronized (allReadings) {
                                    allReadings.add(ur);
                                }
                            }
                            if (readingsDone.incrementAndGet() == totalChunks) {
                                refreshAllSections();
                            }
                        })
                        .addOnFailureListener(e -> {
                            if (gen != syncVersion.get()) return;
                            if (readingsDone.incrementAndGet() == totalChunks) {
                                refreshAllSections();
                            }
                        });
            }

            AtomicInteger invoicesDone = new AtomicInteger(0);
            for (List<String> chunk : chunks) {
                db.collection(FirestoreCollections.INVOICES)
                        .whereIn("buildingId", chunk)
                        .get()
                        .addOnSuccessListener(query -> {
                            if (gen != syncVersion.get()) return;
                            for (DocumentSnapshot doc : query.getDocuments()) {
                                Invoice inv = doc.toObject(Invoice.class);
                                if (inv == null) continue;
                                if (TextUtils.isEmpty(inv.invoiceId)) {
                                    inv.invoiceId = doc.getId();
                                }
                                synchronized (allInvoices) {
                                    allInvoices.add(inv);
                                }
                            }
                            if (invoicesDone.incrementAndGet() == totalChunks) {
                                fetchPaymentsForInvoices(gen);
                                refreshAllSections();
                            }
                        })
                        .addOnFailureListener(e -> {
                            if (gen != syncVersion.get()) return;
                            if (invoicesDone.incrementAndGet() == totalChunks) {
                                refreshAllSections();
                            }
                        });
            }

            AtomicInteger maintenanceDone = new AtomicInteger(0);
            for (List<String> chunk : chunks) {
                db.collection("maintenance")
                        .whereIn("buildingId", chunk)
                        .get()
                        .addOnSuccessListener(query -> {
                            if (gen != syncVersion.get()) return;
                            for (DocumentSnapshot doc : query.getDocuments()) {
                                Maintenance m = doc.toObject(Maintenance.class);
                                if (m == null) continue;
                                if (TextUtils.isEmpty(m.maintenanceId)) {
                                    m.maintenanceId = doc.getId();
                                }
                                synchronized (allMaintenances) {
                                    allMaintenances.add(m);
                                }
                            }
                            if (maintenanceDone.incrementAndGet() == totalChunks) {
                                refreshAllSections();
                            }
                        })
                        .addOnFailureListener(e -> {
                            if (gen != syncVersion.get()) return;
                            if (maintenanceDone.incrementAndGet() == totalChunks) {
                                refreshAllSections();
                            }
                        });
            }
        }

        private void fetchPaymentsForInvoices(int gen) {
            Set<String> validInvoiceIds = new HashSet<>();
            synchronized (allInvoices) {
                for (Invoice inv : allInvoices) {
                    if (inv != null && !TextUtils.isEmpty(inv.invoiceId)) {
                        validInvoiceIds.add(inv.invoiceId.trim());
                    }
                }
            }

            if (validInvoiceIds.isEmpty()) {
                allPayments.clear();
                refreshAllSections();
                return;
            }

            db.collection(FirestoreCollections.PAYMENTS)
                    .get()
                    .addOnSuccessListener(query -> {
                        if (gen != syncVersion.get()) return;
                        allPayments.clear();
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            Payment p = doc.toObject(Payment.class);
                            if (p == null) continue;
                            if (TextUtils.isEmpty(p.paymentId)) {
                                p.paymentId = doc.getId();
                            }
                            if (!TextUtils.isEmpty(p.invoiceId) && validInvoiceIds.contains(p.invoiceId.trim())) {
                                allPayments.add(p);
                            }
                        }
                        refreshAllSections();
                    })
                    .addOnFailureListener(e -> {
                        if (gen != syncVersion.get()) return;
                        refreshAllSections();
                    });
        }

        private <T> List<List<T>> partitionList(List<T> list, int size) {
            List<List<T>> partitions = new ArrayList<>();
            for (int i = 0; i < list.size(); i += size) {
                partitions.add(list.subList(i, Math.min(i + size, list.size())));
            }
            return partitions;
        }

        void recordPaymentToFirestore(Invoice invoice, String paymentMethod, String note, String roomLabel) {
            String finalNote = !TextUtils.isEmpty(note) ? note.trim() : roomLabel;
            String receivedBy = ROLE_ADMIN.equalsIgnoreCase(currentRole) ? "ADMIN" : "STAFF";

            billingRepo.confirmPayment(invoice, paymentMethod, receivedBy, finalNote,
                    new BillingFirestoreRepository.DataCallback<Payment>() {
                        @Override
                        public void onSuccess(Payment result) {
                            syncAllFromFirestore();
                        }

                        @Override
                        public void onError(@NonNull Exception e) {
                            showFeedback("Lỗi ghi nhận thanh toán: " + e.getMessage());
                        }
                    });
        }

        void deleteMaintenanceFromFirestore(Maintenance item) {
            if (TextUtils.isEmpty(item.maintenanceId)) {
                syncAllFromFirestore();
                return;
            }
            maintenanceRepository.deleteMaintenance(item.maintenanceId, new MaintenanceRepository.OnActionCompleteListener() {
                @Override
                public void onSuccess() {
                    syncAllFromFirestore();
                    showFeedback("Đã xóa phiếu bảo trì");
                }

                @Override
                public void onFailure(Exception e) {
                    showFeedback("Lỗi xóa phiếu bảo trì: " + (e != null ? e.getMessage() : ""));
                }
            });
        }
    }

    private void initViews() {
        headerCommonContainer = findViewById(R.id.headerCommonContainer);
        tvShortcutPaymentHistoryTop = findViewById(R.id.tvShortcutPaymentHistoryTop);
        btnSelectBuildingCycle = findViewById(R.id.btnSelectBuildingCycle);
        tvDashboardTitle = findViewById(R.id.tvDashboardTitle);
        tvDashboardSubtitle = findViewById(R.id.tvDashboardSubtitle);

        layoutKpiAdminOverview = findViewById(R.id.layoutKpiAdminOverview);
        tvKpiExpectedAmount = findViewById(R.id.tvKpiExpectedAmount);
        tvKpiRecordedRooms = findViewById(R.id.tvKpiRecordedRooms);
        tvKpiPendingIssues = findViewById(R.id.tvKpiPendingIssues);

        layoutKpiStaffOperations = findViewById(R.id.layoutKpiStaffOperations);
        tvStatUncollectedAmount = findViewById(R.id.tvStatUncollectedAmount);
        tvStatUncollectedSub = findViewById(R.id.tvStatUncollectedSub);
        tvStatCollectedAmount = findViewById(R.id.tvStatCollectedAmount);
        tvStatCollectedSub = findViewById(R.id.tvStatCollectedSub);
        tvStatUnrecordedRooms = findViewById(R.id.tvStatUnrecordedRooms);
        tvStatUnrecordedSub = findViewById(R.id.tvStatUnrecordedSub);

        layoutMeterSection = findViewById(R.id.layoutMeterSection);
        tvPendingMeterBadge = findViewById(R.id.tvPendingMeterBadge);
        rvPendingMeterRooms = findViewById(R.id.rvPendingMeterRooms);

        layoutInvoiceListSection = findViewById(R.id.layoutInvoiceListSection);
        tvSectionInvoiceTitle = findViewById(R.id.tvSectionInvoiceTitle);
        tvRecordedBadge = findViewById(R.id.tvRecordedBadge);
        chipFilterCycle = findViewById(R.id.chipFilterCycle);
        chipFilterBuilding = findViewById(R.id.chipFilterBuilding);
        chipFilterUnpaid = findViewById(R.id.chipFilterUnpaid);
        chipFilterPaid = findViewById(R.id.chipFilterPaid);
        rvInvoices = findViewById(R.id.rvInvoices);
        cardPreviewUnpaidRoom = findViewById(R.id.cardPreviewUnpaidRoom);
        btnPreviewConfirmPayment = findViewById(R.id.btnPreviewConfirmPayment);

        layoutCollectionDebt = findViewById(R.id.layoutCollectionDebt);
        tvCollectionRate = findViewById(R.id.tvCollectionRate);
        cardCollectedActual = findViewById(R.id.cardCollectedActual);
        tvCollectedAmount = findViewById(R.id.tvCollectedAmount);
        tvCollectedNote = findViewById(R.id.tvCollectedNote);
        cardOutstandingDebt = findViewById(R.id.cardOutstandingDebt);
        tvDebtAmount = findViewById(R.id.tvDebtAmount);
        tvDebtNote = findViewById(R.id.tvDebtNote);
        btnOpenPaymentHistory = findViewById(R.id.btnOpenPaymentHistory);
        rvRecentPayments = findViewById(R.id.rvRecentPayments);

        layoutMaintenanceSection = findViewById(R.id.layoutMaintenanceSection);
        tvMaintenanceCountBadge = findViewById(R.id.tvMaintenanceCountBadge);
        btnAddMaintenanceSv3 = findViewById(R.id.btnAddMaintenanceSv3);
        btnOpenMaintenanceHistory = findViewById(R.id.btnOpenMaintenanceHistory);
        tvMaintenanceTotalAmount = findViewById(R.id.tvMaintenanceTotalAmount);
        tvMaintenanceExpenseCount = findViewById(R.id.tvMaintenanceExpenseCount);
        rvMaintenanceExpenses = findViewById(R.id.rvMaintenanceExpenses);

        bottomNavInvoice = findViewById(R.id.bottomNavInvoice);
        fragmentOverlayContainer = null;

        if (chipFilterCycle != null) {
            chipFilterCycle.setVisibility(View.GONE);
        }
    }

    private void setupRecyclerViews() {
        rvPendingMeterRooms.setLayoutManager(new LinearLayoutManager(this));
        meterAdapter = new PendingMeterAdapter(this::openMeterBillingScreen);
        rvPendingMeterRooms.setAdapter(meterAdapter);

        rvInvoices.setLayoutManager(new LinearLayoutManager(this));
        invoiceAdapter = new InvoiceRoomAdapter(new InvoiceRoomAdapter.OnInvoiceActionListener() {
            @Override
            public void onViewDetail(Invoice invoice) {
                boolean isPaid = invoice != null && "PAID".equalsIgnoreCase(invoice.status);
                if (isPaid) {
                    openInvoiceDetailDialog(invoice);
                } else {
                    openMeterBillingScreenForInvoice(invoice);
                }
            }

            @Override
            public void onConfirmPayment(Invoice invoice) {
                openConfirmPaymentDialog(invoice);
            }
        });
        rvInvoices.setAdapter(invoiceAdapter);

        rvRecentPayments.setLayoutManager(new LinearLayoutManager(this));
        recentPaymentAdapter = new RecentPaymentAdapter();
        rvRecentPayments.setAdapter(recentPaymentAdapter);

        rvMaintenanceExpenses.setLayoutManager(new LinearLayoutManager(this));
        maintenanceAdapter = new MaintenanceExpenseAdapter(new MaintenanceExpenseAdapter.OnMaintenanceActionListener() {
            @Override
            public void onEdit(Maintenance item) {
                openMaintenanceReportScreen(item);
            }

            @Override
            public void onDelete(Maintenance item) {
                confirmDeleteMaintenance(item);
            }
        });
        rvMaintenanceExpenses.setAdapter(maintenanceAdapter);
    }

    private void setupListeners() {
        View.OnClickListener openPaymentHistoryListener = v -> scrollToPaymentHistory();
        tvShortcutPaymentHistoryTop.setOnClickListener(openPaymentHistoryListener);
        btnOpenPaymentHistory.setOnClickListener(openPaymentHistoryListener);

        btnSelectBuildingCycle.setOnClickListener(v -> openBuildingPickerDialog());
        chipFilterBuilding.setOnClickListener(v -> openBuildingPickerDialog());

        chipFilterUnpaid.setOnCheckedChangeListener((buttonView, isChecked) -> {
            filterUnpaid = isChecked;
            if (isChecked && filterPaid) {
                filterPaid = false;
                chipFilterPaid.setChecked(false);
            }
            refreshInvoicesSection();
        });

        chipFilterPaid.setOnCheckedChangeListener((buttonView, isChecked) -> {
            filterPaid = isChecked;
            if (isChecked && filterUnpaid) {
                filterUnpaid = false;
                chipFilterUnpaid.setChecked(false);
            }
            refreshInvoicesSection();
        });

        btnPreviewConfirmPayment.setOnClickListener(v -> {
            for (Invoice inv : allInvoices) {
                if (!matchesBuilding(inv.buildingId, inv.roomId)) continue;
                if (!"PAID".equalsIgnoreCase(inv.status)) {
                    openConfirmPaymentDialog(inv);
                    return;
                }
            }
            showFeedback("Không có hóa đơn chờ thanh toán");
        });

        cardCollectedActual.setOnClickListener(v -> {
            chipFilterPaid.setChecked(true);
            rvInvoices.requestFocus();
        });

        cardOutstandingDebt.setOnClickListener(v -> {
            chipFilterUnpaid.setChecked(true);
            rvInvoices.requestFocus();
        });

        btnOpenMaintenanceHistory.setOnClickListener(v -> openMaintenanceHistoryScreen());

        btnAddMaintenanceSv3.setOnClickListener(v -> openMaintenanceReportScreen(null));

        setupBottomNavListener();
    }

    @Nullable
    private String resolveTargetBuildingId(@Nullable Maintenance editingItem) {
        if (editingItem != null && !TextUtils.isEmpty(editingItem.buildingId)) {
            return editingItem.buildingId.trim();
        }
        if (editingItem != null && !TextUtils.isEmpty(editingItem.roomId)) {
            Room room = roomMap.get(editingItem.roomId.trim());
            if (room != null && !TextUtils.isEmpty(room.buildingId)) {
                return room.buildingId.trim();
            }
        }
        if (!TextUtils.isEmpty(selectedBuildingId)) {
            return selectedBuildingId.trim();
        }
        for (Building b : allBuildings) {
            if (b != null && !TextUtils.isEmpty(b.buildingId)) {
                return b.buildingId.trim();
            }
        }
        return null;
    }

    private void openMaintenanceHistoryScreen() {
        String targetBuildingId = resolveTargetBuildingId(null);
        if (TextUtils.isEmpty(targetBuildingId)) {
            showFeedback("Chưa có tòa nhà để xem lịch sử bảo trì");
            return;
        }
        Building b = buildingMap.get(targetBuildingId);
        String bName = (b != null && !TextUtils.isEmpty(b.buildingName)) ? b.buildingName.trim() : null;
        openMaintenanceFragment(MaintenanceHistoryFragment.newInstance(targetBuildingId, bName), null);
    }

    private void openMaintenanceReportScreen(@Nullable Maintenance editingItem) {
        String targetBuildingId = resolveTargetBuildingId(editingItem);
        if (TextUtils.isEmpty(targetBuildingId)) {
            showFeedback("Chưa có tòa nhà để lập phiếu bảo trì");
            return;
        }
        Building b = buildingMap.get(targetBuildingId);
        String bName = (b != null && !TextUtils.isEmpty(b.buildingName)) ? b.buildingName.trim() : null;
        if (editingItem != null && !TextUtils.isEmpty(editingItem.maintenanceId)) {
            openMaintenanceFragment(
                    MaintenanceReportFragment.newInstance(targetBuildingId, bName, editingItem.maintenanceId),
                    null
            );
        } else {
            openMaintenanceFragment(MaintenanceReportFragment.newInstance(targetBuildingId, bName), null);
        }
    }

    private void confirmDeleteMaintenance(Maintenance item) {
        if (item == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Xóa phiếu bảo trì")
                .setMessage("Bạn có chắc muốn xóa \"" + safeText(item.title) + "\"?")
                .setPositiveButton("Xóa", (dialog, which) -> deleteMaintenanceItem(item))
                .setNegativeButton("Hủy", null)
                .show();
    }
    private void setupBottomNavListener() {
        if (bottomNavInvoice == null) return;
        bottomNavInvoice.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_invoices) {
                return true;
            }

            boolean isAdmin = ROLE_ADMIN.equalsIgnoreCase(currentRole);
            Intent intent = new Intent(InvoiceMainActivity.this, MainActivity.class);
            intent.putExtra(IntentsKey.EXTRA_IS_ADMIN, isAdmin);
            intent.putExtra(IntentsKey.EXTRA_USER_ROLE, isAdmin ? "ADMIN" : "EMP");
            if (!TextUtils.isEmpty(selectedBuildingId)) {
                intent.putExtra(IntentsKey.EXTRA_BUILDING_ID, selectedBuildingId);
            }

            if (itemId == R.id.nav_overview) {
                intent.putExtra(EXTRA_TARGET_TAB, "overview");
            } else if (itemId == R.id.nav_tasks) {
                intent.putExtra(EXTRA_TARGET_TAB, "tasks");
            } else if (itemId == R.id.nav_rooms) {
                intent.putExtra(EXTRA_TARGET_TAB, "rooms");
            } else if (itemId == R.id.nav_statistics) {
                intent.putExtra(EXTRA_TARGET_TAB, "statistics");
            } else if (itemId == R.id.nav_settings) {
                intent.putExtra(EXTRA_TARGET_TAB, "settings");
            } else if (itemId == R.id.nav_account) {
                intent.putExtra(EXTRA_TARGET_TAB, "account");
            }

            startActivity(intent);
            finish();
            return true;
        });
    }
    private void applyBottomNavMenu() {
        if (bottomNavInvoice == null) return;
        boolean isAdmin = ROLE_ADMIN.equalsIgnoreCase(currentRole);
        int targetMenuRes = isAdmin ? R.menu.menu_bottom_admin : R.menu.menu_bottom_staff;

        bottomNavInvoice.setOnItemSelectedListener(null);
        bottomNavInvoice.getMenu().clear();
        bottomNavInvoice.inflateMenu(targetMenuRes);

        if (bottomNavInvoice.getMenu().findItem(R.id.nav_invoices) != null) {
            bottomNavInvoice.setSelectedItemId(R.id.nav_invoices);
        }
        setupBottomNavListener();
    }
    private void applyRoleVisibility() {
        boolean isAdmin = ROLE_ADMIN.equalsIgnoreCase(currentRole);
        layoutKpiAdminOverview.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
        layoutKpiStaffOperations.setVisibility(isAdmin ? View.GONE : View.VISIBLE);
        applyBottomNavMenu();
    }
    private void rebuildReadingMap() {
        readingByRoomMap.clear();
        Map<String, Integer> bestPeriodByRoom = new HashMap<>();
        synchronized (allReadings) {
            for (UtilityReading ur : allReadings) {
                if (ur == null || TextUtils.isEmpty(ur.roomId)) continue;
                String key = ur.roomId.trim();
                int periodKey = ur.year * 100 + ur.month;
                Integer prevKey = bestPeriodByRoom.get(key);
                if (prevKey == null || periodKey >= prevKey) {
                    bestPeriodByRoom.put(key, periodKey);
                    readingByRoomMap.put(key, ur);
                }
            }
        }
    }
    private void refreshAllSections() {
        rebuildReadingMap();

        String buildingName = getSelectedBuildingName();

        btnSelectBuildingCycle.setText(buildingName);
        tvDashboardSubtitle.setText("Tổng hợp vận hành, công nợ & chi phí (" + buildingName + ")");
        chipFilterBuilding.setText(buildingName + " ⌄");

        refreshMeterSection();
        refreshInvoicesSection();
        refreshCollectionAndPaymentHistory();
        refreshMaintenanceSection();
        refreshKpiSummaries();
    }

    private void refreshMeterSection() {
        int targetMonth = getCurrentBillingMonth();
        int targetYear = getCurrentBillingYear();

        List<Room> pendingRooms = new ArrayList<>();
        for (Room room : allRooms) {
            if (!matchesBuilding(room.buildingId, room.roomId)) continue;
            if (!isRoomEligibleForBilling(room, targetMonth, targetYear)) continue;

            UtilityReading reading = room.roomId != null ? readingByRoomMap.get(room.roomId.trim()) : null;
            boolean isRecorded = reading != null
                    && (reading.newElectricIndex > reading.oldElectricIndex || reading.newWaterIndex > reading.oldWaterIndex);
            if (!isRecorded) {
                pendingRooms.add(room);
            }
        }

        tvPendingMeterBadge.setText(pendingRooms.size() + " phòng cần ghi");
        meterAdapter.setData(pendingRooms, readingByRoomMap);
    }

    private void refreshInvoicesSection() {
        Map<String, Invoice> uniqueInvoices = new LinkedHashMap<>();

        for (Invoice inv : allInvoices) {
            if (inv == null) continue;
            if (!matchesBuilding(inv.buildingId, inv.roomId)) continue;

            boolean isPaid = "PAID".equalsIgnoreCase(inv.status);
            if (filterUnpaid && isPaid) continue;
            if (filterPaid && !isPaid) continue;

            String key = !TextUtils.isEmpty(inv.invoiceId)
                    ? inv.invoiceId.trim()
                    : (safeText(inv.buildingId) + "_" + safeText(inv.roomId) + "_" + inv.month + "_" + inv.year);
            uniqueInvoices.put(key, inv);
        }

        List<Invoice> filtered = new ArrayList<>(uniqueInvoices.values());

        int totalRoomsInBuilding = countRoomsInSelectedBuilding();
        int recordedOrInvoicedRooms = countRecordedOrInvoicedRooms();
        tvRecordedBadge.setText(recordedOrInvoicedRooms + "/" + totalRoomsInBuilding + " đã chốt");
        invoiceAdapter.setData(filtered, roomMap, readingByRoomMap, buildingMap);

        cardPreviewUnpaidRoom.setVisibility(View.GONE);
    }

    private void refreshCollectionAndPaymentHistory() {
        double collected = 0;
        double debt = 0;
        int paidInvoices = 0;
        int unpaidInvoices = 0;

        for (Invoice inv : allInvoices) {
            if (!matchesBuilding(inv.buildingId, inv.roomId)) continue;

            if ("PAID".equalsIgnoreCase(inv.status)) {
                collected += inv.totalAmount;
                paidInvoices++;
            } else {
                debt += inv.totalAmount;
                unpaidInvoices++;
            }
        }

        double totalExpected = collected + debt;
        double rate = totalExpected > 0 ? (collected * 100.0 / totalExpected) : 0.0;

        tvCollectionRate.setText(String.format(Locale.getDefault(), "Tỷ lệ thu %.1f%%", rate));
        tvCollectedAmount.setText(formatVnd(collected));
        tvCollectedNote.setText(String.format(Locale.getDefault(), "%d hóa đơn hoàn tất (Đạt %.1f%%)", paidInvoices, rate));

        tvDebtAmount.setText(formatVnd(debt));
        tvDebtNote.setText(unpaidInvoices + " hóa đơn còn nợ");

        recentPaymentAdapter.setData(allPayments);
    }

    private void refreshMaintenanceSection() {
        List<Maintenance> items = new ArrayList<>();
        double totalCost = 0;

        for (Maintenance m : allMaintenances) {
            if (!matchesBuilding(m.buildingId, m.roomId)) continue;
            items.add(m);
            totalCost += m.repairCost;
        }

        int totalCount = items.size();
        tvMaintenanceCountBadge.setText(totalCount + " phiếu xử lý");
        tvMaintenanceTotalAmount.setText(formatVnd(totalCost));
        if (tvMaintenanceExpenseCount != null) {
            tvMaintenanceExpenseCount.setText(totalCount + " khoản chi");
        }
        maintenanceAdapter.setData(items, roomMap);
    }

    private void refreshKpiSummaries() {
        double expected = 0;
        double collected = 0;
        double uncollected = 0;
        int paidCount = 0;
        int unpaidCount = 0;

        for (Invoice inv : allInvoices) {
            if (!matchesBuilding(inv.buildingId, inv.roomId)) continue;
            expected += inv.totalAmount;
            if ("PAID".equalsIgnoreCase(inv.status)) {
                collected += inv.totalAmount;
                paidCount++;
            } else {
                uncollected += inv.totalAmount;
                unpaidCount++;
            }
        }

        int totalRooms = countRoomsInSelectedBuilding();
        int recordedRooms = countRecordedOrInvoicedRooms();
        int unrecordedRooms = Math.max(0, totalRooms - recordedRooms);

        int openIssues = 0;
        for (Maintenance m : allMaintenances) {
            if (matchesBuilding(m.buildingId, m.roomId) && !"COMPLETED".equalsIgnoreCase(m.status)) {
                openIssues++;
            }
        }

        tvKpiExpectedAmount.setText(formatShortMillion(expected));
        tvKpiRecordedRooms.setText(recordedRooms + " / " + totalRooms + " phòng");
        tvKpiPendingIssues.setText(String.format(Locale.getDefault(), "%02d phiếu", openIssues));

        tvStatUncollectedAmount.setText(formatShortMillion(uncollected));
        tvStatUncollectedSub.setText(unpaidCount + " hóa đơn");

        tvStatCollectedAmount.setText(formatShortMillion(collected));
        tvStatCollectedSub.setText(paidCount + " hóa đơn");

        tvStatUnrecordedRooms.setText(unrecordedRooms + " phòng");
        tvStatUnrecordedSub.setText("Điện nước");
    }

    private int countRecordedOrInvoicedRooms() {
        int targetMonth = getCurrentBillingMonth();
        int targetYear = getCurrentBillingYear();
        Set<String> countedRoomKeys = new HashSet<>();

        for (Room room : allRooms) {
            if (!matchesBuilding(room.buildingId, room.roomId)) continue;
            if (!isRoomEligibleForBilling(room, targetMonth, targetYear)) continue;

            String key = getRoomKey(room.roomId, room.roomName);
            UtilityReading reading = room.roomId != null ? readingByRoomMap.get(room.roomId.trim()) : null;
            boolean hasRecordedMeter = reading != null
                    && (reading.newElectricIndex > reading.oldElectricIndex || reading.newWaterIndex > reading.oldWaterIndex);

            boolean hasInvoice = false;
            for (Invoice inv : allInvoices) {
                if (matchesBuilding(inv.buildingId, inv.roomId) && isSameRoom(room, inv.roomId)) {
                    hasInvoice = true;
                    break;
                }
            }

            if (hasRecordedMeter || hasInvoice) {
                countedRoomKeys.add(key);
            }
        }

        return countedRoomKeys.size();
    }

    private String getRoomKey(@Nullable String roomId, @Nullable String roomName) {
        if (!TextUtils.isEmpty(roomId)) return roomId.trim().toLowerCase(Locale.ROOT);
        if (!TextUtils.isEmpty(roomName)) return roomName.trim().toLowerCase(Locale.ROOT);
        return "";
    }

    private boolean isSameRoom(Room room, @Nullable String invoiceRoomId) {
        if (room == null || TextUtils.isEmpty(invoiceRoomId)) return false;
        String invRoom = invoiceRoomId.trim();
        if (!TextUtils.isEmpty(room.roomId) && room.roomId.trim().equalsIgnoreCase(invRoom)) {
            return true;
        }
        return !TextUtils.isEmpty(room.roomName) && room.roomName.trim().equalsIgnoreCase(invRoom);
    }

    private void openBuildingPickerDialog() {
        List<String> labels = new ArrayList<>();
        List<String> ids = new ArrayList<>();

        int checkedIndex = -1;
        for (Building b : allBuildings) {
            if (b != null) {
                String name = !TextUtils.isEmpty(b.buildingName) ? b.buildingName.trim() : safeText(b.buildingId);
                labels.add(name);
                ids.add(b.buildingId);
                if (selectedBuildingId != null && b.buildingId != null
                        && selectedBuildingId.trim().equalsIgnoreCase(b.buildingId.trim())) {
                    checkedIndex = labels.size() - 1;
                }
            }
        }

        if (labels.isEmpty()) {
            showFeedback("Chưa có danh sách tòa nhà");
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Chọn tòa nhà")
                .setSingleChoiceItems(labels.toArray(new String[0]), checkedIndex, (dialog, which) -> {
                    selectedBuildingId = ids.get(which);
                    refreshAllSections();
                    dataHelper.syncAllFromFirestore();
                    dialog.dismiss();
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private boolean matchesBuilding(@Nullable String buildingId, @Nullable String roomId) {
        if (TextUtils.isEmpty(selectedBuildingId)) return true;
        String target = selectedBuildingId.trim();
        if (!TextUtils.isEmpty(buildingId) && target.equalsIgnoreCase(buildingId.trim())) {
            return true;
        }
        if (!TextUtils.isEmpty(roomId)) {
            Room r = roomMap.get(roomId.trim());
            if (r != null && !TextUtils.isEmpty(r.buildingId) && target.equalsIgnoreCase(r.buildingId.trim())) {
                return true;
            }
        }
        return false;
    }

    private int countRoomsInSelectedBuilding() {
        int targetMonth = getCurrentBillingMonth();
        int targetYear = getCurrentBillingYear();
        int count = 0;
        for (Room r : allRooms) {
            if (matchesBuilding(r.buildingId, r.roomId)
                    && isRoomEligibleForBilling(r, targetMonth, targetYear)) {
                count++;
            }
        }
        return count;
    }

    private int getCurrentBillingMonth() {
        return Calendar.getInstance().get(Calendar.MONTH) + 1;
    }

    private int getCurrentBillingYear() {
        return Calendar.getInstance().get(Calendar.YEAR);
    }

    private boolean isRoomEligibleForBilling(Room room, int targetMonth, int targetYear) {
        if (room == null) return false;

        // 1. Đang có hợp đồng / người thuê
        if (!TextUtils.isEmpty(room.currentContractId)) {
            return true;
        }

        String roomId = room.roomId != null ? room.roomId.trim() : "";
        if (roomId.isEmpty()) return false;

        boolean hasActiveContract = false;
        boolean vacatedInTargetCycle = false;

        Calendar cal = Calendar.getInstance();
        synchronized (allContracts) {
            for (Contract c : allContracts) {
                if (c == null || TextUtils.isEmpty(c.roomId)) continue;
                if (!roomId.equalsIgnoreCase(c.roomId.trim())) continue;

                if ("ACTIVE".equalsIgnoreCase(c.status)) {
                    hasActiveContract = true;
                    break;
                }
                // Đổi c.endDate nếu model Contract dùng tên field khác (vd: terminatedAt / Date)
                if (c.endDate != null) {
                    cal.setTime(c.endDate.toDate());
                    int endMonth = cal.get(Calendar.MONTH) + 1;
                    int endYear = cal.get(Calendar.YEAR);
                    if (endMonth == targetMonth && endYear == targetYear) {
                        vacatedInTargetCycle = true;
                    }
                }
            }
        }

        if (hasActiveContract) return true;
        if (!vacatedInTargetCycle) return false;

        // 2. Đã trả phòng trong kỳ này -> chỉ giữ nếu chưa có hóa đơn kỳ đó
        synchronized (allInvoices) {
            for (Invoice inv : allInvoices) {
                if (inv != null && isSameRoom(room, inv.roomId)
                        && inv.month == targetMonth && inv.year == targetYear) {
                    return false;
                }
            }
        }
        return true;
    }

    private String getSelectedBuildingName() {
        if (TextUtils.isEmpty(selectedBuildingId)) return "Tất cả tòa";
        Building b = buildingMap.get(selectedBuildingId.trim());
        if (b != null && !TextUtils.isEmpty(b.buildingName)) {
            return b.buildingName.trim();
        }
        for (Building item : allBuildings) {
            if (item.buildingId != null && selectedBuildingId.trim().equalsIgnoreCase(item.buildingId.trim())) {
                return safeText(item.buildingName);
            }
        }
        return selectedBuildingId;
    }

    private void scrollToPaymentHistory() {
        if (layoutCollectionDebt != null) {
            layoutCollectionDebt.post(() -> {
                View target = rvRecentPayments != null ? rvRecentPayments : layoutCollectionDebt;
                target.getParent().requestChildFocus(target, target);
            });
        }
    }

    private void openMeterBillingScreen(Room room, @Nullable UtilityReading reading) {
        openMeterBillingScreenInternal(room, reading, null);
    }

    private void openMeterBillingScreenInternal(Room room,
                                                @Nullable UtilityReading reading,
                                                @Nullable String invoiceId) {
        if (room == null) return;

        Calendar now = Calendar.getInstance();
        int currentMonth = now.get(Calendar.MONTH) + 1;
        int currentYear = now.get(Calendar.YEAR);
        int dayOfMonth = now.get(Calendar.DAY_OF_MONTH);

        boolean isAdmin = ROLE_ADMIN.equalsIgnoreCase(currentRole);
        if (dayOfMonth < 25 && !isAdmin && TextUtils.isEmpty(invoiceId)) {
            showFeedback("Chưa đến ngày chốt điện nước (mở từ ngày 25 hàng tháng)");
            return;
        }

        int targetMonth = reading != null && reading.month > 0 ? reading.month : currentMonth;
        int targetYear = reading != null && reading.year > 0 ? reading.year : currentYear;

        Intent intent = new Intent(this, MeterBillingActivity.class);
        intent.putExtra(IntentsKey.EXTRA_IS_ADMIN, isAdmin);
        intent.putExtra(IntentsKey.EXTRA_USER_ROLE, isAdmin ? "ADMIN" : "EMP");
        intent.putExtra(IntentsKey.EXTRA_ROOM_ID, room.roomId);
        intent.putExtra(IntentsKey.EXTRA_ROOM_NAME, room.roomName);
        intent.putExtra(IntentsKey.EXTRA_FLOOR_NUMBER, room.floor);
        intent.putExtra(IntentsKey.EXTRA_BUILDING_ID, room.buildingId);
        intent.putExtra(IntentsKey.EXTRA_ROOM_PRICE, room.roomPrice);
        intent.putExtra(IntentsKey.EXTRA_MONTH, targetMonth);
        intent.putExtra(IntentsKey.EXTRA_YEAR, targetYear);
        intent.putExtra(IntentsKey.EXTRA_MONTH_YEAR,
                String.format(Locale.getDefault(), "%02d/%d", targetMonth, targetYear));
        intent.putExtra(IntentsKey.EXTRA_SOURCE_SCREEN, "InvoiceMainActivity");
        if (!TextUtils.isEmpty(invoiceId)) {
            intent.putExtra(IntentsKey.EXTRA_INVOICE_ID, invoiceId);
        }

        if (reading != null) {
            intent.putExtra(IntentsKey.EXTRA_READING_ID, reading.readingId);
            intent.putExtra(MeterBillingActivity.EXTRA_OLD_ELEC, reading.oldElectricIndex);
            intent.putExtra(MeterBillingActivity.EXTRA_NEW_ELEC, reading.newElectricIndex);
            if (reading.electricityPrice > 0) {
                intent.putExtra(MeterBillingActivity.EXTRA_ELEC_PRICE, reading.electricityPrice);
            }
            intent.putExtra(MeterBillingActivity.EXTRA_OLD_WATER, reading.oldWaterIndex);
            intent.putExtra(MeterBillingActivity.EXTRA_NEW_WATER, reading.newWaterIndex);
            if (reading.waterPrice > 0) {
                intent.putExtra(MeterBillingActivity.EXTRA_WATER_PRICE, reading.waterPrice);
            }
        } else {
            intent.putExtra(MeterBillingActivity.EXTRA_OLD_ELEC, 0.0);
            intent.putExtra(MeterBillingActivity.EXTRA_NEW_ELEC, 0.0);
            intent.putExtra(MeterBillingActivity.EXTRA_OLD_WATER, 0.0);
            intent.putExtra(MeterBillingActivity.EXTRA_NEW_WATER, 0.0);
        }

        meterBillingLauncher.launch(intent);
    }

    private void openMeterBillingScreenForInvoice(Invoice invoice) {
        if (invoice == null) return;
        Room room = invoice.roomId != null ? roomMap.get(invoice.roomId.trim()) : null;
        if (room == null) {
            room = new Room();
            room.roomId = invoice.roomId;
            room.buildingId = invoice.buildingId;
            room.roomName = invoice.roomId;
            room.floor = 1;
            room.roomPrice = invoice.roomAmount;
        }
        UtilityReading reading = invoice.roomId != null ? readingByRoomMap.get(invoice.roomId.trim()) : null;
        Calendar now = Calendar.getInstance();
        int targetMonth = invoice.month > 0 ? invoice.month : (now.get(Calendar.MONTH) + 1);
        int targetYear = invoice.year > 0 ? invoice.year : now.get(Calendar.YEAR);

        boolean isAdmin = ROLE_ADMIN.equalsIgnoreCase(currentRole);
        Intent intent = new Intent(this, MeterBillingActivity.class);
        intent.putExtra(IntentsKey.EXTRA_IS_ADMIN, isAdmin);
        intent.putExtra(IntentsKey.EXTRA_USER_ROLE, isAdmin ? "ADMIN" : "EMP");
        intent.putExtra(IntentsKey.EXTRA_ROOM_ID, room.roomId);
        intent.putExtra(IntentsKey.EXTRA_ROOM_NAME, room.roomName);
        intent.putExtra(IntentsKey.EXTRA_FLOOR_NUMBER, room.floor);
        intent.putExtra(IntentsKey.EXTRA_BUILDING_ID, room.buildingId);
        intent.putExtra(IntentsKey.EXTRA_ROOM_PRICE, invoice.roomAmount > 0 ? invoice.roomAmount : room.roomPrice);
        intent.putExtra(MeterBillingActivity.EXTRA_SERVICE_FEE, invoice.serviceFee);
        intent.putExtra(IntentsKey.EXTRA_MONTH, targetMonth);
        intent.putExtra(IntentsKey.EXTRA_YEAR, targetYear);
        intent.putExtra(IntentsKey.EXTRA_MONTH_YEAR,
                String.format(Locale.getDefault(), "%02d/%d", targetMonth, targetYear));
        intent.putExtra(IntentsKey.EXTRA_SOURCE_SCREEN, "InvoiceMainActivity");
        intent.putExtra(IntentsKey.EXTRA_INVOICE_ID, invoice.invoiceId);

        if (reading != null) {
            intent.putExtra(IntentsKey.EXTRA_READING_ID, reading.readingId);
            intent.putExtra(MeterBillingActivity.EXTRA_OLD_ELEC, reading.oldElectricIndex);
            intent.putExtra(MeterBillingActivity.EXTRA_NEW_ELEC, reading.newElectricIndex);
            if (reading.electricityPrice > 0) {
                intent.putExtra(MeterBillingActivity.EXTRA_ELEC_PRICE, reading.electricityPrice);
            }
            intent.putExtra(MeterBillingActivity.EXTRA_OLD_WATER, reading.oldWaterIndex);
            intent.putExtra(MeterBillingActivity.EXTRA_NEW_WATER, reading.newWaterIndex);
            if (reading.waterPrice > 0) {
                intent.putExtra(MeterBillingActivity.EXTRA_WATER_PRICE, reading.waterPrice);
            }
        }
        meterBillingLauncher.launch(intent);
    }

    private void openInvoiceDetailDialog(Invoice invoice) {
        if (invoice == null) return;

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_invoice_detail, null);
        if (dialogView.getBackground() == null) {
            dialogView.setBackgroundColor(Color.WHITE);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.WHITE));
            dialog.getWindow().setDimAmount(0.65f);
            dialog.getWindow().setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }

        ImageView imgBack = dialogView.findViewById(R.id.imgDetailIconHeader);
        TextView tvSubInfo = dialogView.findViewById(R.id.tvDetailSubInfo);
        TextView tvStatusBadge = dialogView.findViewById(R.id.tvDetailStatusBadge);
        TextView tvTotalAmount = dialogView.findViewById(R.id.tvDetailTotalAmount);
        TextView tvDueDate = dialogView.findViewById(R.id.tvDetailDueDate);
        TextView tvCycleLabel = dialogView.findViewById(R.id.tvDetailCycleLabel);
        TextView tvRoomRent = dialogView.findViewById(R.id.tvDetailRoomRentAmount);
        TextView tvElectricAmount = dialogView.findViewById(R.id.tvDetailElectricAmount);
        TextView tvElectricFormula = dialogView.findViewById(R.id.tvDetailElectricFormula);
        TextView tvWaterAmount = dialogView.findViewById(R.id.tvDetailWaterAmount);
        TextView tvWaterFormula = dialogView.findViewById(R.id.tvDetailWaterFormula);
        TextView tvServiceAmount = dialogView.findViewById(R.id.tvDetailServiceAmount);
        TextView tvSumAmount = dialogView.findViewById(R.id.tvDetailSumAmount);
        TextView tvPaidMethodBadge = dialogView.findViewById(R.id.tvPaidMethodBadge);
        TextView tvPaidTimeInfo = dialogView.findViewById(R.id.tvPaidTimeInfo);

        Room room = invoice.roomId != null ? roomMap.get(invoice.roomId.trim()) : null;
        String roomLabel = room != null && room.roomName != null && !room.roomName.isEmpty()
                ? "Phòng " + room.roomName
                : (invoice.roomId != null ? invoice.roomId : "Phòng");
        String cycleStr = String.format(Locale.getDefault(), "Kỳ T%02d/%d", invoice.month, invoice.year);

        if (tvSubInfo != null) {
            String tenantPart = (invoice.tenantId != null && !invoice.tenantId.trim().isEmpty())
                    ? roomLabel + " • " + invoice.tenantId + " • " + cycleStr
                    : roomLabel + " • " + cycleStr;
            tvSubInfo.setText(tenantPart);
        }
        if (tvCycleLabel != null) {
            tvCycleLabel.setText(cycleStr);
        }
        if (tvStatusBadge != null) {
            tvStatusBadge.setText("• Đã thanh toán");
        }
        if (tvTotalAmount != null) {
            tvTotalAmount.setText(formatVnd(invoice.totalAmount));
        }
        if (tvSumAmount != null) {
            tvSumAmount.setText(formatVnd(invoice.totalAmount));
        }
        if (tvDueDate != null) {
            tvDueDate.setText("Hóa đơn kỳ " + String.format(Locale.getDefault(), "%02d/%d", invoice.month, invoice.year) + " đã hoàn tất");
        }
        if (tvRoomRent != null) {
            tvRoomRent.setText(formatVnd(invoice.roomAmount));
        }
        if (tvElectricAmount != null) {
            tvElectricAmount.setText(formatVnd(invoice.electricAmount));
        }
        if (tvWaterAmount != null) {
            tvWaterAmount.setText(formatVnd(invoice.waterAmount));
        }
        if (tvServiceAmount != null) {
            tvServiceAmount.setText(formatVnd(invoice.serviceFee));
        }

        UtilityReading reading = invoice.roomId != null ? readingByRoomMap.get(invoice.roomId.trim()) : null;
        if (reading != null) {
            double elecUsed = Math.max(0, reading.newElectricIndex - reading.oldElectricIndex);
            double waterUsed = Math.max(0, reading.newWaterIndex - reading.oldWaterIndex);
            if (tvElectricFormula != null) {
                tvElectricFormula.setText(String.format(Locale.getDefault(),
                        "Chỉ số: %s → %s (%s kWh @ %s đ)",
                        currencyFormat.format(reading.oldElectricIndex),
                        currencyFormat.format(reading.newElectricIndex),
                        currencyFormat.format(elecUsed),
                        currencyFormat.format(Math.round(reading.electricityPrice))));
            }
            if (tvWaterFormula != null) {
                tvWaterFormula.setText(String.format(Locale.getDefault(),
                        "Chỉ số: %s → %s (%s m³ @ %s đ)",
                        currencyFormat.format(reading.oldWaterIndex),
                        currencyFormat.format(reading.newWaterIndex),
                        currencyFormat.format(waterUsed),
                        currencyFormat.format(Math.round(reading.waterPrice))));
            }
        }

        Payment matchedPayment = null;
        for (Payment p : allPayments) {
            if (invoice.invoiceId != null && invoice.invoiceId.equals(p.invoiceId)) {
                matchedPayment = p;
                break;
            }
        }
        if (tvPaidMethodBadge != null) {
            String methodLabel = (matchedPayment != null && "CASH".equalsIgnoreCase(matchedPayment.paymentMethod))
                    ? "Tiền mặt" : "VietQR / Chuyển khoản";
            tvPaidMethodBadge.setText(methodLabel);
        }
        if (tvPaidTimeInfo != null) {
            Date payDate = (matchedPayment != null && matchedPayment.paymentDate != null)
                    ? matchedPayment.paymentDate.toDate()
                    : (invoice.createdAt != null ? invoice.createdAt.toDate() : new Date());
            tvPaidTimeInfo.setText("Đã thanh toán ngày " + dateFormat.format(payDate));
        }

        if (imgBack != null) {
            imgBack.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private void openConfirmPaymentDialog(Invoice invoice) {
        if (invoice == null) return;

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_confirm_payment, null);
        if (dialogView.getBackground() == null) {
            dialogView.setBackgroundColor(Color.WHITE);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.WHITE));
            dialog.getWindow().setDimAmount(0.65f);
        }

        MaterialButton btnClose = dialogView.findViewById(R.id.btnCloseConfirmPayment);
        TextView tvRoomTenant = dialogView.findViewById(R.id.tvConfirmPaymentRoomTenant);
        TextView tvCycle = dialogView.findViewById(R.id.tvConfirmPaymentCycle);
        TextView tvAmount = dialogView.findViewById(R.id.tvConfirmPaymentAmount);
        TextView tvDate = dialogView.findViewById(R.id.tvConfirmPaymentDate);
        EditText etNote = dialogView.findViewById(R.id.etConfirmPaymentNote);

        MaterialCardView cardTransfer = dialogView.findViewById(R.id.cardMethodTransfer);
        MaterialCardView cardCash = dialogView.findViewById(R.id.cardMethodCash);
        ImageView ivTransferCheck = dialogView.findViewById(R.id.ivTransferSelectedCheck);
        ImageView ivCashCheck = dialogView.findViewById(R.id.ivCashSelectedCheck);

        MaterialButton btnCancel = dialogView.findViewById(R.id.btnCancelConfirmPayment);
        MaterialButton btnSubmit = dialogView.findViewById(R.id.btnSubmitConfirmPayment);

        Room room = invoice.roomId != null ? roomMap.get(invoice.roomId.trim()) : null;
        String roomLabel = room != null && room.roomName != null && !room.roomName.isEmpty()
                ? "Phòng " + room.roomName
                : (invoice.roomId != null ? invoice.roomId : "Phòng");

        String tenantLabel = (invoice.tenantId != null && !invoice.tenantId.trim().isEmpty())
                ? roomLabel + " • " + invoice.tenantId
                : roomLabel;

        if (tvRoomTenant != null) {
            tvRoomTenant.setText(tenantLabel);
        }
        if (tvCycle != null) {
            tvCycle.setText(String.format(Locale.getDefault(), "Kỳ T%02d/%d", invoice.month, invoice.year));
        }
        if (tvAmount != null) {
            tvAmount.setText(formatVnd(invoice.totalAmount));
        }
        if (tvDate != null) {
            String today = dateFormat.format(new Date());
            tvDate.setText(today + " (Hôm nay)");
        }
        if (etNote != null && etNote.getText().toString().trim().isEmpty()) {
            etNote.setHint("Ghi chú cho " + roomLabel + " (tùy chọn)...");
        }

        final String[] selectedMethod = {"BANK_TRANSFER"};
        final int strokeActivePx = Math.round(1.5f * getResources().getDisplayMetrics().density);
        final int strokeInactivePx = Math.round(0.5f * getResources().getDisplayMetrics().density);

        Runnable updateMethodUi = () -> {
            boolean isTransfer = "BANK_TRANSFER".equals(selectedMethod[0]);
            if (cardTransfer != null) {
                cardTransfer.setStrokeWidth(isTransfer ? strokeActivePx : strokeInactivePx);
            }
            if (cardCash != null) {
                cardCash.setStrokeWidth(!isTransfer ? strokeActivePx : strokeInactivePx);
            }
            if (ivTransferCheck != null) {
                ivTransferCheck.setVisibility(isTransfer ? View.VISIBLE : View.GONE);
            }
            if (ivCashCheck != null) {
                ivCashCheck.setVisibility(!isTransfer ? View.VISIBLE : View.GONE);
            }
        };
        updateMethodUi.run();

        if (cardTransfer != null) {
            cardTransfer.setOnClickListener(v -> {
                selectedMethod[0] = "BANK_TRANSFER";
                updateMethodUi.run();
            });
        }
        if (cardCash != null) {
            cardCash.setOnClickListener(v -> {
                selectedMethod[0] = "CASH";
                updateMethodUi.run();
            });
        }

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnSubmit != null) {
            btnSubmit.setOnClickListener(v -> {
                String note = etNote != null ? etNote.getText().toString().trim() : "";
                confirmInvoicePayment(invoice, selectedMethod[0], note, roomLabel);
                dialog.dismiss();
                showFeedback("Đã ghi nhận thanh toán cho " + roomLabel);
            });
        }

        dialog.show();
    }

    private void showFeedback(@Nullable String message) {
        if (TextUtils.isEmpty(message)) return;
        View root = findViewById(android.R.id.content);
        if (root == null) return;

        Snackbar snackbar = Snackbar.make(root, message, Snackbar.LENGTH_SHORT);
        View snackbarView = snackbar.getView();

        int navHeight = bottomNavInvoice != null ? bottomNavInvoice.getHeight() : 0;
        if (navHeight <= 0 && bottomNavInvoice != null) {
            navHeight = Math.round(64 * getResources().getDisplayMetrics().density);
        }

        ViewGroup.LayoutParams params = snackbarView.getLayoutParams();
        if (params instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams marginParams = (ViewGroup.MarginLayoutParams) params;
            marginParams.bottomMargin = navHeight + Math.round(12 * getResources().getDisplayMetrics().density);
            snackbarView.setLayoutParams(marginParams);
        }
        snackbar.show();
    }
    private String formatVnd(double amount) {
        return currencyFormat.format(Math.round(amount)) + " đ";
    }

    private String formatShortMillion(double amount) {
        if (amount >= 1_000_000) {
            return String.format(Locale.getDefault(), "%.1fM", amount / 1_000_000.0);
        }
        return currencyFormat.format(Math.round(amount)) + "đ";
    }

    private String safeText(@Nullable String value) {
        return value != null ? value : "";
    }

    // =========================================================================
    // CÁC ADAPTER NỘI BỘ CHO DANH SÁCH ĐỒNG HỒ, HÓA ĐƠN, BẢO TRÌ VÀ THANH TOÁN
    // =========================================================================

    static class PendingMeterAdapter extends RecyclerView.Adapter<PendingMeterAdapter.ViewHolder> {
        interface OnMeterActionListener {
            void onRecordMeterAndBill(Room room, @Nullable UtilityReading reading);
        }

        private final List<Room> rooms = new ArrayList<>();
        private final Map<String, UtilityReading> readingMap = new HashMap<>();
        private final OnMeterActionListener listener;
        private final NumberFormat nf = NumberFormat.getInstance(Locale.GERMANY);

        PendingMeterAdapter(OnMeterActionListener listener) {
            this.listener = listener;
        }

        void setData(List<Room> newRooms, Map<String, UtilityReading> newReadings) {
            rooms.clear();
            rooms.addAll(newRooms);
            readingMap.clear();
            readingMap.putAll(newReadings);
            notifyDataSetChanged();
        }

        @Override
        public ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            View v = android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_meter_room_draft, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(ViewHolder holder, int position) {
            Room room = rooms.get(position);
            UtilityReading reading = room.roomId != null ? readingMap.get(room.roomId.trim()) : null;

            String code = room.roomName != null ? room.roomName : "";
            holder.tvDraftRoomCode.setText(code);
            holder.tvDraftRoomTitle.setText("Phòng " + code + " – Tầng " + room.floor);
            holder.tvDraftTenantName.setText(room.currentContractId != null ? "Đang có hợp đồng" : "Phòng");
            holder.tvDraftMeterStatus.setText("Chưa chốt");

            double oldElec = reading != null ? reading.oldElectricIndex : 0;
            double oldWater = reading != null ? reading.oldWaterIndex : 0;
            holder.tvDraftElectricOld.setText(nf.format(oldElec) + " kWh");
            holder.tvDraftWaterOld.setText(nf.format(oldWater) + " m³");

            holder.btnRecordMeterAndBill.setOnClickListener(v -> {
                if (listener != null) listener.onRecordMeterAndBill(room, reading);
            });
        }

        @Override
        public int getItemCount() {
            return rooms.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvDraftRoomCode, tvDraftRoomTitle, tvDraftTenantName, tvDraftMeterStatus;
            TextView tvDraftElectricOld, tvDraftWaterOld;
            MaterialButton btnRecordMeterAndBill;

            ViewHolder(View itemView) {
                super(itemView);
                tvDraftRoomCode = itemView.findViewById(R.id.tvDraftRoomCode);
                tvDraftRoomTitle = itemView.findViewById(R.id.tvDraftRoomTitle);
                tvDraftTenantName = itemView.findViewById(R.id.tvDraftTenantName);
                tvDraftMeterStatus = itemView.findViewById(R.id.tvDraftMeterStatus);
                tvDraftElectricOld = itemView.findViewById(R.id.tvDraftElectricOld);
                tvDraftWaterOld = itemView.findViewById(R.id.tvDraftWaterOld);
                btnRecordMeterAndBill = itemView.findViewById(R.id.btnRecordMeterAndBill);
            }
        }
    }

    static class InvoiceRoomAdapter extends RecyclerView.Adapter<InvoiceRoomAdapter.ViewHolder> {
        interface OnInvoiceActionListener {
            void onViewDetail(Invoice invoice);
            void onConfirmPayment(Invoice invoice);
        }

        private final List<Invoice> invoices = new ArrayList<>();
        private final Map<String, Room> roomMap = new HashMap<>();
        private final Map<String, UtilityReading> readingMap = new HashMap<>();
        private final Map<String, Building> buildingMap = new HashMap<>();
        private final OnInvoiceActionListener listener;
        private final NumberFormat nf = NumberFormat.getInstance(Locale.GERMANY);

        InvoiceRoomAdapter(OnInvoiceActionListener listener) {
            this.listener = listener;
        }

        void setData(List<Invoice> items,
                     Map<String, Room> rooms,
                     Map<String, UtilityReading> readings,
                     Map<String, Building> buildings) {
            invoices.clear();
            invoices.addAll(items);
            roomMap.clear();
            roomMap.putAll(rooms);
            readingMap.clear();
            readingMap.putAll(readings);
            buildingMap.clear();
            if (buildings != null) {
                buildingMap.putAll(buildings);
            }
            notifyDataSetChanged();
        }

        @Override
        public ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            View v = android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_invoice_room, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(ViewHolder holder, int position) {
            Invoice inv = invoices.get(position);
            Room room = inv.roomId != null ? roomMap.get(inv.roomId.trim()) : null;
            UtilityReading reading = inv.roomId != null ? readingMap.get(inv.roomId.trim()) : null;

            String roomCode = room != null && room.roomName != null ? room.roomName : (inv.roomId != null ? inv.roomId : "");
            holder.tvRoomNumberBadge.setText(roomCode);
            holder.tvRoomTitle.setText("Phòng " + roomCode);

            String effectiveBuildingId = !TextUtils.isEmpty(inv.buildingId)
                    ? inv.buildingId.trim()
                    : (room != null ? room.buildingId : null);
            Building bld = !TextUtils.isEmpty(effectiveBuildingId) ? buildingMap.get(effectiveBuildingId) : null;
            String buildingName = (bld != null && !TextUtils.isEmpty(bld.buildingName))
                    ? bld.buildingName.trim()
                    : (!TextUtils.isEmpty(effectiveBuildingId) ? effectiveBuildingId : "Chưa rõ tòa");

            String tenantPart = inv.tenantId != null ? "KH: " + inv.tenantId : "Hóa đơn kỳ " + inv.month + "/" + inv.year;
            holder.tvTenantInfo.setText(buildingName + " • " + tenantPart);

            Context ctx = holder.itemView.getContext();
            boolean isPaid = "PAID".equalsIgnoreCase(inv.status);
            holder.tvInvoiceStatusBadge.setText(isPaid ? "Đã thanh toán" : "Chưa thanh toán");
            if (isPaid) {
                holder.tvInvoiceStatusBadge.setBackgroundResource(R.drawable.bg_status_success);
                holder.tvInvoiceStatusBadge.setTextColor(ContextCompat.getColor(ctx, R.color.success));
            } else {
                holder.tvInvoiceStatusBadge.setBackgroundResource(R.drawable.bg_status_error);
                holder.tvInvoiceStatusBadge.setTextColor(ContextCompat.getColor(ctx, R.color.error));
            }

            holder.tvRoomRentFee.setText(nf.format(Math.round(inv.roomAmount)) + " đ");

            if (reading != null) {
                double elecUsed = Math.max(0, reading.newElectricIndex - reading.oldElectricIndex);
                double waterUsed = Math.max(0, reading.newWaterIndex - reading.oldWaterIndex);
                holder.tvElectricFormula.setText(String.format(Locale.getDefault(),
                        "Điện (%s → %s = %s kWh)",
                        nf.format(reading.oldElectricIndex),
                        nf.format(reading.newElectricIndex),
                        nf.format(elecUsed)));
                holder.tvWaterFormula.setText(String.format(Locale.getDefault(),
                        "Nước (%s → %s = %s m³)",
                        nf.format(reading.oldWaterIndex),
                        nf.format(reading.newWaterIndex),
                        nf.format(waterUsed)));
            } else {
                holder.tvElectricFormula.setText("Tiền điện");
                holder.tvWaterFormula.setText("Tiền nước");
            }

            holder.tvElectricFee.setText(nf.format(Math.round(inv.electricAmount)) + " đ");
            holder.tvWaterFee.setText(nf.format(Math.round(inv.waterAmount)) + " đ");
            holder.tvServiceFee.setText(nf.format(Math.round(inv.serviceFee)) + " đ");
            holder.tvTotalAmount.setText(nf.format(Math.round(inv.totalAmount)) + " đ");

            holder.tvPaymentChannelValue.setText(isPaid ? "Đã thu" : "Chờ thu");
            holder.btnViewDetail.setVisibility(View.VISIBLE);
            holder.btnViewDetail.setText(isPaid ? "Xem chi tiết" : "Sửa chỉ số");
            holder.btnViewDetail.setOnClickListener(v -> {
                if (listener != null) listener.onViewDetail(inv);
            });
            holder.btnConfirmPayment.setVisibility(isPaid ? View.GONE : View.VISIBLE);
            holder.btnConfirmPayment.setOnClickListener(v -> {
                if (listener != null) listener.onConfirmPayment(inv);
            });
        }

        @Override
        public int getItemCount() {
            return invoices.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvRoomNumberBadge, tvRoomTitle, tvTenantInfo, tvInvoiceStatusBadge;
            TextView tvRoomRentFee, tvElectricFormula, tvElectricFee, tvWaterFormula, tvWaterFee, tvServiceFee;
            TextView tvPaymentChannelValue, tvTotalAmount;
            MaterialButton btnViewDetail, btnConfirmPayment;

            ViewHolder(View itemView) {
                super(itemView);
                tvRoomNumberBadge = itemView.findViewById(R.id.tvRoomNumberBadge);
                tvRoomTitle = itemView.findViewById(R.id.tvRoomTitle);
                tvTenantInfo = itemView.findViewById(R.id.tvTenantInfo);
                tvInvoiceStatusBadge = itemView.findViewById(R.id.tvInvoiceStatusBadge);
                tvRoomRentFee = itemView.findViewById(R.id.tvRoomRentFee);
                tvElectricFormula = itemView.findViewById(R.id.tvElectricFormula);
                tvElectricFee = itemView.findViewById(R.id.tvElectricFee);
                tvWaterFormula = itemView.findViewById(R.id.tvWaterFormula);
                tvWaterFee = itemView.findViewById(R.id.tvWaterFee);
                tvServiceFee = itemView.findViewById(R.id.tvServiceFee);
                tvPaymentChannelValue = itemView.findViewById(R.id.tvPaymentChannelValue);
                tvTotalAmount = itemView.findViewById(R.id.tvTotalAmount);
                btnViewDetail = itemView.findViewById(R.id.btnViewDetail);
                btnConfirmPayment = itemView.findViewById(R.id.btnConfirmPayment);
            }
        }
    }

    static class MaintenanceExpenseAdapter extends RecyclerView.Adapter<MaintenanceExpenseAdapter.ViewHolder> {
        interface OnMaintenanceActionListener {
            void onEdit(Maintenance item);
            void onDelete(Maintenance item);
        }

        private final List<Maintenance> items = new ArrayList<>();
        private final Map<String, Room> roomMap = new HashMap<>();
        private final OnMaintenanceActionListener listener;
        private final NumberFormat nf = NumberFormat.getInstance(Locale.GERMANY);
        private final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

        MaintenanceExpenseAdapter(OnMaintenanceActionListener listener) {
            this.listener = listener;
        }

        void setData(List<Maintenance> newItems, Map<String, Room> rooms) {
            items.clear();
            items.addAll(newItems);
            roomMap.clear();
            roomMap.putAll(rooms);
            notifyDataSetChanged();
        }

        @Override
        public ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            View v = android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_maintenance_expense, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(ViewHolder holder, int position) {
            Maintenance m = items.get(position);
            Room room = m.roomId != null ? roomMap.get(m.roomId.trim()) : null;

            String badge = room != null && room.roomName != null ? room.roomName : "Tòa";
            holder.tvMaintenanceRoomBadge.setText(badge);
            holder.tvMaintenanceTitle.setText(m.title != null ? m.title : "Phiếu bảo trì");

            String vendor = m.handledBy != null ? "Thợ: " + m.handledBy : "Kỹ thuật";
            String dateStr = m.createdAt != null ? sdf.format(m.createdAt.toDate()) : "";
            holder.tvMaintenanceVendorAndDate.setText(dateStr.isEmpty() ? vendor : vendor + " • " + dateStr);

            boolean done = "COMPLETED".equalsIgnoreCase(m.status);
            holder.tvMaintenanceStatus.setText(done ? "Hoàn tất" : "Đang xử lý");
            holder.tvMaintenanceAmount.setText(nf.format(Math.round(m.repairCost)) + " đ");

            if (m.description != null && !m.description.isEmpty() && holder.tvMaintenanceCategoryNote != null) {
                holder.tvMaintenanceCategoryNote.setText(m.description);
            }

            holder.btnEditMaintenance.setOnClickListener(v -> {
                if (listener != null) listener.onEdit(m);
            });
            holder.btnDeleteMaintenance.setOnClickListener(v -> {
                if (listener != null) listener.onDelete(m);
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvMaintenanceRoomBadge, tvMaintenanceTitle, tvMaintenanceVendorAndDate, tvMaintenanceStatus;
            TextView tvMaintenanceAmount;
            @Nullable
            TextView tvMaintenanceCategoryNote;
            MaterialButton btnEditMaintenance, btnDeleteMaintenance;

            ViewHolder(View itemView) {
                super(itemView);
                tvMaintenanceRoomBadge = itemView.findViewById(R.id.tvMaintenanceRoomBadge);
                tvMaintenanceTitle = itemView.findViewById(R.id.tvMaintenanceTitle);
                tvMaintenanceVendorAndDate = itemView.findViewById(R.id.tvMaintenanceVendorAndDate);
                tvMaintenanceStatus = itemView.findViewById(R.id.tvMaintenanceStatus);
                tvMaintenanceAmount = itemView.findViewById(R.id.tvMaintenanceAmount);
                tvMaintenanceCategoryNote = itemView.findViewById(R.id.tvMaintenanceCategoryNote);
                btnEditMaintenance = itemView.findViewById(R.id.btnEditMaintenance);
                btnDeleteMaintenance = itemView.findViewById(R.id.btnDeleteMaintenance);
            }
        }
    }

    static class RecentPaymentAdapter extends RecyclerView.Adapter<RecentPaymentAdapter.ViewHolder> {
        private final List<Payment> payments = new ArrayList<>();
        private final NumberFormat nf = NumberFormat.getInstance(Locale.GERMANY);
        private final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

        void setData(List<Payment> list) {
            payments.clear();
            payments.addAll(list);
            notifyDataSetChanged();
        }

        @Override
        public ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            LinearLayout row = new LinearLayout(parent.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, 10, 0, 10);

            TextView tvLeft = new TextView(parent.getContext());
            tvLeft.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            tvLeft.setTextSize(13f);
            tvLeft.setTextColor(ContextCompat.getColor(parent.getContext(), R.color.text_primary));

            TextView tvRight = new TextView(parent.getContext());
            LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            rightParams.setMarginStart(14);
            tvRight.setLayoutParams(rightParams);
            tvRight.setTextSize(13f);
            tvRight.setTypeface(tvRight.getTypeface(), android.graphics.Typeface.BOLD);
            tvRight.setTextColor(ContextCompat.getColor(parent.getContext(), R.color.primary));

            row.addView(tvLeft);
            row.addView(tvRight);
            return new ViewHolder(row, tvLeft, tvRight);
        }

        @Override
        public void onBindViewHolder(ViewHolder holder, int position) {
            Payment p = payments.get(position);
            String label = p.note != null && !p.note.isEmpty() ? p.note : (p.invoiceId != null ? p.invoiceId : "Thanh toán");
            String method = "CASH".equalsIgnoreCase(p.paymentMethod) ? "Tiền mặt" : "Chuyển khoản";
            String date = p.paymentDate != null ? sdf.format(p.paymentDate.toDate()) : "";

            holder.tvLeft.setText(date.isEmpty() ? (label + " • " + method) : (label + " • " + method + " (" + date + ")"));
            holder.tvRight.setText("+" + nf.format(Math.round(p.amount)) + " đ");
        }

        @Override
        public int getItemCount() {
            return payments.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final TextView tvLeft;
            final TextView tvRight;

            ViewHolder(View itemView, TextView tvLeft, TextView tvRight) {
                super(itemView);
                this.tvLeft = tvLeft;
                this.tvRight = tvRight;
            }
        }
    }
}