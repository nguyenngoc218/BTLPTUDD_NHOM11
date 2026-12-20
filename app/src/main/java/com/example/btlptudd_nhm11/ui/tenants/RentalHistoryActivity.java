package com.example.btlptudd_nhm11.ui.tenants;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.BillingFirestoreRepository;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.firebase.TenantContractFirestoreRepository;
import com.example.btlptudd_nhm11.core.models.RentalHistory;
import com.example.btlptudd_nhm11.core.models.Tenant;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Màn hình Lịch sử thuê phòng (dành cho các hợp đồng đã kết thúc / khách đã trả phòng).
 */
public class RentalHistoryActivity extends AppCompatActivity {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    private static final String ALL_BUILDINGS_KEY = "__ALL_BUILDINGS__";
    private static final String ALL_ROOMS_KEY = "__ALL_ROOMS__";
    private static final String ALL_ROOMS_CHIP_KEY = "__ALL_ROOMS_CHIP__";
    private static final String YEAR_ALL = "ALL";

    private ImageButton btnBackAdminTenants;
    private TextView tvCurrentBuildingLocator;
    private MaterialCardView btnAllSystemTenants;
    private TextView tvTotalTenantsBadge;

    private MaterialCardView cardStayingCount;
    private TextView tvStayingCount;
    private MaterialCardView cardLeftCount;
    private TextView tvLeftCount;

    private EditText etSearchTenant;
    private ChipGroup chipGroupRooms;
    private ChipGroup chipGroupYears;
    private Spinner spFilterBuilding;
    private Spinner spFilterRoom;

    private TextView tvTenantListHeading;
    private TextView tvTenantResultCount;
    private RecyclerView rvAdminTenants;
    private MaterialCardView cardEmptyTenants;
    private TextView tvEmptyTenants;

    private RentalHistoryAdapter adapter;
    private TenantContractFirestoreRepository repository;

    private final List<Tenant> allTenants = new ArrayList<>();
    private final List<RentalHistory> allHistories = new ArrayList<>();
    private final List<RentalHistoryAdapter.TenantHistoryRow> allRows = new ArrayList<>();
    private final List<RentalHistoryAdapter.TenantHistoryRow> completedHistoryRows = new ArrayList<>();
    private final List<RentalHistoryAdapter.TenantHistoryRow> filteredRows = new ArrayList<>();

    private final List<String> buildingKeys = new ArrayList<>();
    private final List<String> buildingLabels = new ArrayList<>();
    private final List<String> roomKeys = new ArrayList<>();
    private final List<String> roomLabels = new ArrayList<>();
    private final List<String> roomChipRoomNames = new ArrayList<>();

    private String initialBuildingId;
    private String initialBuildingName;
    private String initialRoomId;
    private String initialRoomName;
    private String initialTenantId;
    private boolean isAdmin;

    private int yearCurrent;
    private int yearPrev1;
    private int yearPrev2;

