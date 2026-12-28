package com.example.btlptudd_nhm11.ui.settings;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.text.HtmlCompat;
import androidx.core.widget.ImageViewCompat;

import com.bumptech.glide.Glide;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.firebase.SettingsRepository;
import com.example.btlptudd_nhm11.core.models.PriceConfig;
import com.example.btlptudd_nhm11.core.models.ServiceItem;
import com.example.btlptudd_nhm11.core.utils.CloudinaryHelper;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PriceConfigActivity extends AppCompatActivity {

    private ImageView ivBack;
    private TextView tvHistory, tvEmptyServices;
    private Spinner spBuilding, spWaterUnit;
    private EditText etDefaultRoomPrice, etDefaultDeposit, etElectricityPrice, etWaterPrice;
    private EditText etContractMonths;
    private Button btnContract6m, btnContract12m, btnContractCustom;
    private Button btnAddService, btnUploadQr, btnSaveConfig;
    private LinearLayout llServicesContainer;
    private ImageView ivQrCode;
    private EditText etBankName, etBankAccountNumber, etBankAccountHolder, etInvoiceNote;
    private TextView tvBuildingWarning;
    private View llFormContainer;
    private TextView tvLabelBuilding, tvLabelBasePrice, tvLabelRoomPrice, tvLabelDeposit, tvLabelElectric, tvLabelWater, tvLabelBankAccount, tvLabelAccountHolder;

    private SettingsRepository settingsRepository;
    private PriceConfig currentConfig;
    private String selectedBuildingId = null;
    private String qrImageUrl = "";
    private List<String> buildingIdsCache = new ArrayList<>();

    // Image Picker Launcher
    private final ActivityResultLauncher<String> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    uploadQrImageToCloudinary(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_price_config);

        settingsRepository = new SettingsRepository(this);

        initViews();
        setupSpinners();
        setupListeners();
        loadBuildingsList();
    }

    private void initViews() {
        ivBack = findViewById(R.id.iv_back);
        tvHistory = findViewById(R.id.tv_history);
        spBuilding = findViewById(R.id.sp_building);
        
        etDefaultRoomPrice = findViewById(R.id.et_default_room_price);
        etDefaultDeposit = findViewById(R.id.et_default_deposit);
        etElectricityPrice = findViewById(R.id.et_electricity_price);
        etWaterPrice = findViewById(R.id.et_water_price);
        spWaterUnit = findViewById(R.id.sp_water_unit);

        btnContract6m = findViewById(R.id.btn_contract_6m);
        btnContract12m = findViewById(R.id.btn_contract_12m);
        btnContractCustom = findViewById(R.id.btn_contract_custom);
        etContractMonths = findViewById(R.id.et_default_contract_months);

        btnAddService = findViewById(R.id.btn_add_service);
        llServicesContainer = findViewById(R.id.ll_services_container);
        tvEmptyServices = findViewById(R.id.tv_empty_services);

        ivQrCode = findViewById(R.id.iv_qr_code);
        btnUploadQr = findViewById(R.id.btn_upload_qr);
        etBankName = findViewById(R.id.et_bank_name);
        etBankAccountNumber = findViewById(R.id.et_bank_account_number);
        etBankAccountHolder = findViewById(R.id.et_bank_account_holder);
        etInvoiceNote = findViewById(R.id.et_invoice_note);

        btnSaveConfig = findViewById(R.id.btn_save_config);

        tvBuildingWarning = findViewById(R.id.tv_building_warning);
        llFormContainer = findViewById(R.id.ll_form_container);

        tvLabelBuilding = findViewById(R.id.tv_label_building);
        tvLabelBasePrice = findViewById(R.id.tv_label_base_price);
        tvLabelRoomPrice = findViewById(R.id.tv_label_room_price);
        tvLabelDeposit = findViewById(R.id.tv_label_deposit);
        tvLabelElectric = findViewById(R.id.tv_label_electric);
        tvLabelWater = findViewById(R.id.tv_label_water);
        tvLabelBankAccount = findViewById(R.id.tv_label_bank_account_number);
        tvLabelAccountHolder = findViewById(R.id.tv_label_bank_account_holder);

        formatRequiredLabels();
    }

    private void formatRequiredLabels() {
        formatRequiredLabel(tvLabelBuilding, "CƠ SỞ / TÒA NHÀ ÁP DỤNG MẶC ĐỊNH *");
        formatRequiredLabel(tvLabelBasePrice, "Đơn giá cơ sở (*)");
        formatRequiredLabel(tvLabelRoomPrice, "Tiền phòng (đ/th) *");
        formatRequiredLabel(tvLabelDeposit, "Tiền cọc (đ) *");
        formatRequiredLabel(tvLabelElectric, "⚡ Đơn giá Điện (đ/kWh) *");
        formatRequiredLabel(tvLabelWater, "💧 Đơn giá Nước *");
        formatRequiredLabel(tvLabelBankAccount, "Số tài khoản thụ hưởng *");
        formatRequiredLabel(tvLabelAccountHolder, "Chủ tài khoản thụ hưởng *");
    }

    private void formatRequiredLabel(TextView tv, String text) {
        if (tv != null) {
            String htmlText = text.replace("*", "<font color='#D32F2F'>*</font>");
            tv.setText(HtmlCompat.fromHtml(htmlText, HtmlCompat.FROM_HTML_MODE_LEGACY));
        }
    }

    private void setupSpinners() {
        // Dropdown đơn vị nước
        String[] waterUnits = new String[]{"đ/m³", "đ/người", "đ/phòng"};
        ArrayAdapter<String> waterAdapter = new ArrayAdapter<>(this, R.layout.item_spinner_text, waterUnits);
        waterAdapter.setDropDownViewResource(R.layout.item_spinner_text);
        spWaterUnit.setAdapter(waterAdapter);
    }

    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());

        tvHistory.setOnClickListener(v -> {
            if (selectedBuildingId == null || selectedBuildingId.isEmpty()) {
                Toast.makeText(this, "Vui lòng chọn tòa nhà trước khi xem lịch sử", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(PriceConfigActivity.this, PriceHistoryActivity.class);
            intent.putExtra("building_id", selectedBuildingId);
            intent.putExtra("building_name", spBuilding.getSelectedItem() != null ? spBuilding.getSelectedItem().toString() : "Tòa nhà CozyKey Mặc Định");
            startActivity(intent);
        });

        spBuilding.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String buildingName = parent.getItemAtPosition(position).toString();
                if (buildingName.equals("Chưa có tòa nhà")) {
                    selectedBuildingId = null;
                    setFormEnabled(false);
                } else {
                    selectedBuildingId = buildingIdsCache.get(position);
                    setFormEnabled(true);
                    loadPriceConfig(selectedBuildingId);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                selectedBuildingId = null;
                setFormEnabled(false);
            }
        });

        btnContract6m.setOnClickListener(v -> setContractSelection(6));
        btnContract12m.setOnClickListener(v -> setContractSelection(12));
        btnContractCustom.setOnClickListener(v -> setContractSelection(-1));

        btnAddService.setOnClickListener(v -> {
            if (tvEmptyServices != null) tvEmptyServices.setVisibility(View.GONE);
            addServiceItemView(null);
        });

        btnUploadQr.setOnClickListener(v -> imagePickerLauncher.launch("image/*"));

        btnSaveConfig.setOnClickListener(v -> saveConfig());
    }

    private void setContractSelection(int months) {
        if (months == 6) {
            etContractMonths.setText("6");
            etContractMonths.setVisibility(View.GONE);
            btnContract6m.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnContract6m.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.primary)));
            btnContract6m.setTextColor(getResources().getColor(R.color.on_primary));

            btnContract12m.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnContract12m.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_secondary)));
            btnContract12m.setTextColor(getResources().getColor(R.color.text_secondary));
            
            btnContractCustom.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnContractCustom.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_secondary)));
            btnContractCustom.setTextColor(getResources().getColor(R.color.text_secondary));
        } else if (months == 12) {
            etContractMonths.setText("12");
            etContractMonths.setVisibility(View.GONE);
            btnContract12m.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnContract12m.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.primary)));
            btnContract12m.setTextColor(getResources().getColor(R.color.on_primary));

            btnContract6m.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnContract6m.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_secondary)));
            btnContract6m.setTextColor(getResources().getColor(R.color.text_secondary));
            
            btnContractCustom.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnContractCustom.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_secondary)));
            btnContractCustom.setTextColor(getResources().getColor(R.color.text_secondary));
        } else {
            etContractMonths.setVisibility(View.VISIBLE);
            etContractMonths.requestFocus();
            btnContractCustom.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnContractCustom.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.primary)));
            btnContractCustom.setTextColor(getResources().getColor(R.color.on_primary));

            btnContract6m.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnContract6m.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_secondary)));
            btnContract6m.setTextColor(getResources().getColor(R.color.text_secondary));
            
            btnContract12m.setBackgroundResource(R.drawable.bg_pill_secondary);
            btnContract12m.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_secondary)));
            btnContract12m.setTextColor(getResources().getColor(R.color.text_secondary));
        }
    }

    private void loadBuildingsList() {
        SessionManager sessionManager = new SessionManager(this);
        String currentUserId = sessionManager.getCurrentUserId();
        if (TextUtils.isEmpty(currentUserId)) {
            currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : "";
        }

        if (TextUtils.isEmpty(currentUserId)) {
            selectedBuildingId = null;
            setFormEnabled(false);
            return;
        }

        // Tải tòa nhà thuộc về Admin hiện tại (createdBy == currentUserId)
        FirebaseHelper.getFirestore().collection(FirestoreCollections.BUILDINGS)
                .whereEqualTo("createdBy", currentUserId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<String> buildingNames = new ArrayList<>();
                    buildingIdsCache.clear();

                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                            buildingIdsCache.add(doc.getId());
                            String name = doc.getString("buildingName");
                            if (ValidationUtils.isEmpty(name)) {
                                name = doc.getString("name");
                            }
                            buildingNames.add(name != null ? name : "Tòa nhà " + doc.getId());
                        }

                        ArrayAdapter<String> adapter = new ArrayAdapter<>(PriceConfigActivity.this, R.layout.item_spinner_text, buildingNames);
                        adapter.setDropDownViewResource(R.layout.item_spinner_text);
                        spBuilding.setAdapter(adapter);

                        if (!buildingIdsCache.isEmpty()) {
                            selectedBuildingId = buildingIdsCache.get(0);
                            setFormEnabled(true);
                            loadPriceConfig(selectedBuildingId);
                        }
                    } else {
                        buildingIdsCache.add("");
                        buildingNames.add("Chưa có tòa nhà");
                        ArrayAdapter<String> adapter = new ArrayAdapter<>(PriceConfigActivity.this, R.layout.item_spinner_text, buildingNames);
                        adapter.setDropDownViewResource(R.layout.item_spinner_text);
                        spBuilding.setAdapter(adapter);
                        selectedBuildingId = null;
                        setFormEnabled(false);
                    }
                })
                .addOnFailureListener(e -> {
                    selectedBuildingId = null;
                    setFormEnabled(false);
                });
    }

    private void setFormEnabled(boolean enabled) {
        if (llFormContainer != null) {
            llFormContainer.setEnabled(enabled);
            llFormContainer.setAlpha(enabled ? 1.0f : 0.5f);
            
            btnSaveConfig.setEnabled(enabled);
            btnAddService.setEnabled(enabled);
            btnUploadQr.setEnabled(enabled);
            btnContract6m.setEnabled(enabled);
            btnContract12m.setEnabled(enabled);
            btnContractCustom.setEnabled(enabled);
            if (etDefaultRoomPrice != null) etDefaultRoomPrice.setEnabled(enabled);
            if (etDefaultDeposit != null) etDefaultDeposit.setEnabled(enabled);
            if (etElectricityPrice != null) etElectricityPrice.setEnabled(enabled);
            if (etWaterPrice != null) etWaterPrice.setEnabled(enabled);
            if (etContractMonths != null) etContractMonths.setEnabled(enabled);
            if (etBankName != null) etBankName.setEnabled(enabled);
            if (etBankAccountNumber != null) etBankAccountNumber.setEnabled(enabled);
            if (etBankAccountHolder != null) etBankAccountHolder.setEnabled(enabled);
            if (etInvoiceNote != null) etInvoiceNote.setEnabled(enabled);
            if (spWaterUnit != null) spWaterUnit.setEnabled(enabled);
            
            for (int i = 0; i < llServicesContainer.getChildCount(); i++) {
                llServicesContainer.getChildAt(i).setEnabled(enabled);
            }
        }
        if (tvBuildingWarning != null) {
            tvBuildingWarning.setText("Tài khoản chưa có tòa nhà nào. Vui lòng tạo tòa nhà trước khi cấu hình giá.");
            tvBuildingWarning.setVisibility(enabled ? View.GONE : View.VISIBLE);
        }
    }

    private void loadPriceConfig(String buildingId) {
        DialogUtils.showLoadingDialog(this, "Đang tải cấu hình...");
        settingsRepository.getPriceConfig(buildingId, new SettingsRepository.GetPriceConfigCallback() {
            @Override
            public void onSuccess(PriceConfig config) {
                DialogUtils.dismissLoadingDialog();
                currentConfig = config;

                // Điền thông tin lên Form
                if (config.defaultRoomPrice > 0) etDefaultRoomPrice.setText(String.valueOf((long) config.defaultRoomPrice));
                if (config.defaultDeposit > 0) etDefaultDeposit.setText(String.valueOf((long) config.defaultDeposit));
                if (config.electricityPrice > 0) etElectricityPrice.setText(String.valueOf((long) config.electricityPrice));
                if (config.waterPrice > 0) etWaterPrice.setText(String.valueOf((long) config.waterPrice));
                
                if (config.defaultContractMonths == 6) {
                    etContractMonths.setText("6");
                    etContractMonths.setVisibility(View.GONE);
                  } else if (config.defaultContractMonths > 0) {
                    setContractSelection(config.defaultContractMonths);
                    if (config.defaultContractMonths != 6 && config.defaultContractMonths != 12) {
                        etContractMonths.setText(String.valueOf(config.defaultContractMonths));
                    }
                } else {
                    setContractSelection(12);
                }

                if (config.bankName != null) etBankName.setText(config.bankName);
                if (config.bankAccountNumber != null) etBankAccountNumber.setText(config.bankAccountNumber);
                if (config.bankAccountHolder != null) etBankAccountHolder.setText(config.bankAccountHolder);
                if (config.invoiceNote != null) etInvoiceNote.setText(config.invoiceNote);

                if (config.qrImageUrl != null && !config.qrImageUrl.trim().isEmpty()) {
                    String cleanUrl = config.qrImageUrl.trim().replace("http://", "https://");
                    qrImageUrl = cleanUrl;
                    displayQrCodeImage(cleanUrl);
                } else {
                    qrImageUrl = "";
                    displayDefaultQrPlaceholder();
                }

                // Load dịch vụ
                llServicesContainer.removeAllViews();
                if (config.services != null && !config.services.isEmpty()) {
                    if (tvEmptyServices != null) tvEmptyServices.setVisibility(View.GONE);
                    for (ServiceItem item : config.services) {
                        addServiceItemView(item);
                    }
                } else {
                    if (tvEmptyServices != null) {
                        llServicesContainer.addView(tvEmptyServices);
                        tvEmptyServices.setVisibility(View.VISIBLE);
                    }
                }
            }

            @Override
            public void onError(String message) {
                DialogUtils.dismissLoadingDialog();
                // Tự động khởi tạo giá mặc định nếu có lỗi/chưa có cấu hình mà không hiện Toast báo lỗi
                currentConfig = new PriceConfig();
                currentConfig.buildingId = buildingId;
                currentConfig.electricityPrice = 3800;
                currentConfig.waterPrice = 25000;
                currentConfig.defaultContractMonths = 12;

                etElectricityPrice.setText("3800");
                etWaterPrice.setText("25000");
                etContractMonths.setText("12");
                etContractMonths.setVisibility(View.GONE);
            }
        });
    }

    private void addServiceItemView(ServiceItem item) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_service_config, llServicesContainer, false);

        EditText etName = view.findViewById(R.id.et_service_name);
        EditText etPrice = view.findViewById(R.id.et_service_price);
        Spinner spUnit = view.findViewById(R.id.sp_service_unit);
        SwitchMaterial swActive = view.findViewById(R.id.sw_service_active);
        ImageView btnRemove = view.findViewById(R.id.btn_remove_service);

        // 3 đơn vị tính chuẩn theo đặc tả
        String[] units = new String[]{"phòng/tháng", "người/tháng", "xe/tháng"};
        ArrayAdapter<String> unitAdapter = new ArrayAdapter<>(this, R.layout.item_spinner_text, units);
        unitAdapter.setDropDownViewResource(R.layout.item_spinner_text);
        spUnit.setAdapter(unitAdapter);

        if (item != null) {
            etName.setText(item.name);
            etPrice.setText(String.valueOf((long) item.price));
            swActive.setChecked(item.active);
            view.setTag(item.id);

            // Chọn spinner unit
            if ("người/tháng".equals(item.unit)) spUnit.setSelection(1);
            else if ("xe/tháng".equals(item.unit)) spUnit.setSelection(2);
            else spUnit.setSelection(0);
        } else {
            view.setTag(UUID.randomUUID().toString());
        }

        btnRemove.setOnClickListener(v -> llServicesContainer.removeView(view));

        llServicesContainer.addView(view);
    }

    private void displayQrCodeImage(Object imageSource) {
        if (ivQrCode == null) return;

        ImageViewCompat.setImageTintList(ivQrCode, null);
        ivQrCode.clearColorFilter();
        ivQrCode.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ivQrCode.setPadding(0, 0, 0, 0);

        if (imageSource instanceof String) {
            String url = ((String) imageSource).trim();
            if (url.startsWith("http://")) {
                url = url.replace("http://", "https://");
            }
            if (!url.isEmpty()) {
                Glide.with(this)
                        .load(url)
                        .placeholder(R.drawable.ic_qr_code)
                        .error(R.drawable.ic_qr_code)
                        .into(ivQrCode);
            } else {
                displayDefaultQrPlaceholder();
            }
        } else if (imageSource != null) {
            Glide.with(this)
                    .load(imageSource)
                    .placeholder(R.drawable.ic_qr_code)
                    .error(R.drawable.ic_qr_code)
                    .into(ivQrCode);
        } else {
            displayDefaultQrPlaceholder();
        }
    }

    private void displayDefaultQrPlaceholder() {
        if (ivQrCode == null) return;

        ivQrCode.setImageResource(R.drawable.ic_qr_code);
        ImageViewCompat.setImageTintList(ivQrCode, ColorStateList.valueOf(getResources().getColor(R.color.primary)));
        ivQrCode.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int padding = (int) (12 * getResources().getDisplayMetrics().density);
        ivQrCode.setPadding(padding, padding, padding, padding);
    }

    private void uploadQrImageToCloudinary(Uri imageUri) {
        if (imageUri != null) {
            displayQrCodeImage(imageUri);
        }

        CloudinaryHelper.initCloudinary(getApplicationContext());
        DialogUtils.showLoadingDialog(this, "Đang nén và tải ảnh QR lên...");
        File compressedFile = CloudinaryHelper.compressImage(this, imageUri);
        if (compressedFile == null) {
            DialogUtils.dismissLoadingDialog();
            Toast.makeText(this, "Không thể đọc file ảnh!", Toast.LENGTH_SHORT).show();
            return;
        }

        CloudinaryHelper.uploadImage(compressedFile.getAbsolutePath(), new CloudinaryHelper.UploadCallbackListener() {
            @Override
            public void onSuccess(String imageUrl) {
                DialogUtils.dismissLoadingDialog();
                if (imageUrl != null) {
                    qrImageUrl = imageUrl.trim().replace("http://", "https://");
                } else {
                    qrImageUrl = "";
                }
                displayQrCodeImage(qrImageUrl);
                Toast.makeText(PriceConfigActivity.this, "Tải ảnh QR thành công!", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String errorMessage) {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(PriceConfigActivity.this, "Lỗi tải ảnh: " + errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void saveConfig() {
        if (selectedBuildingId == null || selectedBuildingId.isEmpty()) {
            Toast.makeText(this, "Vui lòng chọn tòa nhà hợp lệ trước khi lưu", Toast.LENGTH_SHORT).show();
            return;
        }

        String elecStr = etElectricityPrice.getText().toString().trim();
        String waterStr = etWaterPrice.getText().toString().trim();
        String bankName = etBankName.getText().toString().trim();
        String bankAccNumber = etBankAccountNumber.getText().toString().trim();
        String bankAccHolder = etBankAccountHolder.getText().toString().trim();

        if (ValidationUtils.isEmpty(elecStr) || ValidationUtils.isEmpty(waterStr)) {
            Toast.makeText(this, "Vui lòng nhập đơn giá Điện và Nước (*)", Toast.LENGTH_SHORT).show();
            return;
        }

        if (ValidationUtils.isEmpty(bankName)) {
            etBankName.setError("Vui lòng nhập tên ngân hàng thụ hưởng");
            etBankName.requestFocus();
            return;
        }

        if (ValidationUtils.isEmpty(bankAccNumber)) {
            etBankAccountNumber.setError("Vui lòng nhập số tài khoản thụ hưởng");
            etBankAccountNumber.requestFocus();
            return;
        }

        if (ValidationUtils.isEmpty(bankAccHolder)) {
            etBankAccountHolder.setError("Vui lòng nhập tên chủ tài khoản thụ hưởng");
            etBankAccountHolder.requestFocus();
            return;
        }

        if (currentConfig == null) {
            currentConfig = new PriceConfig();
        }

        currentConfig.buildingId = selectedBuildingId;
        currentConfig.electricityPrice = Double.parseDouble(elecStr);
        currentConfig.waterPrice = Double.parseDouble(waterStr);

        String roomPriceStr = etDefaultRoomPrice.getText().toString().trim();
        if (!roomPriceStr.isEmpty()) currentConfig.defaultRoomPrice = Double.parseDouble(roomPriceStr);

        String depositStr = etDefaultDeposit.getText().toString().trim();
        if (!depositStr.isEmpty()) currentConfig.defaultDeposit = Double.parseDouble(depositStr);

        String contractMonthsStr = etContractMonths.getText().toString().trim();
        if (!contractMonthsStr.isEmpty()) currentConfig.defaultContractMonths = Integer.parseInt(contractMonthsStr);

        if (qrImageUrl != null) {
            qrImageUrl = qrImageUrl.trim().replace("http://", "https://");
        }
        currentConfig.qrImageUrl = qrImageUrl;
        currentConfig.bankName = bankName;
        currentConfig.bankAccountNumber = bankAccNumber;
        currentConfig.bankAccountHolder = bankAccHolder;
        currentConfig.invoiceNote = etInvoiceNote.getText().toString().trim();

        // Lấy danh sách dịch vụ từ giao diện
        List<ServiceItem> serviceItems = new ArrayList<>();
        for (int i = 0; i < llServicesContainer.getChildCount(); i++) {
            View child = llServicesContainer.getChildAt(i);
            if (child.getId() == R.id.tv_empty_services) continue;

            EditText etName = child.findViewById(R.id.et_service_name);
            EditText etPrice = child.findViewById(R.id.et_service_price);
            Spinner spUnit = child.findViewById(R.id.sp_service_unit);
            SwitchMaterial swActive = child.findViewById(R.id.sw_service_active);

            if (etName != null && etPrice != null) {
                String sName = etName.getText().toString().trim();
                String sPrice = etPrice.getText().toString().trim();

                if (!sName.isEmpty() && !sPrice.isEmpty()) {
                    ServiceItem item = new ServiceItem();
                    item.id = (String) child.getTag();
                    item.name = sName;
                    item.price = Double.parseDouble(sPrice);
                    item.unit = spUnit.getSelectedItem() != null ? spUnit.getSelectedItem().toString() : "phòng/tháng";
                    item.active = swActive.isChecked();
                    serviceItems.add(item);
                }
            }
        }
        currentConfig.services = serviceItems;

        DialogUtils.showLoadingDialog(this, "Đang lưu cấu hình...");
        settingsRepository.savePriceConfig(currentConfig, new SettingsRepository.SavePriceConfigCallback() {
            @Override
            public void onSuccess() {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(PriceConfigActivity.this, "Lưu cấu hình hệ thống thành công!", Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String message) {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(PriceConfigActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}