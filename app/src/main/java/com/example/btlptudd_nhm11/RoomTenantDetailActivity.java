package com.example.btlptudd_nhm11;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.BillingFirestoreRepository;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.firebase.TenantContractFirestoreRepository;
import com.example.btlptudd_nhm11.core.models.Building;
import com.example.btlptudd_nhm11.core.models.Contract;
import com.example.btlptudd_nhm11.core.models.Invoice;
import com.example.btlptudd_nhm11.core.models.PriceConfig;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.models.ServiceItem;
import com.example.btlptudd_nhm11.core.models.Tenant;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.example.btlptudd_nhm11.ui.tenants.RentalHistoryActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.text.NumberFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class RoomTenantDetailActivity extends AppCompatActivity {

    public static final String STATUS_VACANT = "VACANT";
    public static final String STATUS_OCCUPIED = "OCCUPIED";
    public static final String STATUS_MAINTENANCE = "MAINTENANCE";
    public static final String EXTRA_TENANT_LIST = "EXTRA_TENANT_LIST";

    private static final int MAX_OCCUPANTS = 6;
    private static final int[] EXTENSION_MONTH_OPTIONS = {3, 6, 12, 24};

    // Header & Banner
    private TextView tvBrandTitle;
    private TextView tvBrandSubtitle;
    private TextView tvTopStatusBadge;
    private MaterialCardView btnTopProfile;
    private MaterialCardView btnBackScreen;
    private TextView tvRoomAvailabilityBadge;
    private TextView tvScreenMainTitle;
    private TextView tvBuildingAddress;

    // Room Info
    private TextView tvFloorBadge;
    private MaterialCardView cardRoomInfo;
    private TextView tvRoomCodeBadge;
    private TextView tvRoomTypeName;
    private ImageView ivRoomIllustration;
    private TextView tvRoomDescription;
    private TextView tvRoomArea;
    private TextView tvRoomStructureNote;
    private TextView tvRoomRentPrice;
    private TextView tvRoomDeposit;
    private TextView tvRoomDepositNote;
    private TextView tvElectricRate;
    private TextView tvWaterRate;
    private TextView tvWifiCleaningRate;
    private TextView tvParkingRate;

    // Tenant Form Section
    private LinearLayout layoutTenantFormSection;
    private TextView tvTenantSectionHeader;
    private ImageView ivAddTenantHeaderIcon;
    private MaterialCardView cardOccupantCounter;
    private TextView btnDecreaseOccupants;
    private TextView tvOccupantCount;
    private TextView btnIncreaseOccupants;

    private MaterialCardView cardPrimaryTenant;
    private RadioButton rbPrimaryContractSigner;
    private EditText etPrimaryFullName;
    private EditText etPrimaryPhone;
    private MaterialCardView btnCallPrimaryPhone;
    private EditText etPrimaryIdNumber;
    private TextView tvPrimaryVneidBadge;
    private EditText etPrimaryLicensePlate;

    private LinearLayout layoutExtraRoommatesContainer;

    private MaterialCardView cardRoommateTwo;
    private CheckBox cbRoommateTwoContractSigner;
    private TextView btnRemoveRoommateTwo;
    private EditText etRoommateTwoName;
    private EditText etRoommateTwoPhone;
    private MaterialCardView btnCallRoommateTwo;
    private EditText etRoommateTwoId;
    private TextView tvRoommateTwoVneidBadge;
    private EditText etRoommateTwoPlate;

    private MaterialButton btnAddRoommate;
    private MaterialCardView cardContractAndNote;
    private EditText etContractDuration;
    private EditText etHandoverNote;

    // Room Detail Extras
    private LinearLayout layoutRoomDetailExtras;
    private MaterialCardView cardRecentInvoices;
    private LinearLayout layoutRecentInvoicesList;
    private LinearLayout layoutContractActions;
    private MaterialButton btnExtendContract;
    private MaterialButton btnEndContract;

    // Primary Save Button
    private MaterialButton btnSaveTenantInfo;

    // Dynamic Extra Roommates (#3..#6)
    private final List<ExtraRoommateHolder> extraRoommateHolders = new ArrayList<>();

    // Repositories & Utils
    private final FirebaseFirestore db = FirebaseHelper.getFirestore();
    private final TenantContractFirestoreRepository tenantContractRepo = new TenantContractFirestoreRepository();
    private final RoomDetailDataHelper dataHelper = new RoomDetailDataHelper();
    private final NumberFormat numberFormat = NumberFormat.getInstance(new Locale("vi", "VN"));
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", new Locale("vi", "VN"));
    private SessionManager sessionManager;

    private boolean isAddTenantMode = false;
    private boolean isAdmin = true;

    private Building building;
    private Room room;
    private PriceConfig priceConfig;
    private Contract currentContract;
    private final List<Tenant> tenants = new ArrayList<>();
    private final List<Invoice> recentInvoices = new ArrayList<>();

    private String handoverNote = "";
    private int occupantCount = 1;
    private boolean showRoommateTwoCard = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_room_tenant_detail);

        sessionManager = new SessionManager(this);
        initModelsDefault();
        initViews();
        readIntentArgs();
        setupListeners();
        renderAllUi();
        dataHelper.loadScreenDataFromFirestore();
    }

    private void initModelsDefault() {
        building = new Building();
        building.buildingId = "";
        building.buildingName = "";
        building.address = "";

        room = new Room();
        room.roomId = "";
        room.buildingId = "";
        room.roomName = "";
        room.floor = 1;
        room.area = 0.0;
        room.roomPrice = 0.0;
        room.deposit = 0.0;
        room.status = STATUS_VACANT;
        room.description = "";

        priceConfig = new PriceConfig();
        priceConfig.priceConfigId = "";
        priceConfig.buildingId = "";
        priceConfig.defaultRoomPrice = 0.0;
        priceConfig.defaultDeposit = 0.0;
        priceConfig.electricityPrice = 0.0;
        priceConfig.waterPrice = 0.0;
        priceConfig.defaultContractMonths = 12;

        currentContract = new Contract();
        currentContract.contractId = "";
        currentContract.roomId = "";
        currentContract.buildingId = "";
        currentContract.roomPrice = 0.0;
        currentContract.deposit = 0.0;
        currentContract.status = "ACTIVE";
        currentContract.startDate = new Timestamp(new Date());
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.MONTH, priceConfig.defaultContractMonths > 0 ? priceConfig.defaultContractMonths : 12);
        currentContract.endDate = new Timestamp(cal.getTime());

        isAddTenantMode = false;
    }

    private void initViews() {
        tvBrandTitle = findViewById(R.id.tvBrandTitle);
        tvBrandSubtitle = findViewById(R.id.tvBrandSubtitle);
        tvTopStatusBadge = findViewById(R.id.tvTopStatusBadge);
        btnTopProfile = findViewById(R.id.btnTopProfile);
        btnBackScreen = findViewById(R.id.btnBackScreen);
        tvRoomAvailabilityBadge = findViewById(R.id.tvRoomAvailabilityBadge);
        tvScreenMainTitle = findViewById(R.id.tvScreenMainTitle);
        tvBuildingAddress = findViewById(R.id.tvBuildingAddress);

        tvFloorBadge = findViewById(R.id.tvFloorBadge);
        cardRoomInfo = findViewById(R.id.cardRoomInfo);
        tvRoomCodeBadge = findViewById(R.id.tvRoomCodeBadge);
        tvRoomTypeName = findViewById(R.id.tvRoomTypeName);
        ivRoomIllustration = findViewById(R.id.ivRoomIllustration);
        tvRoomDescription = findViewById(R.id.tvRoomDescription);
        tvRoomArea = findViewById(R.id.tvRoomArea);
        tvRoomStructureNote = findViewById(R.id.tvRoomStructureNote);
        tvRoomRentPrice = findViewById(R.id.tvRoomRentPrice);
        tvRoomDeposit = findViewById(R.id.tvRoomDeposit);
        tvRoomDepositNote = findViewById(R.id.tvRoomDepositNote);
        tvElectricRate = findViewById(R.id.tvElectricRate);
        tvWaterRate = findViewById(R.id.tvWaterRate);
        tvWifiCleaningRate = findViewById(R.id.tvWifiCleaningRate);
        tvParkingRate = findViewById(R.id.tvParkingRate);

        layoutTenantFormSection = findViewById(R.id.layoutTenantFormSection);
        tvTenantSectionHeader = findViewById(R.id.tvTenantSectionHeader);
        ivAddTenantHeaderIcon = findViewById(R.id.ivAddTenantHeaderIcon);
        cardOccupantCounter = findViewById(R.id.cardOccupantCounter);
        btnDecreaseOccupants = findViewById(R.id.btnDecreaseOccupants);
        tvOccupantCount = findViewById(R.id.tvOccupantCount);
        btnIncreaseOccupants = findViewById(R.id.btnIncreaseOccupants);

        cardPrimaryTenant = findViewById(R.id.cardPrimaryTenant);
        rbPrimaryContractSigner = findViewById(R.id.rbPrimaryContractSigner);
        etPrimaryFullName = findViewById(R.id.etPrimaryFullName);
        etPrimaryPhone = findViewById(R.id.etPrimaryPhone);
        btnCallPrimaryPhone = findViewById(R.id.btnCallPrimaryPhone);
        etPrimaryIdNumber = findViewById(R.id.etPrimaryIdNumber);
        tvPrimaryVneidBadge = findViewById(R.id.tvPrimaryVneidBadge);
        etPrimaryLicensePlate = findViewById(R.id.etPrimaryLicensePlate);

        layoutExtraRoommatesContainer = findViewById(R.id.layoutExtraRoommatesContainer);

        cardRoommateTwo = findViewById(R.id.cardRoommateTwo);
        cbRoommateTwoContractSigner = findViewById(R.id.cbRoommateTwoContractSigner);
        btnRemoveRoommateTwo = findViewById(R.id.btnRemoveRoommateTwo);
        etRoommateTwoName = findViewById(R.id.etRoommateTwoName);
        etRoommateTwoPhone = findViewById(R.id.etRoommateTwoPhone);
        btnCallRoommateTwo = findViewById(R.id.btnCallRoommateTwo);
        etRoommateTwoId = findViewById(R.id.etRoommateTwoId);
        tvRoommateTwoVneidBadge = findViewById(R.id.tvRoommateTwoVneidBadge);
        etRoommateTwoPlate = findViewById(R.id.etRoommateTwoPlate);

        btnAddRoommate = findViewById(R.id.btnAddRoommate);
        cardContractAndNote = findViewById(R.id.cardContractAndNote);
        etContractDuration = findViewById(R.id.etContractDuration);
        etHandoverNote = findViewById(R.id.etHandoverNote);

        layoutRoomDetailExtras = findViewById(R.id.layoutRoomDetailExtras);
        cardRecentInvoices = findViewById(R.id.cardRecentInvoices);
        layoutRecentInvoicesList = findViewById(R.id.layoutRecentInvoicesList);
        layoutContractActions = findViewById(R.id.layoutContractActions);
        btnExtendContract = findViewById(R.id.btnExtendContract);
        btnEndContract = findViewById(R.id.btnEndContract);

        btnSaveTenantInfo = findViewById(R.id.btnSaveTenantInfo);
    }

    private void readIntentArgs() {
        Intent intent = getIntent();
        if (intent == null) {
            isAdmin = true;
            return;
        }

        isAddTenantMode = intent.getBooleanExtra(IntentsKey.EXTRA_IS_ADD_TENANT_MODE, false);

        if (intent.hasExtra(IntentsKey.EXTRA_IS_ADMIN)) {
            isAdmin = intent.getBooleanExtra(IntentsKey.EXTRA_IS_ADMIN, true);
        } else if (intent.hasExtra(IntentsKey.EXTRA_USER_ROLE)) {
            String role = intent.getStringExtra(IntentsKey.EXTRA_USER_ROLE);
            isAdmin = role != null && "ADMIN".equalsIgnoreCase(role.trim());
        } else {
            isAdmin = !sessionManager.isLoggedIn() || sessionManager.isAdmin();
        }

        String statusExtra = intent.getStringExtra(IntentsKey.EXTRA_ROOM_STATUS);
        if (!ValidationUtils.isEmpty(statusExtra)) {
            room.status = statusExtra.trim().toUpperCase(Locale.ROOT);
        } else if (isAddTenantMode) {
            room.status = STATUS_VACANT;
        }

        String rId = intent.getStringExtra(IntentsKey.EXTRA_ROOM_ID);
        if (!ValidationUtils.isEmpty(rId)) room.roomId = rId.trim();

        String rName = intent.getStringExtra(IntentsKey.EXTRA_ROOM_NAME);
        if (!ValidationUtils.isEmpty(rName)) room.roomName = rName.trim();

        String bId = intent.getStringExtra(IntentsKey.EXTRA_BUILDING_ID);
        if (!ValidationUtils.isEmpty(bId)) {
            building.buildingId = bId.trim();
            room.buildingId = bId.trim();
            priceConfig.buildingId = bId.trim();
        }

        String bName = intent.getStringExtra(IntentsKey.EXTRA_BUILDING_NAME);
        if (!ValidationUtils.isEmpty(bName)) building.buildingName = bName.trim();

        int floorExtra = intent.getIntExtra(IntentsKey.EXTRA_FLOOR_NUMBER, -1);
        if (floorExtra > 0) room.floor = floorExtra;

        double priceExtra = intent.getDoubleExtra(IntentsKey.EXTRA_ROOM_PRICE, -1);
        if (priceExtra > 0) room.roomPrice = priceExtra;

        double depositExtra = intent.getDoubleExtra(IntentsKey.EXTRA_DEPOSIT_AMOUNT, -1);
        if (depositExtra >= 0) room.deposit = depositExtra;

        String cId = intent.getStringExtra(IntentsKey.EXTRA_CONTRACT_ID);
        if (!ValidationUtils.isEmpty(cId)) {
            currentContract.contractId = cId.trim();
            room.currentContractId = cId.trim();
        }

        ArrayList<String> packedTenants = intent.getStringArrayListExtra(EXTRA_TENANT_LIST);
        if (packedTenants != null && !packedTenants.isEmpty()) {
            tenants.clear();
            for (int i = 0; i < packedTenants.size() && i < MAX_OCCUPANTS; i++) {
                String raw = packedTenants.get(i);
                if (ValidationUtils.isEmpty(raw)) continue;

                String[] parts = raw.split("\\|", -1);
                Tenant t = new Tenant();
                t.tenantId = parts.length > 0 && !ValidationUtils.isEmpty(parts[0])
                        ? parts[0].trim()
                        : ("T_" + room.roomId + "_" + (i + 1));
                t.fullName = parts.length > 1 ? parts[1].trim() : "";
                t.phone = parts.length > 2 ? parts[2].trim() : "";
                t.cccd = parts.length > 3 ? parts[3].trim() : "";
                t.licensePlate = parts.length > 4 ? parts[4].trim() : "";
                t.status = "ACTIVE";

                if (!ValidationUtils.isEmpty(t.fullName)
                        || !ValidationUtils.isEmpty(t.phone)
                        || !ValidationUtils.isEmpty(t.cccd)
                        || !ValidationUtils.isEmpty(t.licensePlate)) {
                    tenants.add(t);
                }
            }

            if (!tenants.isEmpty()) {
                currentContract.tenantId = tenants.get(0).tenantId;
                occupantCount = tenants.size();
                showRoommateTwoCard = tenants.size() >= 2;
                if (!isAddTenantMode && ValidationUtils.isEmpty(statusExtra)) {
                    room.status = STATUS_OCCUPIED;
                }
            }
            return;
        }

        String tId = intent.getStringExtra(IntentsKey.EXTRA_TENANT_ID);
        String tName = intent.getStringExtra(IntentsKey.EXTRA_TENANT_NAME);
        String tPhone = intent.getStringExtra(IntentsKey.EXTRA_TENANT_PHONE);

        if (!ValidationUtils.isEmpty(tId) || !ValidationUtils.isEmpty(tName) || !ValidationUtils.isEmpty(tPhone)) {
            Tenant primary = new Tenant();
            primary.tenantId = !ValidationUtils.isEmpty(tId) ? tId.trim() : ("T_" + room.roomId);
            primary.fullName = safeText(tName).trim();
            primary.phone = safeText(tPhone).trim();
            primary.status = "ACTIVE";
            tenants.clear();
            tenants.add(primary);
            currentContract.tenantId = primary.tenantId;
            if (!isAddTenantMode && ValidationUtils.isEmpty(statusExtra)) {
                room.status = STATUS_OCCUPIED;
            }
        }
    }

    private class RoomDetailDataHelper {

        void loadScreenDataFromFirestore() {
            if (TextUtils.isEmpty(room.roomId)) return;

            db.collection(FirestoreCollections.ROOMS)
                    .document(room.roomId)
                    .get()
                    .addOnSuccessListener(roomDoc -> {
                        if (roomDoc != null && roomDoc.exists()) {
                            Room fetchedRoom = roomDoc.toObject(Room.class);
                            if (fetchedRoom != null) {
                                if (TextUtils.isEmpty(fetchedRoom.roomId)) {
                                    fetchedRoom.roomId = roomDoc.getId();
                                }
                                if (!TextUtils.isEmpty(fetchedRoom.buildingId)) {
                                    building.buildingId = fetchedRoom.buildingId;
                                }
                                room = fetchedRoom;
                                if (isAddTenantMode) {
                                    room.status = STATUS_VACANT;
                                }
                            }
                        }

                        String bId = !TextUtils.isEmpty(room.buildingId) ? room.buildingId : building.buildingId;
                        fetchPriceConfigForBuilding(bId);
                        fetchBuildingInfo();
                        fetchContractTenantsAndInvoices();
                    })
                    .addOnFailureListener(e -> {
                        String bId = !TextUtils.isEmpty(room.buildingId) ? room.buildingId : building.buildingId;
                        fetchPriceConfigForBuilding(bId);
                        fetchBuildingInfo();
                        fetchContractTenantsAndInvoices();
                    });
        }

        private void fetchBuildingInfo() {
            String bId = !TextUtils.isEmpty(room.buildingId) ? room.buildingId : building.buildingId;
            if (TextUtils.isEmpty(bId)) return;

            db.collection(FirestoreCollections.BUILDINGS)
                    .document(bId)
                    .get()
                    .addOnSuccessListener(bDoc -> {
                        if (bDoc != null && bDoc.exists()) {
                            Building b = bDoc.toObject(Building.class);
                            if (b != null) {
                                if (TextUtils.isEmpty(b.buildingId)) b.buildingId = bDoc.getId();
                                building = b;
                                fetchPriceConfigForBuilding(b.buildingId);
                                renderAllUi();
                            }
                        }
                    });
        }

        private void fetchPriceConfigForBuilding(@Nullable String bId) {
            if (TextUtils.isEmpty(bId)) return;
            String targetBuildingId = bId.trim();

            db.collection(FirestoreCollections.PRICE_CONFIGS)
                    .whereEqualTo("buildingId", targetBuildingId)
                    .limit(1)
                    .get()
                    .addOnSuccessListener(query -> {
                        if (query == null || query.isEmpty()) return;

                        PriceConfig fetched = query.getDocuments().get(0).toObject(PriceConfig.class);
                        if (fetched == null) return;

                        priceConfig = fetched;

                        if (isAddTenantMode) {
                            if (priceConfig.defaultContractMonths > 0) {
                                Date start = currentContract.startDate != null
                                        ? currentContract.startDate.toDate()
                                        : new Date();
                                currentContract.startDate = new Timestamp(start);
                                currentContract.endDate = new Timestamp(
                                        addMonthsToTimestamp(currentContract.startDate, priceConfig.defaultContractMonths));
                            }
                            if (room.roomPrice <= 0 && priceConfig.defaultRoomPrice > 0) {
                                room.roomPrice = priceConfig.defaultRoomPrice;
                            }
                            if (room.deposit <= 0 && priceConfig.defaultDeposit > 0) {
                                room.deposit = priceConfig.defaultDeposit;
                            }
                        }

                        renderAllUi();
                    });
        }

        private void fetchContractTenantsAndInvoices() {
            if (isAddTenantMode) {
                tenants.clear();
                occupantCount = 1;
                showRoommateTwoCard = false;
                recentInvoices.clear();

                Date start = new Date();
                Calendar cal = Calendar.getInstance();
                cal.setTime(start);
                int months = priceConfig.defaultContractMonths > 0 ? priceConfig.defaultContractMonths : 12;
                cal.add(Calendar.MONTH, months);

                currentContract.startDate = new Timestamp(start);
                currentContract.endDate = new Timestamp(cal.getTime());
                currentContract.roomPrice = room.roomPrice > 0 ? room.roomPrice : priceConfig.defaultRoomPrice;
                currentContract.deposit = room.deposit >= 0 ? room.deposit : priceConfig.defaultDeposit;
                renderAllUi();
                return;
            }

            tenantContractRepo.fetchContractsByRoom(
                    room.roomId,
                    new BillingFirestoreRepository.DataCallback<List<Contract>>() {
                        @Override
                        public void onSuccess(List<Contract> contracts) {
                            Set<String> relatedTenantIds = new LinkedHashSet<>();
                            Contract activeContract = null;

                            if (contracts != null) {
                                for (Contract c : contracts) {
                                    if (c == null) continue;
                                    if (!TextUtils.isEmpty(c.tenantId)) {
                                        relatedTenantIds.add(c.tenantId.trim());
                                    }
                                    if (activeContract == null && "ACTIVE".equalsIgnoreCase(c.status)) {
                                        activeContract = c;
                                    }
                                }
                                if (activeContract == null && !contracts.isEmpty()) {
                                    activeContract = contracts.get(0);
                                }
                            }

                            if (activeContract != null) {
                                if (TextUtils.isEmpty(activeContract.contractId)) {
                                    activeContract.contractId = currentContract.contractId;
                                }
                                currentContract = activeContract;
                                if (!TextUtils.isEmpty(currentContract.tenantId)) {
                                    relatedTenantIds.add(currentContract.tenantId.trim());
                                }
                                if (currentContract.roomPrice > 0) {
                                    room.roomPrice = currentContract.roomPrice;
                                }
                                if (currentContract.deposit >= 0) {
                                    room.deposit = currentContract.deposit;
                                }
                                if (STATUS_OCCUPIED.equalsIgnoreCase(room.status) || "ACTIVE".equalsIgnoreCase(currentContract.status)) {
                                    room.status = STATUS_OCCUPIED;
                                }
                            }

                            for (Tenant existing : tenants) {
                                if (existing != null && !TextUtils.isEmpty(existing.tenantId)) {
                                    relatedTenantIds.add(existing.tenantId.trim());
                                }
                            }

                            fetchTenantsForRoom(relatedTenantIds);
                            fetchInvoicesForRoom();
                        }

                        @Override
                        public void onError(Exception e) {
                            Set<String> fallbackIds = new LinkedHashSet<>();
                            for (Tenant existing : tenants) {
                                if (existing != null && !TextUtils.isEmpty(existing.tenantId)) {
                                    fallbackIds.add(existing.tenantId.trim());
                                }
                            }
                            if (!TextUtils.isEmpty(currentContract.tenantId)) {
                                fallbackIds.add(currentContract.tenantId.trim());
                            }
                            fetchTenantsForRoom(fallbackIds);
                            fetchInvoicesForRoom();
                        }
                    }
            );
        }

        private void fetchTenantsForRoom(@NonNull Set<String> relatedTenantIds) {
            if (relatedTenantIds.isEmpty()) {
                renderAllUi();
                return;
            }

            tenantContractRepo.fetchTenants(
                    null,
                    new BillingFirestoreRepository.DataCallback<List<Tenant>>() {
                        @Override
                        public void onSuccess(List<Tenant> allFetched) {
                            if (allFetched == null || allFetched.isEmpty()) {
                                renderAllUi();
                                return;
                            }

                            List<Tenant> matched = new ArrayList<>();
                            for (Tenant t : allFetched) {
                                if (t == null || TextUtils.isEmpty(t.tenantId)) continue;
                                if (relatedTenantIds.contains(t.tenantId.trim())) {
                                    if (TextUtils.isEmpty(t.status) || !"INACTIVE".equalsIgnoreCase(t.status)) {
                                        matched.add(t);
                                    }
                                }
                            }

                            if (!matched.isEmpty()) {
                                tenants.clear();
                                tenants.addAll(matched);
                                occupantCount = Math.max(1, Math.min(MAX_OCCUPANTS, tenants.size()));
                                showRoommateTwoCard = tenants.size() >= 2;
                                if (TextUtils.isEmpty(currentContract.tenantId)) {
                                    currentContract.tenantId = tenants.get(0).tenantId;
                                }
                                if (TextUtils.isEmpty(handoverNote)) {
                                    handoverNote = "Đăng ký tạm trú " + String.format(Locale.getDefault(), "%02d", tenants.size())
                                            + " người. Đã bàn giao chìa khóa/thiết bị phòng theo biên bản.";
                                }
                            }
                            renderAllUi();
                        }

                        @Override
                        public void onError(Exception e) {
                            renderAllUi();
                        }
                    }
            );
        }

        private void fetchInvoicesForRoom() {
            if (TextUtils.isEmpty(room.roomId)) return;

            db.collection(FirestoreCollections.INVOICES)
                    .whereEqualTo("roomId", room.roomId)
                    .get()
                    .addOnSuccessListener(query -> {
                        List<Invoice> loaded = new ArrayList<>();
                        for (QueryDocumentSnapshot doc : query) {
                            Invoice inv = doc.toObject(Invoice.class);
                            if (inv != null) {
                                if (TextUtils.isEmpty(inv.invoiceId)) {
                                    inv.invoiceId = doc.getId();
                                }
                                loaded.add(inv);
                            }
                        }
                        if (!loaded.isEmpty()) {
                            recentInvoices.clear();
                            recentInvoices.addAll(loaded);
                            renderAllUi();
                        }
                    });
        }

        boolean validateAndBuildModels(@NonNull List<Tenant> outTenants) {
            String primaryName = etPrimaryFullName.getText().toString().trim();
            String primaryPhone = etPrimaryPhone.getText().toString().trim();
            String primaryId = etPrimaryIdNumber.getText().toString().trim();
            String primaryPlate = etPrimaryLicensePlate.getText().toString().trim();
            String durationText = etContractDuration.getText().toString().trim();
            String noteText = etHandoverNote.getText().toString().trim();

            if (ValidationUtils.isEmpty(primaryName)) {
                etPrimaryFullName.setError("Vui lòng nhập họ tên người thuê chính");
                etPrimaryFullName.requestFocus();
                return false;
            }
            if (!ValidationUtils.isValidPhone(primaryPhone)) {
                etPrimaryPhone.setError("Số điện thoại gồm 10 chữ số, bắt đầu bằng 0");
                etPrimaryPhone.requestFocus();
                return false;
            }
            if (!ValidationUtils.isEmpty(primaryId) && !ValidationUtils.isValidCCCD(primaryId)) {
                etPrimaryIdNumber.setError("Số CCCD gồm đúng 12 chữ số");
                etPrimaryIdNumber.requestFocus();
                return false;
            }

            List<Tenant> updatedTenants = new ArrayList<>();
            Tenant primary = !tenants.isEmpty() ? tenants.get(0) : new Tenant();
            if (ValidationUtils.isEmpty(primary.tenantId)) {
                primary.tenantId = "TNT_" + System.currentTimeMillis();
            }
            primary.fullName = primaryName;
            primary.phone = primaryPhone;
            primary.cccd = primaryId;
            primary.licensePlate = primaryPlate;
            primary.status = TenantContractFirestoreRepository.STATUS_ACTIVE;
            updatedTenants.add(primary);

            boolean allowSecondary = isAddTenantMode ? showRoommateTwoCard : (tenants.size() >= 2);
            if (allowSecondary) {
                String name2 = etRoommateTwoName.getText().toString().trim();
                String phone2 = etRoommateTwoPhone.getText().toString().trim();
                String id2 = etRoommateTwoId.getText().toString().trim();
                String plate2 = etRoommateTwoPlate.getText().toString().trim();

                if (!ValidationUtils.isEmpty(phone2) && !ValidationUtils.isValidPhone(phone2)) {
                    etRoommateTwoPhone.setError("SĐT người ở cùng gồm 10 số, bắt đầu bằng 0");
                    etRoommateTwoPhone.requestFocus();
                    return false;
                }
                if (!ValidationUtils.isEmpty(id2) && !ValidationUtils.isValidCCCD(id2)) {
                    etRoommateTwoId.setError("CCCD người ở cùng gồm đúng 12 chữ số");
                    etRoommateTwoId.requestFocus();
                    return false;
                }

                if (!ValidationUtils.isEmpty(name2) || !ValidationUtils.isEmpty(phone2) || !ValidationUtils.isEmpty(id2) || !ValidationUtils.isEmpty(plate2)) {
                    Tenant r2 = tenants.size() > 1 ? tenants.get(1) : new Tenant();
                    if (ValidationUtils.isEmpty(r2.tenantId)) {
                        r2.tenantId = "TNT2_" + System.currentTimeMillis();
                    }
                    r2.fullName = name2;
                    r2.phone = phone2;
                    r2.cccd = id2;
                    r2.licensePlate = plate2;
                    r2.status = TenantContractFirestoreRepository.STATUS_ACTIVE;
                    updatedTenants.add(r2);
                }
            }

            for (int i = 0; i < extraRoommateHolders.size(); i++) {
                ExtraRoommateHolder h = extraRoommateHolders.get(i);
                String nameExtra = h.etName.getText().toString().trim();
                String phoneExtra = h.etPhone.getText().toString().trim();
                String idExtra = h.etId.getText().toString().trim();
                String plateExtra = h.etPlate.getText().toString().trim();

                if (!ValidationUtils.isEmpty(phoneExtra) && !ValidationUtils.isValidPhone(phoneExtra)) {
                    h.etPhone.setError("SĐT gồm 10 số, bắt đầu bằng 0");
                    h.etPhone.requestFocus();
                    return false;
                }
                if (!ValidationUtils.isEmpty(idExtra) && !ValidationUtils.isValidCCCD(idExtra)) {
                    h.etId.setError("CCCD gồm đúng 12 chữ số");
                    h.etId.requestFocus();
                    return false;
                }

                if (!ValidationUtils.isEmpty(nameExtra) || !ValidationUtils.isEmpty(phoneExtra) || !ValidationUtils.isEmpty(idExtra) || !ValidationUtils.isEmpty(plateExtra)) {
                    Tenant extra = tenants.size() > (i + 2) ? tenants.get(i + 2) : new Tenant();
                    if (ValidationUtils.isEmpty(extra.tenantId)) {
                        extra.tenantId = "TNTE_" + (i + 3) + "_" + System.currentTimeMillis();
                    }
                    extra.fullName = nameExtra;
                    extra.phone = phoneExtra;
                    extra.cccd = idExtra;
                    extra.licensePlate = plateExtra;
                    extra.status = TenantContractFirestoreRepository.STATUS_ACTIVE;
                    updatedTenants.add(extra);
                }
            }

            handoverNote = noteText;
            parseAndApplyContractDuration(durationText);

            if (TextUtils.isEmpty(currentContract.contractId)) {
                currentContract.contractId = "CTR_" + System.currentTimeMillis();
            }
            currentContract.tenantId = primary.tenantId;
            currentContract.roomId = room.roomId;
            currentContract.buildingId = building.buildingId;
            currentContract.roomPrice = room.roomPrice;
            currentContract.deposit = room.deposit;
            currentContract.status = TenantContractFirestoreRepository.STATUS_ACTIVE;

            outTenants.clear();
            outTenants.addAll(updatedTenants);
            return true;
        }

        void saveTenantAndContractToFirestore(@NonNull Runnable onSavedCallback) {
            List<Tenant> updatedTenants = new ArrayList<>();
            if (!validateAndBuildModels(updatedTenants) || updatedTenants.isEmpty()) {
                return;
            }

            boolean wasVacantOrNew = isAddTenantMode || !STATUS_OCCUPIED.equalsIgnoreCase(room.status);
            Tenant primary = updatedTenants.get(0);

            DialogUtils.showLoadingDialog(RoomTenantDetailActivity.this, "Đang lưu hồ sơ khách thuê...");

            if (wasVacantOrNew) {
                tenantContractRepo.createContractAndActivateRoom(
                        primary,
                        currentContract,
                        room.roomName,
                        building.buildingName,
                        new BillingFirestoreRepository.DataCallback<Contract>() {
                            @Override
                            public void onSuccess(Contract savedContract) {
                                saveAdditionalTenantsAndFinish(updatedTenants, savedContract, onSavedCallback);
                            }

                            @Override
                            public void onError(Exception e) {
                                DialogUtils.dismissLoadingDialog();
                                Toast.makeText(RoomTenantDetailActivity.this,
                                        "Lỗi lưu hợp đồng: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            }
                        }
                );
            } else {
                WriteBatch batch = db.batch();
                Timestamp now = Timestamp.now();

                for (Tenant t : updatedTenants) {
                    if (TextUtils.isEmpty(t.tenantId)) {
                        t.tenantId = "TNT_" + System.currentTimeMillis();
                    }
                    t.status = TenantContractFirestoreRepository.STATUS_ACTIVE;
                    batch.set(db.collection(FirestoreCollections.TENANTS).document(t.tenantId), t);
                }

                batch.set(db.collection(FirestoreCollections.CONTRACTS).document(currentContract.contractId), currentContract);

                Map<String, Object> roomUpdates = new HashMap<>();
                roomUpdates.put("status", STATUS_OCCUPIED);
                roomUpdates.put("currentContractId", currentContract.contractId);
                roomUpdates.put("updatedAt", now);
                batch.update(db.collection(FirestoreCollections.ROOMS).document(room.roomId), roomUpdates);

                batch.commit()
                        .addOnSuccessListener(unused -> {
                            DialogUtils.dismissLoadingDialog();
                            tenants.clear();
                            tenants.addAll(updatedTenants);
                            room.status = STATUS_OCCUPIED;
                            room.currentContractId = currentContract.contractId;
                            isAddTenantMode = false;
                            occupantCount = Math.max(1, tenants.size());
                            showRoommateTwoCard = tenants.size() >= 2;
                            onSavedCallback.run();
                        })
                        .addOnFailureListener(e -> {
                            DialogUtils.dismissLoadingDialog();
                            Toast.makeText(RoomTenantDetailActivity.this,
                                    "Lỗi cập nhật hồ sơ: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            }
        }

        private void saveAdditionalTenantsAndFinish(@NonNull List<Tenant> updatedTenants,
                                                    @NonNull Contract savedContract,
                                                    @NonNull Runnable onSavedCallback) {
            if (updatedTenants.size() <= 1) {
                DialogUtils.dismissLoadingDialog();
                currentContract = savedContract;
                tenants.clear();
                tenants.addAll(updatedTenants);
                room.status = STATUS_OCCUPIED;
                room.currentContractId = savedContract.contractId;
                isAddTenantMode = false;
                occupantCount = Math.max(1, tenants.size());
                showRoommateTwoCard = tenants.size() >= 2;
                onSavedCallback.run();
                return;
            }

            WriteBatch batch = db.batch();
            for (int i = 1; i < updatedTenants.size(); i++) {
                Tenant extra = updatedTenants.get(i);
                extra.status = TenantContractFirestoreRepository.STATUS_ACTIVE;
                batch.set(db.collection(FirestoreCollections.TENANTS).document(extra.tenantId), extra);
            }
            batch.commit()
                    .addOnSuccessListener(unused -> {
                        DialogUtils.dismissLoadingDialog();
                        currentContract = savedContract;
                        tenants.clear();
                        tenants.addAll(updatedTenants);
                        room.status = STATUS_OCCUPIED;
                        room.currentContractId = savedContract.contractId;
                        isAddTenantMode = false;
                        occupantCount = Math.max(1, tenants.size());
                        showRoommateTwoCard = tenants.size() >= 2;
                        onSavedCallback.run();
                    })
                    .addOnFailureListener(e -> {
                        DialogUtils.dismissLoadingDialog();
                        Toast.makeText(RoomTenantDetailActivity.this,
                                "Đã tạo hợp đồng nhưng lỗi lưu người ở cùng: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    });
        }

        void applyContractExtensionToFirestore(int monthsToAdd,
                                               String newEndDateStr,
                                               double newRentPrice,
                                               String extensionNote,
                                               @NonNull Runnable onExtendedCallback) {
            if (newRentPrice <= 0) {
                Toast.makeText(RoomTenantDetailActivity.this,
                        "Tiền phòng gia hạn phải lớn hơn 0", Toast.LENGTH_SHORT).show();
                return;
            }

            Date parsedEnd = parseDateStrict(newEndDateStr);
            String dateErr = validateExtensionEndDate(parsedEnd);
            if (dateErr != null) {
                Toast.makeText(RoomTenantDetailActivity.this, dateErr, Toast.LENGTH_SHORT).show();
                return;
            }

            Timestamp newEndTs = new Timestamp(parsedEnd);
            String updatedNote = handoverNote;
            if (!ValidationUtils.isEmpty(extensionNote)) {
                updatedNote = ValidationUtils.isEmpty(updatedNote)
                        ? extensionNote.trim()
                        : (updatedNote + "\n" + extensionNote.trim());
            }

            DialogUtils.showLoadingDialog(RoomTenantDetailActivity.this, "Đang gia hạn hợp đồng...");

            WriteBatch batch = db.batch();
            Timestamp now = Timestamp.now();
            String finalNote = updatedNote;

            if (!TextUtils.isEmpty(currentContract.contractId)) {
                Map<String, Object> contractUpdates = new HashMap<>();
                contractUpdates.put("endDate", newEndTs);
                contractUpdates.put("roomPrice", newRentPrice);
                contractUpdates.put("status", TenantContractFirestoreRepository.STATUS_ACTIVE);
                contractUpdates.put("updatedAt", now);
                batch.update(db.collection(FirestoreCollections.CONTRACTS).document(currentContract.contractId), contractUpdates);
            }

            if (!TextUtils.isEmpty(room.roomId)) {
                Map<String, Object> roomUpdates = new HashMap<>();
                roomUpdates.put("roomPrice", newRentPrice);
                roomUpdates.put("updatedAt", now);
                batch.update(db.collection(FirestoreCollections.ROOMS).document(room.roomId), roomUpdates);
            }

            batch.commit()
                    .addOnSuccessListener(unused -> {
                        DialogUtils.dismissLoadingDialog();
                        currentContract.endDate = newEndTs;
                        currentContract.status = TenantContractFirestoreRepository.STATUS_ACTIVE;
                        currentContract.roomPrice = newRentPrice;
                        room.roomPrice = newRentPrice;
                        room.status = STATUS_OCCUPIED;
                        handoverNote = finalNote;
                        isAddTenantMode = false;
                        onExtendedCallback.run();
                    })
                    .addOnFailureListener(e -> {
                        DialogUtils.dismissLoadingDialog();
                        Toast.makeText(RoomTenantDetailActivity.this,
                                "Lỗi gia hạn hợp đồng: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        }

        void terminateContractInFirestore(@NonNull Runnable onTerminatedCallback) {
            String primaryTenantId = !tenants.isEmpty() ? tenants.get(0).tenantId : currentContract.tenantId;
            DialogUtils.showLoadingDialog(RoomTenantDetailActivity.this, "Đang kết thúc hợp đồng...");

            tenantContractRepo.terminateContractAndVacateRoom(
                    currentContract.contractId,
                    room.roomId,
                    primaryTenantId,
                    "Kết thúc hợp đồng và trả phòng",
                    new BillingFirestoreRepository.DataCallback<Boolean>() {
                        @Override
                        public void onSuccess(Boolean result) {
                            DialogUtils.dismissLoadingDialog();
                            currentContract.status = TenantContractFirestoreRepository.STATUS_TERMINATED;
                            currentContract.actualEndDate = new Timestamp(new Date());

                            tenants.clear();
                            extraRoommateHolders.clear();
                            layoutExtraRoommatesContainer.removeAllViews();
                            showRoommateTwoCard = false;
                            occupantCount = 1;
                            handoverNote = "";
                            room.status = STATUS_VACANT;
                            room.currentContractId = null;
                            isAddTenantMode = false;
                            clearTenantInputs();
                            onTerminatedCallback.run();
                        }

                        @Override
                        public void onError(Exception e) {
                            DialogUtils.dismissLoadingDialog();
                            Toast.makeText(RoomTenantDetailActivity.this,
                                    "Lỗi kết thúc hợp đồng: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    }
            );
        }
    }
    private double findServicePriceByKeywords(@Nullable PriceConfig config, String... keywords) {
        if (config == null || config.services == null || config.services.isEmpty()) {
            return 0.0;
        }
        for (ServiceItem item : config.services) {
            if (item == null || !item.active) continue;
            String name = safeText(item.name).toLowerCase(Locale.ROOT);
            String unit = safeText(item.unit).toLowerCase(Locale.ROOT);

            for (String kw : keywords) {
                String k = kw.toLowerCase(Locale.ROOT);
                if (name.contains(k) || unit.contains(k)) {
                    return Math.max(0.0, item.price);
                }
            }
        }
        return 0.0;
    }
    private void renderAllUi() {
        boolean isOccupied = STATUS_OCCUPIED.equals(room.status);

        String displayRoom = formatRoomCode(room.roomName);
        String cleanRoomNumber = displayRoom.replace("P.", "").trim();
        String displayBuilding = !ValidationUtils.isEmpty(building.buildingName) ? building.buildingName : building.buildingId;

        tvBrandTitle.setText(displayRoom);
        tvBrandSubtitle.setText(!ValidationUtils.isEmpty(displayBuilding) ? displayBuilding + " • CozyKey" : "CozyKey Manager");
        tvTopStatusBadge.setText(isAdmin ? "Quản trị" : "Nhân viên");

        if (isAddTenantMode) {
            tvScreenMainTitle.setText("Thêm Khách Thuê " + displayRoom);
        } else {
            tvScreenMainTitle.setText("Chi Tiết Phòng " + cleanRoomNumber);
        }

        String addressLine = !ValidationUtils.isEmpty(displayBuilding) && !ValidationUtils.isEmpty(building.address)
                ? displayBuilding + " – " + building.address
                : (!ValidationUtils.isEmpty(building.address) ? building.address : displayBuilding);
        tvBuildingAddress.setText(addressLine);

        if (isOccupied) {
            tvRoomAvailabilityBadge.setText("• Đang Thuê");
            tvRoomAvailabilityBadge.setBackgroundResource(R.drawable.bg_status_success);
            tvRoomAvailabilityBadge.setTextColor(ContextCompat.getColor(this, R.color.primary));
        } else if (STATUS_MAINTENANCE.equals(room.status)) {
            tvRoomAvailabilityBadge.setText("• Đang Bảo Trì");
            tvRoomAvailabilityBadge.setBackgroundResource(R.drawable.bg_status_warning);
            tvRoomAvailabilityBadge.setTextColor(ContextCompat.getColor(this, R.color.warning));
        } else {
            tvRoomAvailabilityBadge.setText("• Còn Trống");
            tvRoomAvailabilityBadge.setBackgroundResource(R.drawable.bg_pill_secondary);
            tvRoomAvailabilityBadge.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }

        tvFloorBadge.setText("Tầng " + Math.max(1, room.floor));
        tvRoomCodeBadge.setText(displayRoom);
        tvRoomTypeName.setText(!ValidationUtils.isEmpty(room.roomName) ? "Phòng " + cleanRoomNumber : "Phòng tiêu chuẩn");
        tvRoomDescription.setText(safeText(room.description));
        tvRoomArea.setText(formatArea(room.area));
        tvRoomStructureNote.setText("Khép kín");

        double effectiveRoomPrice = room.roomPrice > 0 ? room.roomPrice : priceConfig.defaultRoomPrice;
        double effectiveDeposit = room.deposit > 0 ? room.deposit : priceConfig.defaultDeposit;
        tvRoomRentPrice.setText(formatShortMillion(effectiveRoomPrice));
        tvRoomDeposit.setText(formatShortMillion(effectiveDeposit));
        if (isAddTenantMode || !isOccupied) {
            tvRoomDepositNote.setText(effectiveDeposit > 0 ? "Chưa nộp" : "Không cọc");
        } else {
            tvRoomDepositNote.setText(effectiveDeposit > 0 ? "Đã nộp" : "Không cọc");
        }

        double electricRate = priceConfig.electricityPrice > 0 ? priceConfig.electricityPrice : 0.0;
        double waterRate = priceConfig.waterPrice > 0 ? priceConfig.waterPrice : 0.0;
        double wifiCleaningRate = findServicePriceByKeywords(
                priceConfig, "wifi", "internet", "vệ sinh", "rác", "dịch vụ");
        double parkingRate = findServicePriceByKeywords(
                priceConfig, "xe", "gửi xe", "đỗ xe");

        tvElectricRate.setText(FormatUtils.formatCurrency(electricRate) + "/kWh");
        tvWaterRate.setText(FormatUtils.formatCurrency(waterRate) + "/m³");
        tvWifiCleaningRate.setText(FormatUtils.formatCurrency(wifiCleaningRate) + "/th");
        tvParkingRate.setText(FormatUtils.formatCurrency(parkingRate) + "/th");

        if (isAddTenantMode) {
            layoutTenantFormSection.setVisibility(View.VISIBLE);
            tvTenantSectionHeader.setText("HỒ SƠ KHÁCH THUÊ MỚI");
            ivAddTenantHeaderIcon.setVisibility(View.VISIBLE);
            layoutRoomDetailExtras.setVisibility(View.GONE);
            cardRecentInvoices.setVisibility(View.GONE);
            layoutContractActions.setVisibility(View.GONE);
            btnSaveTenantInfo.setVisibility(View.VISIBLE);
            btnSaveTenantInfo.setText("✓ Lưu thông tin khách thuê");
        } else if (isOccupied) {
            layoutTenantFormSection.setVisibility(View.VISIBLE);
            tvTenantSectionHeader.setText("HỒ SƠ KHÁCH THUÊ HIỆN TẠI");
            ivAddTenantHeaderIcon.setVisibility(View.GONE);
            layoutRoomDetailExtras.setVisibility(View.VISIBLE);
            cardRecentInvoices.setVisibility(View.VISIBLE);
            layoutContractActions.setVisibility(View.VISIBLE);
            btnExtendContract.setVisibility(View.VISIBLE);
            btnEndContract.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
            btnSaveTenantInfo.setVisibility(View.VISIBLE);
            btnSaveTenantInfo.setText("✓ Lưu thông tin");
        } else {
            layoutTenantFormSection.setVisibility(View.GONE);
            layoutRoomDetailExtras.setVisibility(View.GONE);
            cardRecentInvoices.setVisibility(View.GONE);
            layoutContractActions.setVisibility(View.GONE);
            btnSaveTenantInfo.setVisibility(View.GONE);
        }

        if (layoutTenantFormSection.getVisibility() == View.VISIBLE) {
            bindTenantFormValues();
        }
        if (cardRecentInvoices.getVisibility() == View.VISIBLE) {
            bindRecentInvoices();
        }
    }

    private void clearTenantInputs() {
        etPrimaryFullName.setText("");
        etPrimaryPhone.setText("");
        etPrimaryIdNumber.setText("");
        etPrimaryLicensePlate.setText("");
        rbPrimaryContractSigner.setChecked(true);

        etRoommateTwoName.setText("");
        etRoommateTwoPhone.setText("");
        etRoommateTwoId.setText("");
        etRoommateTwoPlate.setText("");
        cbRoommateTwoContractSigner.setChecked(false);

        etContractDuration.setText("");
        etHandoverNote.setText("");
    }

    private void bindTenantFormValues() {
        boolean allowManageOccupants = isAddTenantMode;

        cardOccupantCounter.setVisibility(allowManageOccupants ? View.VISIBLE : View.GONE);
        btnRemoveRoommateTwo.setVisibility(allowManageOccupants ? View.VISIBLE : View.GONE);

        int displayCount = allowManageOccupants
                ? Math.max(1, Math.min(MAX_OCCUPANTS, occupantCount))
                : Math.max(1, Math.min(MAX_OCCUPANTS, tenants.size()));
        tvOccupantCount.setText(displayCount + " người");

        Tenant primary = !tenants.isEmpty() ? tenants.get(0) : null;
        if (primary != null) {
            etPrimaryFullName.setText(safeText(primary.fullName));
            etPrimaryPhone.setText(safeText(primary.phone));
            etPrimaryIdNumber.setText(safeText(primary.cccd));
            etPrimaryLicensePlate.setText(safeText(primary.licensePlate));
            rbPrimaryContractSigner.setChecked(true);
        } else if (TextUtils.isEmpty(etPrimaryFullName.getText())) {
            rbPrimaryContractSigner.setChecked(true);
        }

        boolean shouldShowSecond = allowManageOccupants ? showRoommateTwoCard : (tenants.size() >= 2);
        cardRoommateTwo.setVisibility(shouldShowSecond ? View.VISIBLE : View.GONE);
        if (shouldShowSecond) {
            Tenant second = tenants.size() > 1 ? tenants.get(1) : null;
            if (second != null) {
                etRoommateTwoName.setText(safeText(second.fullName));
                etRoommateTwoPhone.setText(safeText(second.phone));
                etRoommateTwoId.setText(safeText(second.cccd));
                etRoommateTwoPlate.setText(safeText(second.licensePlate));
            }
        }

        syncExtraRoommateCards(allowManageOccupants, shouldShowSecond, displayCount);

        String startStr = formatTimestamp(currentContract.startDate);
        String endStr = formatTimestamp(currentContract.endDate);
        if (!ValidationUtils.isEmpty(startStr) && !ValidationUtils.isEmpty(endStr)) {
            etContractDuration.setText(startStr + " - " + endStr);
        }
        etHandoverNote.setText(safeText(handoverNote));

        if (!allowManageOccupants) {
            btnAddRoommate.setVisibility(View.GONE);
        } else {
            int totalVisiblePeople = 1 + (showRoommateTwoCard ? 1 : 0) + extraRoommateHolders.size();
            btnAddRoommate.setVisibility(totalVisiblePeople < MAX_OCCUPANTS ? View.VISIBLE : View.GONE);
        }
    }

    private void syncExtraRoommateCards(boolean allowManageOccupants, boolean shouldShowSecond, int displayCount) {
        int desiredExtraCount = Math.max(0, displayCount - (shouldShowSecond ? 2 : 1));
        while (extraRoommateHolders.size() > desiredExtraCount) {
            int lastIdx = extraRoommateHolders.size() - 1;
            ExtraRoommateHolder removed = extraRoommateHolders.remove(lastIdx);
            layoutExtraRoommatesContainer.removeView(removed.itemView);
        }
        while (extraRoommateHolders.size() < desiredExtraCount) {
            int personNumber = 1 + (shouldShowSecond ? 1 : 0) + extraRoommateHolders.size() + 1;
            Tenant prefill = tenants.size() > (personNumber - 1) ? tenants.get(personNumber - 1) : null;
            addExtraRoommateCardView(personNumber, prefill);
        }
        for (int i = 0; i < extraRoommateHolders.size(); i++) {
            int personNumber = 1 + (shouldShowSecond ? 1 : 0) + i + 1;
            ExtraRoommateHolder holder = extraRoommateHolders.get(i);
            holder.tvBadge.setText("Khách #" + personNumber);
            holder.btnRemove.setVisibility(allowManageOccupants ? View.VISIBLE : View.GONE);

            int targetIndex = i;
            holder.btnRemove.setOnClickListener(v -> {
                if (!isAddTenantMode) return;
                if (targetIndex >= 0 && targetIndex < extraRoommateHolders.size()) {
                    ExtraRoommateHolder removed = extraRoommateHolders.remove(targetIndex);
                    layoutExtraRoommatesContainer.removeView(removed.itemView);
                    occupantCount = Math.max(1, occupantCount - 1);
                    bindTenantFormValues();
                }
            });
        }
    }

    private void addExtraRoommateCardView(int personNumber, @Nullable Tenant existing) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.topMargin = dpToPx(12);
        card.setLayoutParams(cardParams);
        card.setRadius(dpToPx(14));
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(14);
        inner.setPadding(pad, pad, pad, pad);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvBadge = new TextView(this);
        tvBadge.setText("Khách #" + personNumber);
        tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tvBadge.setTextColor(ContextCompat.getColor(this, R.color.primary));
        tvBadge.setBackgroundResource(R.drawable.bg_pill_secondary);
        tvBadge.setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4));

        TextView tvTitle = new TextView(this);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.setMarginStart(dpToPx(8));
        tvTitle.setLayoutParams(titleParams);
        tvTitle.setText("Người ở cùng");
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        tvTitle.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        tvTitle.setTypeface(tvTitle.getTypeface(), Typeface.BOLD);

        CheckBox cbSigner = new CheckBox(this);
        cbSigner.setText("Ký HĐ");
        cbSigner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        cbSigner.setButtonTintList(ContextCompat.getColorStateList(this, R.color.primary));

        TextView btnRemove = new TextView(this);
        LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(dpToPx(28), dpToPx(28));
        removeParams.setMarginStart(dpToPx(6));
        btnRemove.setLayoutParams(removeParams);
        btnRemove.setGravity(Gravity.CENTER);
        btnRemove.setText("×");
        btnRemove.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        btnRemove.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        btnRemove.setBackgroundResource(R.drawable.bg_pill_secondary);

        headerRow.addView(tvBadge);
        headerRow.addView(tvTitle);
        headerRow.addView(cbSigner);
        headerRow.addView(btnRemove);

        EditText etName = createStyledInput(
                "Nhập họ và tên người ở cùng...",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText etPhone = createStyledInput("Nhập số điện thoại...", InputType.TYPE_CLASS_PHONE);
        EditText etId = createStyledInput("Nhập 12 số CCCD / VNeID...", InputType.TYPE_CLASS_NUMBER);
        EditText etPlate = createStyledInput(
                "VD: 29-H1 889.99 (Loại xe)...",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);

        if (existing != null) {
            etName.setText(safeText(existing.fullName));
            etPhone.setText(safeText(existing.phone));
            etId.setText(safeText(existing.cccd));
            etPlate.setText(safeText(existing.licensePlate));
        }

        inner.addView(headerRow);
        inner.addView(createFieldLabel("Họ và tên khách thuê"));
        inner.addView(etName);
        inner.addView(createFieldLabel("Số điện thoại liên hệ"));
        inner.addView(etPhone);
        inner.addView(createFieldLabel("Số CCCD / Định danh cá nhân"));
        inner.addView(etId);
        inner.addView(createFieldLabel("Biển số phương tiện đăng ký"));
        inner.addView(etPlate);

        card.addView(inner);
        layoutExtraRoommatesContainer.addView(card);

        ExtraRoommateHolder holder = new ExtraRoommateHolder();
        holder.itemView = card;
        holder.tvBadge = tvBadge;
        holder.cbSigner = cbSigner;
        holder.btnRemove = btnRemove;
        holder.etName = etName;
        holder.etPhone = etPhone;
        holder.etId = etId;
        holder.etPlate = etPlate;
        extraRoommateHolders.add(holder);
    }

    private TextView createFieldLabel(String text) {
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dpToPx(10);
        tv.setLayoutParams(lp);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        tv.setTypeface(tv.getTypeface(), Typeface.BOLD);
        return tv;
    }

    private EditText createStyledInput(String hint, int inputType) {
        EditText et = new EditText(this, null, 0, R.style.Widget_CozyKey_Input);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dpToPx(6);
        et.setLayoutParams(lp);
        et.setHint(hint);
        et.setInputType(inputType);
        return et;
    }

    private void bindRecentInvoices() {
        layoutRecentInvoicesList.removeAllViews();
        if (recentInvoices.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("Chưa có hóa đơn gần đây cho phòng này.");
            tvEmpty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            tvEmpty.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            layoutRecentInvoicesList.addView(tvEmpty);
            return;
        }

        for (int i = 0; i < recentInvoices.size(); i++) {
            Invoice item = recentInvoices.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            if (i > 0) {
                row.setPadding(0, dpToPx(8), 0, 0);
            }

            LinearLayout leftCol = new LinearLayout(this);
            leftCol.setOrientation(LinearLayout.VERTICAL);
            leftCol.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            boolean isPaid = "PAID".equalsIgnoreCase(safeText(item.status));
            String periodText = (item.month > 0 && item.year > 0)
                    ? String.format(Locale.getDefault(), "Kỳ Tháng %02d/%d", item.month, item.year)
                    : safeText(item.invoiceId);

            TextView tvCode = new TextView(this);
            tvCode.setText(periodText + " • " + (isPaid ? "Đã thanh toán" : "Chưa thanh toán"));
            tvCode.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            tvCode.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvCode.setTypeface(tvCode.getTypeface(), Typeface.BOLD);

            TextView tvSub = new TextView(this);
            tvSub.setText("Điện " + FormatUtils.formatCurrency(item.electricAmount)
                    + " • Nước " + FormatUtils.formatCurrency(item.waterAmount));
            tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            tvSub.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));

            leftCol.addView(tvCode);
            leftCol.addView(tvSub);

            TextView tvAmount = new TextView(this);
            tvAmount.setText(FormatUtils.formatCurrency(item.totalAmount));
            tvAmount.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            tvAmount.setTextColor(ContextCompat.getColor(this, isPaid ? R.color.primary : R.color.error));
            tvAmount.setTypeface(tvAmount.getTypeface(), Typeface.BOLD);

            row.addView(leftCol);
            row.addView(tvAmount);
            layoutRecentInvoicesList.addView(row);
        }
    }

    private void openRentalHistoryScreen() {
        String primaryTenantId = !tenants.isEmpty() ? tenants.get(0).tenantId : currentContract.tenantId;
        Intent historyIntent = RentalHistoryActivity.createIntent(
                this,
                building.buildingId,
                building.buildingName,
                room.roomId,
                room.roomName,
                primaryTenantId,
                isAdmin
        );
        startActivity(historyIntent);
    }

    private void setupListeners() {
        btnBackScreen.setOnClickListener(v -> finish());

        btnTopProfile.setOnClickListener(v ->
                Toast.makeText(this, "Tài khoản: " + (isAdmin ? "Quản trị viên" : "Nhân viên"), Toast.LENGTH_SHORT).show());

        btnDecreaseOccupants.setOnClickListener(v -> {
            if (!isAddTenantMode) return;
            if (occupantCount > 1) {
                occupantCount--;
                if (occupantCount == 1) {
                    showRoommateTwoCard = false;
                }
                bindTenantFormValues();
            }
        });

        btnIncreaseOccupants.setOnClickListener(v -> {
            if (!isAddTenantMode) return;
            if (occupantCount < MAX_OCCUPANTS) {
                occupantCount++;
                if (occupantCount >= 2) {
                    showRoommateTwoCard = true;
                }
                bindTenantFormValues();
            }
        });

        btnAddRoommate.setOnClickListener(v -> {
            if (!isAddTenantMode) return;
            int totalVisible = 1 + (showRoommateTwoCard ? 1 : 0) + extraRoommateHolders.size();
            if (!showRoommateTwoCard) {
                showRoommateTwoCard = true;
                occupantCount = Math.max(occupantCount, 2);
            } else if (totalVisible < MAX_OCCUPANTS) {
                occupantCount = Math.max(occupantCount, totalVisible + 1);
            }
            bindTenantFormValues();
        });

        btnRemoveRoommateTwo.setOnClickListener(v -> {
            if (!isAddTenantMode) return;
            showRoommateTwoCard = false;
            etRoommateTwoName.setText("");
            etRoommateTwoPhone.setText("");
            etRoommateTwoId.setText("");
            etRoommateTwoPlate.setText("");
            cbRoommateTwoContractSigner.setChecked(false);
            occupantCount = Math.max(1, 1 + extraRoommateHolders.size());
            bindTenantFormValues();
        });

        btnCallPrimaryPhone.setOnClickListener(v -> dialPhone(etPrimaryPhone.getText().toString().trim()));
        btnCallRoommateTwo.setOnClickListener(v -> dialPhone(etRoommateTwoPhone.getText().toString().trim()));

        etContractDuration.setOnClickListener(v -> openStartDatePicker());

        btnExtendContract.setOnClickListener(v -> openExtendContractDialog());

        btnEndContract.setOnClickListener(v ->
                DialogUtils.showConfirmDialog(
                        this,
                        "Kết thúc hợp đồng thuê",
                        "Xác nhận kết thúc hợp đồng hiện tại và chuyển " + formatRoomCode(room.roomName) + " về trạng thái Trống?",
                        () -> dataHelper.terminateContractInFirestore(() -> {
                            Intent result = new Intent();
                            result.putExtra(IntentsKey.EXTRA_ROOM_ID, room.roomId);
                            result.putExtra(IntentsKey.EXTRA_ROOM_STATUS, STATUS_VACANT);
                            result.putStringArrayListExtra(EXTRA_TENANT_LIST, new ArrayList<>());
                            setResult(RESULT_OK, result);
                            renderAllUi();
                            Toast.makeText(this, "Đã kết thúc hợp đồng, phòng hiện đang trống", Toast.LENGTH_SHORT).show();
                            openRentalHistoryScreen();
                        })
                )
        );

        btnSaveTenantInfo.setOnClickListener(v -> dataHelper.saveTenantAndContractToFirestore(() -> {
            Intent result = new Intent();
            result.putExtra(IntentsKey.EXTRA_ROOM_ID, room.roomId);
            result.putExtra(IntentsKey.EXTRA_ROOM_NAME, room.roomName);
            result.putExtra(IntentsKey.EXTRA_ROOM_STATUS, room.status);
            result.putExtra(IntentsKey.EXTRA_CONTRACT_ID, currentContract.contractId);
            if (!tenants.isEmpty()) {
                result.putExtra(IntentsKey.EXTRA_TENANT_ID, tenants.get(0).tenantId);
                result.putExtra(IntentsKey.EXTRA_TENANT_NAME, tenants.get(0).fullName);
                result.putExtra(IntentsKey.EXTRA_TENANT_PHONE, tenants.get(0).phone);
            }
            result.putStringArrayListExtra(EXTRA_TENANT_LIST, buildPackedTenantList());
            setResult(RESULT_OK, result);
            renderAllUi();
            Toast.makeText(this, "Đã lưu hồ sơ khách thuê cho " + formatRoomCode(room.roomName), Toast.LENGTH_SHORT).show();
        }));
    }

    private ArrayList<String> buildPackedTenantList() {
        ArrayList<String> packed = new ArrayList<>();
        for (Tenant t : tenants) {
            packed.add(safeText(t.tenantId)
                    + "|" + safeText(t.fullName)
                    + "|" + safeText(t.phone)
                    + "|" + safeText(t.cccd)
                    + "|" + safeText(t.licensePlate));
        }
        return packed;
    }

    private void openStartDatePicker() {
        Date baseDate = currentContract.startDate != null ? currentContract.startDate.toDate() : new Date();
        Calendar cal = Calendar.getInstance();
        cal.setTime(baseDate);

        new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar startCal = Calendar.getInstance();
                    startCal.set(year, month, dayOfMonth, 0, 0, 0);

                    Calendar endCal = Calendar.getInstance();
                    endCal.set(year, month, dayOfMonth, 23, 59, 59);
                    int months = priceConfig.defaultContractMonths > 0 ? priceConfig.defaultContractMonths : 12;
                    endCal.add(Calendar.MONTH, months);

                    currentContract.startDate = new Timestamp(startCal.getTime());
                    currentContract.endDate = new Timestamp(endCal.getTime());
                    etContractDuration.setText(formatTimestamp(currentContract.startDate) + " - " + formatTimestamp(currentContract.endDate));
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    private void openExtendContractDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_extend_contract, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        View btnClose = dialogView.findViewById(R.id.btnCloseExtendDialog);
        TextView tvSubtitle = dialogView.findViewById(R.id.tvExtendRoomTenantSubtitle);
        TextView tvExpiryBadge = dialogView.findViewById(R.id.tvContractExpiryStatusBadge);
        TextView tvCurrentRange = dialogView.findViewById(R.id.tvCurrentContractRange);
        TextView tvCurrentRent = dialogView.findViewById(R.id.tvCurrentRentSummary);
        TextView tvCurrentDeposit = dialogView.findViewById(R.id.tvCurrentDepositSummary);

        MaterialCardView cardSelectedTerm = dialogView.findViewById(R.id.cardSelectedExtensionPeriod);
        TextView tvSelectedTerm = dialogView.findViewById(R.id.tvSelectedExtensionTerm);
        TextView tvAdminTermNote = dialogView.findViewById(R.id.tvAdminDefaultTermNote);

        MaterialCardView cardProjectedEnd = dialogView.findViewById(R.id.cardProjectedEndDate);
        TextView tvProjectedEnd = dialogView.findViewById(R.id.tvProjectedEndDate);
        TextView tvAddedBadge = dialogView.findViewById(R.id.tvAddedDurationBadge);
        TextView tvAdminConfigHint = dialogView.findViewById(R.id.tvAdminConfigHint);

        EditText etNewRent = dialogView.findViewById(R.id.etNewRentPrice);
        MaterialCardView btnKeepOldRent = dialogView.findViewById(R.id.btnKeepOldRentPrice);
        EditText etNote = dialogView.findViewById(R.id.etExtensionNote);

        MaterialButton btnCancel = dialogView.findViewById(R.id.btnCancelExtend);
        MaterialButton btnConfirm = dialogView.findViewById(R.id.btnConfirmExtend);

        String primaryTenantName = !tenants.isEmpty() && !ValidationUtils.isEmpty(tenants.get(0).fullName)
                ? tenants.get(0).fullName
                : etPrimaryFullName.getText().toString().trim();
        if (ValidationUtils.isEmpty(primaryTenantName)) {
            primaryTenantName = "Khách thuê hiện tại";
        }

        String currentStartStr = formatTimestamp(currentContract.startDate);
        String currentEndStr = formatTimestamp(currentContract.endDate);

        if (tvSubtitle != null) {
            tvSubtitle.setText(formatRoomCode(room.roomName) + " • Khách thuê: " + primaryTenantName);
        }
        if (tvExpiryBadge != null) {
            tvExpiryBadge.setText("Hợp đồng " + safeText(currentContract.contractId));
        }
        if (tvCurrentRange != null) {
            tvCurrentRange.setText(currentStartStr + " - " + currentEndStr);
        }
        if (tvCurrentRent != null) {
            tvCurrentRent.setText(FormatUtils.formatCurrency(room.roomPrice) + "/th");
        }
        if (tvCurrentDeposit != null) {
            tvCurrentDeposit.setText(FormatUtils.formatCurrency(room.deposit));
        }

        int defaultMonths = priceConfig.defaultContractMonths > 0 ? priceConfig.defaultContractMonths : 12;
        final int[] selectedMonths = {defaultMonths};
        final String[] projectedEndHolder = {formatDate(addMonthsToTimestamp(currentContract.endDate, defaultMonths))};
        final boolean[] isFormattingRent = {false};

        Runnable updateExtensionPreview = () -> {
            int months = selectedMonths[0];
            if (tvSelectedTerm != null) {
                tvSelectedTerm.setText(months + " Tháng");
            }
            if (tvAdminTermNote != null) {
                tvAdminTermNote.setText(months == defaultMonths ? "(Mặc định Admin)" : "(Tùy chọn gia hạn)");
            }
            if (tvProjectedEnd != null) {
                tvProjectedEnd.setText(projectedEndHolder[0]);
            }
            if (tvAddedBadge != null) {
                tvAddedBadge.setText(months == 12 ? "(+1 Năm)" : ("(+" + months + " Tháng)"));
            }
            if (tvAdminConfigHint != null) {
                tvAdminConfigHint.setText("Đã áp dụng kỳ hạn " + months + " tháng cho hợp đồng " + safeText(currentContract.contractId) + ".");
            }
        };
        updateExtensionPreview.run();

        if (etNewRent != null) {
            etNewRent.setText(numberFormat.format(Math.round(room.roomPrice)));
            etNewRent.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    if (isFormattingRent[0]) return;
                    String digits = s.toString().replaceAll("[^\\d]", "");
                    if (TextUtils.isEmpty(digits)) return;
                    try {
                        long val = Long.parseLong(digits);
                        String formatted = numberFormat.format(val);
                        if (!formatted.equals(s.toString())) {
                            isFormattingRent[0] = true;
                            etNewRent.setText(formatted);
                            etNewRent.setSelection(formatted.length());
                            isFormattingRent[0] = false;
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            });
        }

        if (btnKeepOldRent != null && etNewRent != null) {
            btnKeepOldRent.setOnClickListener(v -> {
                String oldFormatted = numberFormat.format(Math.round(room.roomPrice));
                etNewRent.setText(oldFormatted);
                etNewRent.setSelection(oldFormatted.length());
            });
        }

        if (cardSelectedTerm != null) {
            cardSelectedTerm.setOnClickListener(v -> {
                String[] labels = {"3 Tháng (+3 Tháng)", "6 Tháng (+6 Tháng)", "12 Tháng (+1 Năm)", "24 Tháng (+2 Năm)"};
                int checked = 2;
                for (int i = 0; i < EXTENSION_MONTH_OPTIONS.length; i++) {
                    if (EXTENSION_MONTH_OPTIONS[i] == selectedMonths[0]) {
                        checked = i;
                        break;
                    }
                }
                new AlertDialog.Builder(this)
                        .setTitle("Chọn kỳ hạn gia hạn thêm")
                        .setSingleChoiceItems(labels, checked, (picker, which) -> {
                            selectedMonths[0] = EXTENSION_MONTH_OPTIONS[which];
                            projectedEndHolder[0] = formatDate(addMonthsToTimestamp(currentContract.endDate, selectedMonths[0]));
                            updateExtensionPreview.run();
                            picker.dismiss();
                        })
                        .setNegativeButton("Đóng", null)
                        .show();
            });
        }

        if (cardProjectedEnd != null) {
            cardProjectedEnd.setOnClickListener(v -> {
                Calendar cal = parseDateToCalendar(projectedEndHolder[0]);
                new DatePickerDialog(
                        this,
                        (view, year, month, dayOfMonth) -> {
                            String candidateDate = String.format(
                                    Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year);
                            Date picked = parseDateStrict(candidateDate);
                            String err = validateExtensionEndDate(picked);
                            if (err != null) {
                                Toast.makeText(this, err, Toast.LENGTH_SHORT).show();
                                return;
                            }
                            projectedEndHolder[0] = candidateDate;
                            if (tvProjectedEnd != null) {
                                tvProjectedEnd.setText(projectedEndHolder[0]);
                            }
                        },
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                ).show();
            });
        }

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }
        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                String extNote = etNote != null ? etNote.getText().toString().trim() : "";
                double parsedRent = -1;

                if (etNewRent != null) {
                    String digits = etNewRent.getText().toString().replaceAll("[^\\d]", "");
                    if (TextUtils.isEmpty(digits)) {
                        etNewRent.setError("Vui lòng nhập tiền phòng gia hạn");
                        etNewRent.requestFocus();
                        return;
                    }
                    try {
                        parsedRent = Double.parseDouble(digits);
                    } catch (NumberFormatException e) {
                        etNewRent.setError("Tiền phòng không hợp lệ");
                        etNewRent.requestFocus();
                        return;
                    }
                }

                if (parsedRent <= 0) {
                    if (etNewRent != null) {
                        etNewRent.setError("Tiền phòng phải lớn hơn 0");
                        etNewRent.requestFocus();
                    } else {
                        Toast.makeText(this, "Tiền phòng phải lớn hơn 0", Toast.LENGTH_SHORT).show();
                    }
                    return;
                }

                Date parsedEnd = parseDateStrict(projectedEndHolder[0]);
                String dateErr = validateExtensionEndDate(parsedEnd);
                if (dateErr != null) {
                    Toast.makeText(this, dateErr, Toast.LENGTH_SHORT).show();
                    return;
                }

                final double finalRentToApply = parsedRent;
                dataHelper.applyContractExtensionToFirestore(
                        selectedMonths[0],
                        projectedEndHolder[0],
                        finalRentToApply,
                        extNote,
                        () -> {
                            renderAllUi();
                            dialog.dismiss();
                            Toast.makeText(this, "Đã gia hạn hợp đồng đến " + formatTimestamp(currentContract.endDate), Toast.LENGTH_SHORT).show();
                        }
                );
            });
        }

        dialog.show();
    }

    private void dialPhone(String phone) {
        if (ValidationUtils.isEmpty(phone)) {
            Toast.makeText(this, "Chưa có số điện thoại để liên hệ", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone));
        startActivity(intent);
    }

    private void parseAndApplyContractDuration(String text) {
        if (ValidationUtils.isEmpty(text)) return;
        String[] parts = text.split("-");
        if (parts.length >= 2) {
            Date start = parseDateOrDefault(parts[0].trim(), currentContract.startDate != null ? currentContract.startDate.toDate() : new Date());
            Date end = parseDateOrDefault(parts[1].trim(), currentContract.endDate != null ? currentContract.endDate.toDate() : new Date());
            currentContract.startDate = new Timestamp(start);
            currentContract.endDate = new Timestamp(end);
        }
    }

    private Date addMonthsToTimestamp(@Nullable Timestamp baseTs, int months) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(baseTs != null ? baseTs.toDate() : new Date());
        cal.add(Calendar.MONTH, months);
        return cal.getTime();
    }

    private Date parseDateOrDefault(String dateStr, Date fallback) {
        if (!ValidationUtils.isEmpty(dateStr)) {
            try {
                Date d = dateFormat.parse(dateStr.trim());
                if (d != null) return d;
            } catch (ParseException ignored) {
            }
        }
        return fallback;
    }

    private Calendar parseDateToCalendar(String dateStr) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(parseDateOrDefault(dateStr, new Date()));
        return cal;
    }

    private String formatTimestamp(@Nullable Timestamp ts) {
        if (ts == null) return "";
        return FormatUtils.formatDate(ts.toDate().getTime());
    }

    private String formatDate(Date date) {
        if (date == null) return "";
        return FormatUtils.formatDate(date.getTime());
    }

    private String formatRoomCode(@Nullable String rawName) {
        if (ValidationUtils.isEmpty(rawName)) return "P.---";
        String trimmed = rawName.trim();
        if (trimmed.toUpperCase(Locale.ROOT).startsWith("P.") || trimmed.toLowerCase(Locale.ROOT).startsWith("phòng")) {
            return trimmed;
        }
        return "P." + trimmed;
    }

    private String formatArea(double area) {
        if (area <= 0) return "20 m²";
        if (Math.abs(area - Math.round(area)) < 0.01) {
            return Math.round(area) + " m²";
        }
        return String.format(Locale.getDefault(), "%.1f m²", area);
    }

    private String formatShortMillion(double amount) {
        if (amount >= 1_000_000) {
            return String.format(Locale.getDefault(), "%.2fM", amount / 1_000_000.0)
                    .replaceAll("\\.?0+M$", "M");
        }
        return FormatUtils.formatCurrency(amount);
    }
    @Nullable
    private Date parseDateStrict(@Nullable String dateStr) {
        if (ValidationUtils.isEmpty(dateStr)) return null;
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", new Locale("vi", "VN"));
        sdf.setLenient(false);
        try {
            return sdf.parse(dateStr.trim());
        } catch (ParseException e) {
            return null;
        }
    }
    private Date startOfDay(@NonNull Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }

    @Nullable
    private String validateExtensionEndDate(@Nullable Date newEnd) {
        if (newEnd == null) {
            return "Ngày kết thúc gia hạn không hợp lệ (dd/MM/yyyy)";
        }

        Date newEndDay = startOfDay(newEnd);
        Date baseEnd = currentContract.endDate != null ? startOfDay(currentContract.endDate.toDate()) : null;
        Date baseStart = currentContract.startDate != null ? startOfDay(currentContract.startDate.toDate()) : null;

        if (baseStart != null && baseEnd != null && baseEnd.before(baseStart)) {
            return "Hợp đồng hiện tại đang lệch ngày (kết thúc trước ngày bắt đầu)";
        }
        if (baseEnd != null && !newEndDay.after(baseEnd)) {
            return "Ngày kết thúc mới phải sau ngày kết thúc hiện tại (" + formatDate(baseEnd) + ")";
        }
        return null;
    }

    private String safeText(@Nullable String s) {
        return s != null ? s : "";
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private static class ExtraRoommateHolder {
        View itemView;
        TextView tvBadge;
        CheckBox cbSigner;
        TextView btnRemove;
        EditText etName;
        EditText etPhone;
        EditText etId;
        EditText etPlate;
    }
}