    private String selectedBuildingKey = ALL_BUILDINGS_KEY;
    private String selectedRoomKey = ALL_ROOMS_KEY;
    private String selectedRoomChipName = ALL_ROOMS_CHIP_KEY;
    private String selectedYearFilter = YEAR_ALL;
    private String currentSearchQuery = "";
    private boolean isUpdatingSpinners = false;
    private boolean isUpdatingChips = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rental_history);

        repository = new TenantContractFirestoreRepository();

        readIntentArgs();
        bindViews();
        setupRecyclerView();
        setupListeners();
        loadRentalHistoryData();
    }

    private void readIntentArgs() {
        Intent intent = getIntent();
        if (intent == null) return;

        initialBuildingId = intent.getStringExtra(IntentsKey.EXTRA_BUILDING_ID);
        initialBuildingName = intent.getStringExtra(IntentsKey.EXTRA_BUILDING_NAME);
        initialRoomId = intent.getStringExtra(IntentsKey.EXTRA_ROOM_ID);
        initialRoomName = intent.getStringExtra(IntentsKey.EXTRA_ROOM_NAME);
        initialTenantId = intent.getStringExtra(IntentsKey.EXTRA_TENANT_ID);
        isAdmin = intent.getBooleanExtra(IntentsKey.EXTRA_IS_ADMIN, false);

        if (initialBuildingId != null && !initialBuildingId.trim().isEmpty()) {
            selectedBuildingKey = initialBuildingId.trim();
        }
        if (initialRoomId != null && !initialRoomId.trim().isEmpty()) {
            selectedRoomKey = initialRoomId.trim();
        }
    }

    private void bindViews() {
        btnBackAdminTenants = findViewById(R.id.btnBackAdminTenants);
        tvCurrentBuildingLocator = findViewById(R.id.tvCurrentBuildingLocator);
        btnAllSystemTenants = findViewById(R.id.btnAllSystemTenants);
        tvTotalTenantsBadge = findViewById(R.id.tvTotalTenantsBadge);

        cardStayingCount = findViewById(R.id.cardStayingCount);
        tvStayingCount = findViewById(R.id.tvStayingCount);
        cardLeftCount = findViewById(R.id.cardLeftCount);
        tvLeftCount = findViewById(R.id.tvLeftCount);

        etSearchTenant = findViewById(R.id.etSearchTenant);
        chipGroupRooms = findViewById(R.id.chipGroupRooms);
        chipGroupYears = findViewById(R.id.chipGroupYears);

        spFilterBuilding = findViewById(R.id.spFilterBuilding);
        spFilterRoom = findViewById(R.id.spFilterRoom);

        tvTenantListHeading = findViewById(R.id.tvTenantListHeading);
        tvTenantResultCount = findViewById(R.id.tvTenantResultCount);
        rvAdminTenants = findViewById(R.id.rvAdminTenants);
        cardEmptyTenants = findViewById(R.id.cardEmptyTenants);
        tvEmptyTenants = findViewById(R.id.tvEmptyTenants);

        updateRecentYearChips();
        enforceBoldOnExistingChips(chipGroupRooms);
        enforceBoldOnExistingChips(chipGroupYears);
    }

    private void updateRecentYearChips() {
        int currentYear = Calendar.getInstance(Locale.getDefault()).get(Calendar.YEAR);
        yearCurrent = currentYear;
        yearPrev1 = currentYear - 1;
        yearPrev2 = currentYear - 2;

        Chip chip0 = findViewById(R.id.chipYear2024);
        Chip chip1 = findViewById(R.id.chipYear2023);
        Chip chip2 = findViewById(R.id.chipYearPrev);

        if (chip0 != null) {
            chip0.setText(String.valueOf(yearCurrent));
            chip0.setTag(String.valueOf(yearCurrent));
        }
        if (chip1 != null) {
            chip1.setText(String.valueOf(yearPrev1));
            chip1.setTag(String.valueOf(yearPrev1));
        }
        if (chip2 != null) {
            chip2.setText(String.valueOf(yearPrev2));
            chip2.setTag(String.valueOf(yearPrev2));
        }
    }

    private void setupRecyclerView() {
        rvAdminTenants.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RentalHistoryAdapter(filteredRows, this::openTenantHistoryDetailDialog);
        rvAdminTenants.setAdapter(adapter);
    }

    private void setupListeners() {
        btnBackAdminTenants.setOnClickListener(v -> finish());

        btnAllSystemTenants.setOnClickListener(v -> {
            selectedBuildingKey = ALL_BUILDINGS_KEY;
            selectedRoomKey = ALL_ROOMS_KEY;
            selectedRoomChipName = ALL_ROOMS_CHIP_KEY;
            selectedYearFilter = YEAR_ALL;
            initialBuildingName = null;
            initialRoomName = null;
            populateBuildingSpinner();
            populateRoomSpinner();
            rebuildRoomChips();
            selectYearChip(YEAR_ALL);
            updateLocatorHeader();
            applyFilters();
        });

        cardStayingCount.setOnClickListener(v -> {
            selectedYearFilter = YEAR_ALL;
            selectYearChip(YEAR_ALL);
            applyFilters();
        });

        cardLeftCount.setOnClickListener(v -> {
            selectedRoomChipName = ALL_ROOMS_CHIP_KEY;
            selectedRoomKey = ALL_ROOMS_KEY;
            rebuildRoomChips();
            applyFilters();
        });

        chipGroupRooms.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (isUpdatingChips) return;
            if (checkedIds.isEmpty()) {
                selectedRoomChipName = ALL_ROOMS_CHIP_KEY;
                rebuildRoomChips();
                applyFilters();
                return;
            }
            int checkedId = checkedIds.get(0);
            int index = group.indexOfChild(group.findViewById(checkedId));
            if (index >= 0 && index < roomChipRoomNames.size()) {
                selectedRoomChipName = roomChipRoomNames.get(index);
                updateRoomChipVisuals();
                applyFilters();
            }
        });

        chipGroupYears.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (isUpdatingChips) return;
            if (checkedIds.isEmpty()) {
                selectedYearFilter = YEAR_ALL;
                selectYearChip(YEAR_ALL);
                applyFilters();
                return;
            }
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chipYear2024) {
                selectedYearFilter = String.valueOf(yearCurrent);
            } else if (checkedId == R.id.chipYear2023) {
                selectedYearFilter = String.valueOf(yearPrev1);
            } else if (checkedId == R.id.chipYearPrev) {
                selectedYearFilter = String.valueOf(yearPrev2);
            } else {
                selectedYearFilter = YEAR_ALL;
            }
            updateYearChipVisuals();
            applyFilters();
        });

        etSearchTenant.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentSearchQuery = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                applyFilters();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        spFilterBuilding.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (isUpdatingSpinners) return;
                if (position >= 0 && position < buildingKeys.size()) {
                    selectedBuildingKey = buildingKeys.get(position);
                    selectedRoomKey = ALL_ROOMS_KEY;
                    selectedRoomChipName = ALL_ROOMS_CHIP_KEY;
                    populateRoomSpinner();
                    rebuildRoomChips();
                    updateLocatorHeader();
                    applyFilters();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        spFilterRoom.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (isUpdatingSpinners) return;
                if (position >= 0 && position < roomKeys.size()) {
                    selectedRoomKey = roomKeys.get(position);
                    updateLocatorHeader();
                    applyFilters();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void loadRentalHistoryData() {
        DialogUtils.showLoadingDialog(this, "Đang tải lịch sử thuê phòng...");

        SessionManager sessionManager = new SessionManager(this);
        boolean adminRole = sessionManager.isAdmin();
        isAdmin = adminRole;
        String currentUserId = sessionManager.getCurrentUserId();
        if (TextUtils.isEmpty(currentUserId)) {
            currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : "";
        }

        if (TextUtils.isEmpty(currentUserId)) {
            DialogUtils.dismissLoadingDialog();
            bindDataToUi(new ArrayList<>(), new ArrayList<>());
            return;
        }

        Query buildingQuery = adminRole
                ? FirebaseHelper.getFirestore().collection(FirestoreCollections.BUILDINGS).whereEqualTo("createdBy", currentUserId)
                : FirebaseHelper.getFirestore().collection(FirestoreCollections.BUILDINGS).whereArrayContains("employeeIds", currentUserId);

        buildingQuery.get().addOnSuccessListener(buildingSnap -> {
            List<String> userBuildingIds = new ArrayList<>();
            for (DocumentSnapshot doc : buildingSnap.getDocuments()) {
                userBuildingIds.add(doc.getId());
            }

            if (userBuildingIds.isEmpty()) {
                DialogUtils.dismissLoadingDialog();
                bindDataToUi(new ArrayList<>(), new ArrayList<>());
                return;
            }

            List<List<String>> chunks = partitionList(userBuildingIds, 10);
            List<RentalHistory> loadedHistories = new ArrayList<>();
            AtomicInteger doneChunks = new AtomicInteger(0);

            for (List<String> chunk : chunks) {
                FirebaseHelper.getFirestore()
                        .collection(TenantContractFirestoreRepository.COLLECTION_RENTAL_HISTORIES)
                        .whereIn("buildingId", chunk)
                        .get()
                        .addOnSuccessListener(historyQuery -> {
                            for (QueryDocumentSnapshot doc : historyQuery) {
                                RentalHistory h = doc.toObject(RentalHistory.class);
                                if (h == null) continue;
                                if (h.getHistoryId() == null || h.getHistoryId().trim().isEmpty()) {
                                    h.setHistoryId(doc.getId());
                                }
                                synchronized (loadedHistories) {
                                    loadedHistories.add(h);
                                }
                            }

                            if (doneChunks.incrementAndGet() == chunks.size()) {
                                repository.fetchTenants(null, new BillingFirestoreRepository.DataCallback<List<Tenant>>() {
                                    @Override
                                    public void onSuccess(List<Tenant> tenants) {
                                        DialogUtils.dismissLoadingDialog();
                                        bindDataToUi(tenants != null ? tenants : new ArrayList<>(), loadedHistories);
                                    }

                                    @Override
                                    public void onError(Exception e) {
                                        DialogUtils.dismissLoadingDialog();
                                        bindDataToUi(new ArrayList<>(), loadedHistories);
                                    }
                                });
                            }
                        })
                        .addOnFailureListener(e -> {
                            if (doneChunks.incrementAndGet() == chunks.size()) {
                                DialogUtils.dismissLoadingDialog();
                                bindDataToUi(new ArrayList<>(), loadedHistories);
                            }
                        });
            }
        }).addOnFailureListener(e -> {
            DialogUtils.dismissLoadingDialog();
            bindDataToUi(new ArrayList<>(), new ArrayList<>());
        });
    }

    private <T> List<List<T>> partitionList(List<T> list, int size) {
        List<List<T>> partitions = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size) {
            partitions.add(list.subList(i, Math.min(i + size, list.size())));
        }
        return partitions;
    }

    public void bindDataToUi(@NonNull List<Tenant> tenants, @NonNull List<RentalHistory> histories) {
        allTenants.clear();
        allTenants.addAll(tenants);

        allHistories.clear();
        allHistories.addAll(histories);

        Map<String, Tenant> tenantById = new LinkedHashMap<>();
        for (Tenant t : allTenants) {
            if (t != null && t.getTenantId() != null) {
                tenantById.put(t.getTenantId(), t);
            }
        }

        Map<String, List<RentalHistory>> completedByTenant = new LinkedHashMap<>();
        for (RentalHistory h : allHistories) {
            if (h == null || !isCompletedContract(h)) continue;
            String key = h.getTenantId() != null ? h.getTenantId() : ("__HIST_" + h.getHistoryId());
            completedByTenant.computeIfAbsent(key, k -> new ArrayList<>()).add(h);
        }

        allRows.clear();
        completedHistoryRows.clear();

        for (Map.Entry<String, List<RentalHistory>> entry : completedByTenant.entrySet()) {
            List<RentalHistory> tenantCompletedHistories = entry.getValue();
            for (RentalHistory item : tenantCompletedHistories) {
                Tenant tenant = tenantById.get(item.getTenantId());
                if (tenant == null) {
                    tenant = buildFallbackTenant(item);
                }
                RentalHistoryAdapter.TenantHistoryRow row =
                        new RentalHistoryAdapter.TenantHistoryRow(tenant, item, tenantCompletedHistories);
                allRows.add(row);
                completedHistoryRows.add(row);
            }
        }

        populateBuildingSpinner();
        populateRoomSpinner();
        rebuildRoomChips();
        updateRecentYearChips();
        selectYearChip(selectedYearFilter);
        updateLocatorHeader();
        applyFilters();

        if (initialTenantId != null && !initialTenantId.trim().isEmpty()) {
            for (RentalHistoryAdapter.TenantHistoryRow row : completedHistoryRows) {
                if (initialTenantId.equals(row.getTenant().getTenantId())) {
                    openTenantHistoryDetailDialog(row);
                    break;
                }
            }
        }
    }

    private boolean isCompletedContract(@NonNull RentalHistory history) {
        if (history.getStatus() != null && !history.getStatus().trim().isEmpty()) {
            return !STATUS_ACTIVE.equalsIgnoreCase(history.getStatus().trim());
        }
        return history.getCheckOutDate() != null;
    }

    private Tenant buildFallbackTenant(RentalHistory h) {
        Tenant t = new Tenant();
        t.setTenantId(h.getTenantId());
        t.setFullName(h.getTenantName());
        t.setStatus(STATUS_INACTIVE);
        return t;
    }

    private void populateBuildingSpinner() {
        isUpdatingSpinners = true;
        buildingKeys.clear();
        buildingLabels.clear();

        buildingKeys.add(ALL_BUILDINGS_KEY);
        buildingLabels.add("Tất cả tòa nhà");

        Map<String, String> buildingMap = new LinkedHashMap<>();
        for (RentalHistory h : allHistories) {
            if (h == null || !isCompletedContract(h)) continue;
            if (h.getBuildingId() != null && !h.getBuildingId().trim().isEmpty()) {
                String label = (h.getBuildingName() != null && !h.getBuildingName().trim().isEmpty())
                        ? h.getBuildingName().trim()
                        : h.getBuildingId().trim();
                buildingMap.put(h.getBuildingId().trim(), label);
            }
        }

        if (initialBuildingId != null && !buildingMap.containsKey(initialBuildingId)) {
            buildingMap.put(initialBuildingId,
                    (initialBuildingName != null && !initialBuildingName.isEmpty())
                            ? initialBuildingName : initialBuildingId);
        }

        int selectedIndex = 0;
        int idx = 1;
        for (Map.Entry<String, String> entry : buildingMap.entrySet()) {
            buildingKeys.add(entry.getKey());
            buildingLabels.add(entry.getValue());
            if (entry.getKey().equals(selectedBuildingKey)) {
                selectedIndex = idx;
            }
            idx++;
        }

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, buildingLabels);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spFilterBuilding.setAdapter(spinnerAdapter);
        spFilterBuilding.setSelection(selectedIndex, false);
        selectedBuildingKey = buildingKeys.get(selectedIndex);
        isUpdatingSpinners = false;
    }

    private void populateRoomSpinner() {
        isUpdatingSpinners = true;
        roomKeys.clear();
        roomLabels.clear();

        roomKeys.add(ALL_ROOMS_KEY);
        roomLabels.add("Tất cả phòng");

        Map<String, String> roomMap = new LinkedHashMap<>();
        for (RentalHistory h : allHistories) {
            if (h == null || !isCompletedContract(h)) continue;
            boolean matchBuilding = ALL_BUILDINGS_KEY.equals(selectedBuildingKey)
                    || selectedBuildingKey.equals(h.getBuildingId());
            if (!matchBuilding) continue;

            if (h.getRoomId() != null && !h.getRoomId().trim().isEmpty()) {
                String label = (h.getRoomName() != null && !h.getRoomName().trim().isEmpty())
                        ? h.getRoomName().trim()
                        : h.getRoomId().trim();
                roomMap.put(h.getRoomId().trim(), label);
            }
        }

        if (initialRoomId != null && !roomMap.containsKey(initialRoomId)) {
            roomMap.put(initialRoomId,
                    (initialRoomName != null && !initialRoomName.isEmpty())
                            ? initialRoomName : initialRoomId);
        }

        int selectedIndex = 0;
        int idx = 1;
        for (Map.Entry<String, String> entry : roomMap.entrySet()) {
            roomKeys.add(entry.getKey());
            roomLabels.add(entry.getValue());
            if (entry.getKey().equals(selectedRoomKey)) {
                selectedIndex = idx;
            }
            idx++;
        }

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, roomLabels);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spFilterRoom.setAdapter(spinnerAdapter);
        spFilterRoom.setSelection(selectedIndex, false);
        selectedRoomKey = roomKeys.get(selectedIndex);
        isUpdatingSpinners = false;
    }

    private void rebuildRoomChips() {
        isUpdatingChips = true;
        chipGroupRooms.removeAllViews();
        roomChipRoomNames.clear();

        List<RentalHistoryAdapter.TenantHistoryRow> buildingScopedRows = new ArrayList<>();
        Map<String, Integer> countByRoom = new LinkedHashMap<>();

        for (RentalHistoryAdapter.TenantHistoryRow row : completedHistoryRows) {
            RentalHistory h = row.getPrimaryHistory();
            String bId = h != null ? h.getBuildingId() : null;
            boolean matchBuilding = ALL_BUILDINGS_KEY.equals(selectedBuildingKey)
                    || selectedBuildingKey.equals(bId);
            if (!matchBuilding) continue;

            buildingScopedRows.add(row);
            String rName = (h != null && h.getRoomName() != null && !h.getRoomName().trim().isEmpty())
                    ? h.getRoomName().trim()
                    : "Chưa rõ";
            Integer current = countByRoom.get(rName);
            countByRoom.put(rName, (current != null ? current : 0) + 1);
        }

        addFilterChip(chipGroupRooms, ALL_ROOMS_CHIP_KEY,
                "Tất cả phòng (" + buildingScopedRows.size() + ")",
                ALL_ROOMS_CHIP_KEY.equals(selectedRoomChipName));
        roomChipRoomNames.add(ALL_ROOMS_CHIP_KEY);

        boolean matchedAnyRoom = ALL_ROOMS_CHIP_KEY.equals(selectedRoomChipName);
        for (Map.Entry<String, Integer> entry : countByRoom.entrySet()) {
            String rName = entry.getKey();
            int count = entry.getValue();
            boolean checked = rName.equals(selectedRoomChipName);
            if (checked) matchedAnyRoom = true;
            addFilterChip(chipGroupRooms, rName, rName + " (" + count + ")", checked);
            roomChipRoomNames.add(rName);
        }

        if (!matchedAnyRoom) {
            selectedRoomChipName = ALL_ROOMS_CHIP_KEY;
            if (chipGroupRooms.getChildCount() > 0) {
                ((Chip) chipGroupRooms.getChildAt(0)).setChecked(true);
            }
        }

        updateRoomChipVisuals();
        isUpdatingChips = false;
    }

    private void addFilterChip(@NonNull ChipGroup group,
                               @NonNull String tag,
                               @NonNull String text,
                               boolean checked) {
        Chip chip = new Chip(this);
        chip.setTag(tag);
        chip.setText(text);
        chip.setCheckable(true);
        chip.setChecked(checked);
        chip.setCheckedIcon(null);
        chip.setChipIconVisible(false);
        chip.setChipCornerRadius(20f * getResources().getDisplayMetrics().density);
        chip.setMinHeight((int) (40f * getResources().getDisplayMetrics().density));
        chip.setTextSize(13f);
        chip.setTypeface(chip.getTypeface(), Typeface.BOLD);
        group.addView(chip);
    }

    private void updateRoomChipVisuals() {
        for (int i = 0; i < chipGroupRooms.getChildCount(); i++) {
            View child = chipGroupRooms.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                styleChipBold(chip, chip.isChecked());
            }
        }
    }

    private void selectYearChip(@NonNull String yearKey) {
        isUpdatingChips = true;
        selectedYearFilter = yearKey;
        int targetId = R.id.chipYearAll;
        if (String.valueOf(yearCurrent).equals(yearKey)) {
            targetId = R.id.chipYear2024;
        } else if (String.valueOf(yearPrev1).equals(yearKey)) {
            targetId = R.id.chipYear2023;
        } else if (String.valueOf(yearPrev2).equals(yearKey)) {
            targetId = R.id.chipYearPrev;
        }
        chipGroupYears.check(targetId);
        updateYearChipVisuals();
        isUpdatingChips = false;
    }

    private void updateYearChipVisuals() {
        for (int i = 0; i < chipGroupYears.getChildCount(); i++) {
            View child = chipGroupYears.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                styleChipBold(chip, chip.isChecked());
            }
        }
    }

    private void styleChipBold(@NonNull Chip chip, boolean selected) {
        chip.setTypeface(chip.getTypeface(), Typeface.BOLD);
        if (selected) {
            chip.setChipBackgroundColorResource(R.color.primary);
            chip.setTextColor(getResources().getColor(R.color.surface, getTheme()));
            chip.setChipStrokeWidth(0f);
        } else {
            chip.setChipBackgroundColorResource(R.color.surface);
            chip.setTextColor(getResources().getColor(R.color.text_primary, getTheme()));
            chip.setChipStrokeColorResource(R.color.primary_container);
            chip.setChipStrokeWidth(1f * getResources().getDisplayMetrics().density);
        }
    }

    private void enforceBoldOnExistingChips(@NonNull ChipGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                styleChipBold(chip, chip.isChecked());
            }
        }
    }

    private void updateLocatorHeader() {
        String buildingText;
        if (ALL_BUILDINGS_KEY.equals(selectedBuildingKey)) {
            buildingText = "TOÀN HỆ THỐNG";
        } else {
            int idx = buildingKeys.indexOf(selectedBuildingKey);
            buildingText = (idx > 0 && idx < buildingLabels.size())
                    ? buildingLabels.get(idx).toUpperCase(Locale.ROOT)
                    : selectedBuildingKey.toUpperCase(Locale.ROOT);
        }

        if (!ALL_ROOMS_KEY.equals(selectedRoomKey)) {
            int rIdx = roomKeys.indexOf(selectedRoomKey);
            String roomText = (rIdx > 0 && rIdx < roomLabels.size())
                    ? roomLabels.get(rIdx) : selectedRoomKey;
            tvCurrentBuildingLocator.setText("ĐỊNH VỊ • " + buildingText + " • " + roomText);
        } else {
            tvCurrentBuildingLocator.setText("ĐỊNH VỊ • " + buildingText);
        }

        tvTotalTenantsBadge.setText(isAdmin ? "Admin • Toàn hệ thống" : "Toàn hệ thống");
    }

    private void applyFilters() {
        int activeContractsCount = 0;
        int completedContractsCount = 0;

        for (RentalHistory h : allHistories) {
            if (h == null) continue;
            boolean matchBuilding = ALL_BUILDINGS_KEY.equals(selectedBuildingKey)
                    || selectedBuildingKey.equals(h.getBuildingId());
            boolean matchRoomSpinner = ALL_ROOMS_KEY.equals(selectedRoomKey)
                    || selectedRoomKey.equals(h.getRoomId());
            if (matchBuilding && matchRoomSpinner) {
                if (STATUS_ACTIVE.equalsIgnoreCase(h.getStatus())) {
                    activeContractsCount++;
                } else {
                    completedContractsCount++;
                }
            }
        }

        int totalContractsCount = activeContractsCount + completedContractsCount;
        tvStayingCount.setText(String.valueOf(totalContractsCount));
        tvLeftCount.setText(String.valueOf(completedContractsCount));

        filteredRows.clear();
        for (RentalHistoryAdapter.TenantHistoryRow row : completedHistoryRows) {
            RentalHistory h = row.getPrimaryHistory();
            if (h == null || !isCompletedContract(h)) continue;

            boolean matchBuilding = ALL_BUILDINGS_KEY.equals(selectedBuildingKey)
                    || selectedBuildingKey.equals(h.getBuildingId());
            if (!matchBuilding) continue;

            boolean matchRoomSpinner = ALL_ROOMS_KEY.equals(selectedRoomKey)
                    || selectedRoomKey.equals(h.getRoomId());
            if (!matchRoomSpinner) continue;

            boolean matchRoomChip = ALL_ROOMS_CHIP_KEY.equals(selectedRoomChipName)
                    || (h.getRoomName() != null && selectedRoomChipName.equalsIgnoreCase(h.getRoomName().trim()));
            if (!matchRoomChip) continue;

            if (!matchesYearFilter(h, selectedYearFilter)) continue;

            if (!currentSearchQuery.isEmpty() && !row.matchesQuery(currentSearchQuery)) {
                continue;
            }

            filteredRows.add(row);
        }

        if (tvTenantListHeading != null) {
            tvTenantListHeading.setText("Lịch Sử Thuê Theo Phòng (Đã kết thúc)");
        }
        adapter.notifyDataSetChanged();
        tvTenantResultCount.setText("Hiển thị: " + filteredRows.size());

        boolean isEmpty = filteredRows.isEmpty();
        cardEmptyTenants.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rvAdminTenants.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    private boolean matchesYearFilter(@NonNull RentalHistory history, @NonNull String yearFilter) {
        if (YEAR_ALL.equals(yearFilter)) return true;
        Timestamp targetTs = history.getCheckOutDate() != null ? history.getCheckOutDate() : history.getCheckInDate();
        if (targetTs == null || targetTs.toDate() == null) return false;

        Calendar cal = Calendar.getInstance(Locale.getDefault());
        cal.setTime(targetTs.toDate());
        int year = cal.get(Calendar.YEAR);
        return String.valueOf(year).equals(yearFilter);
    }

    private void openTenantHistoryDetailDialog(@NonNull RentalHistoryAdapter.TenantHistoryRow row) {
        RentalHistoryDetailDialog dialog = RentalHistoryDetailDialog.newInstance(
                row.getTenant(),
                row.getPrimaryHistory(),
                row.getStayHistories()
        );
        dialog.show(getSupportFragmentManager(), "RentalHistoryDetailDialog");
    }

    public static Intent createIntent(AppCompatActivity source,
                                      String buildingId,
                                      String buildingName,
                                      String roomId,
                                      String roomName,
                                      String tenantId,
                                      boolean isAdmin) {
        Intent intent = new Intent(source, RentalHistoryActivity.class);
        if (buildingId != null) intent.putExtra(IntentsKey.EXTRA_BUILDING_ID, buildingId);
        if (buildingName != null) intent.putExtra(IntentsKey.EXTRA_BUILDING_NAME, buildingName);
        if (roomId != null) intent.putExtra(IntentsKey.EXTRA_ROOM_ID, roomId);
        if (roomName != null) intent.putExtra(IntentsKey.EXTRA_ROOM_NAME, roomName);
        if (tenantId != null) intent.putExtra(IntentsKey.EXTRA_TENANT_ID, tenantId);
        intent.putExtra(IntentsKey.EXTRA_IS_ADMIN, isAdmin);
        return intent;
    }

    @NonNull
    public static String formatTimestampDate(@Nullable Timestamp timestamp) {
        if (timestamp == null || timestamp.toDate() == null) return "";
        return FormatUtils.formatDate(timestamp.toDate().getTime());
    }
}