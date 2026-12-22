package com.example.btlptudd_nhm11.ui.maintenance;

import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.firebase.MaintenanceRepository;
import com.example.btlptudd_nhm11.core.firebase.RoomRepository;
import com.example.btlptudd_nhm11.core.models.Maintenance;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.utils.CloudinaryHelper;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MaintenanceReportFragment extends Fragment {
    private static final String TAG = "MaintenanceReport"; // Tag log phục vụ debug ảnh
    private static final String ARG_BUILDING_ID = IntentsKey.EXTRA_BUILDING_ID;
    private static final String ARG_BUILDING_NAME = IntentsKey.EXTRA_BUILDING_NAME;
    private static final String ARG_ROOM_ID = IntentsKey.EXTRA_ROOM_ID;
    private static final String ARG_MAINTENANCE_ID = IntentsKey.EXTRA_MAINTENANCE_ID;
    // sự cố khu chung
    private static final String COMMON_AREA_LABEL = "Khu chung";
    private String buildingId;
    private String buildingName;
    private String preselectedRoomId;
    private String editingMaintenanceId;
    private String currentUserId="";
    private SessionManager sessionManager;
    private RoomRepository roomRepository;
    private MaintenanceRepository maintenanceRepository;
    private final ExecutorService imageLoaderExecutor = Executors.newSingleThreadExecutor();

    private ImageButton btnBack;
    private TextView tvToolbarTitle, tvCharCount,tvBeforeAddAction,tvAfterAddAction ;
    private AutoCompleteTextView actvRoomSearch;
    private EditText etIncidentType, etDescription, etTechnicianName, etTechnicianPhone, etSpecialNote,etRepairCost;
    private MaterialButton btnPriorityNormal, btnPriorityUrgent, btnSaveReport, btnResetForm;
    private LinearLayout boxBeforePhoto, boxAfterPhoto;
    private ImageView ivBeforePhoto, ivAfterPhoto;
    // ds p trong dropdown
    private final List<Room> roomList = new ArrayList<>();
    private final List<String> roomDispalyNames = new ArrayList<>();
    private boolean isCommonAreaSelected = false; // true nếu chọn khu chung (roomId=null) k thì là phòng cụ thể
    private String selectedRoomId = "";
    private String selectedPriority = "MEDIUM"; // mặc định ban đầu là mức độ bthg
    private Maintenance existingReport = null; // null: thêm ms , khác null: chỉnh sửa;
    // ds ảnh đã lưu (dành cho chỉnh sửa)
    private List<String> existingBeforeUrls = new ArrayList<>();
    private List<String> existingAfterUrls = new ArrayList<>();
    // Uri ảnh mới chọn từ bộ nhớ máy và cờ phân biệt đang chọn ảnh trước sửa hay sau sửa
    private Uri beforeImageUri = null;
    private Uri afterImageUri = null;
    private boolean isPickingBefore = true;

    // mở thư viện chon ảnh, cập nhật Uri, hiển thị preview và đổi nhãn trạng thái ảnh
    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(),uri -> {
        if (uri == null || !isAdded()) return;  // uri=null : ng dùng mở thư vện nhưng bấm  back (k chọn ảnh)  => thoát hàm
        if (isPickingBefore){  // phân biệt ng dungf đang ấn chọn ô ảnh trc hay sau
            beforeImageUri=uri; // lưu dg dẫn vào uri
            ivBeforePhoto.setImageTintList(null); // bỏ lớp màu trong ô add ảnh
            Glide.with(this)  // Gắn vòng đời tải ảnh theo Fragment hiện tại
                    .load(uri)    //Nạp đường dẫn ảnh cục bộ (Uri) vừa chọn từ thư viện
                    .into(ivBeforePhoto);  // Tự động nén ảnh cho vừa kích thước khung và đổ vào ImageView
            tvBeforeAddAction.setText("Đã chọn ảnh");
        } else { //nếu chọn ô ảnh sau
            afterImageUri = uri;
            ivAfterPhoto.setImageTintList(null);
            Glide.with(this)
                    .load(uri)
                    .into(ivAfterPhoto);
            tvAfterAddAction.setText("Đã chọn ảnh");
        }
    });
// tạo dtg cho thêm ms

    public static MaintenanceReportFragment newInstance(String buildingId,String buildingName) {
        Bundle args = new Bundle();
        MaintenanceReportFragment fragment = new MaintenanceReportFragment();
        args.putString(ARG_BUILDING_ID,buildingId);
        args.putString(ARG_BUILDING_NAME,buildingName);
        fragment.setArguments(args);
        return fragment;
    }
    // tạo dtg cho chỉnh sửa
    public static MaintenanceReportFragment newInstance(String buildingId, String buildingName,String maintenanceId) {
        Bundle args = new Bundle();
        MaintenanceReportFragment fragment = new MaintenanceReportFragment();
        args.putString(ARG_BUILDING_ID,buildingId);
        args.putString(ARG_BUILDING_NAME,buildingName);
        args.putString(ARG_MAINTENANCE_ID,maintenanceId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null){
            buildingId = getArguments().getString(ARG_BUILDING_ID);
            buildingName = getArguments().getString(ARG_BUILDING_NAME);
            editingMaintenanceId = getArguments().getString(ARG_MAINTENANCE_ID);
        }
        sessionManager = new SessionManager(requireContext());
        currentUserId = sessionManager.getCurrentUserId() != null ? sessionManager.getCurrentUserId() : "";
        CloudinaryHelper.initCloudinary(requireContext().getApplicationContext());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_maintenance_report, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initViews(view);
        setupEvents();
        updatePriorityUI();
        // Chỉ tải danh sách phòng nếu buildingId không rỗng
        if (!ValidationUtils.isEmpty(buildingId)){
            loadRoomsAndExistingReport();
        }
    }
    // Đóng dialog đang hiển thị và dừng luồng tải ảnh khi View bị hủy để tránh rò rỉ tài nguyên

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        DialogUtils.dismissLoadingDialog();
        imageLoaderExecutor.shutdownNow();
    }

    private void initViews(View view) {
        btnBack = view.findViewById(R.id.btnBack);
        tvToolbarTitle = view.findViewById(R.id.tvToolbarTitle);
        actvRoomSearch = view.findViewById(R.id.actvRoomSearch);
        etIncidentType = view.findViewById(R.id.etIncidentType);  // loại sự cố
        etDescription = view.findViewById(R.id.etDescription);
        tvCharCount = view.findViewById(R.id.tvCharCount); // tối thiểu bn kí tự
        btnPriorityNormal = view.findViewById(R.id.btnPriorityNormal);
        btnPriorityUrgent = view.findViewById(R.id.btnPriorityUrgent);
        etTechnicianName = view.findViewById(R.id.etTechnicianName);
        etTechnicianPhone = view.findViewById(R.id.etTechnicianPhone);
        etSpecialNote = view.findViewById(R.id.etSpecialtyNote);
        etRepairCost = view.findViewById(R.id.etRepairCost);
        boxAfterPhoto = view.findViewById(R.id.boxAfterPhoto);
        ivAfterPhoto = view.findViewById(R.id.ivAfterPhoto);
        tvAfterAddAction = view.findViewById(R.id.tvAfterAddAction);
        boxBeforePhoto = view.findViewById(R.id.boxBeforePhoto);
        ivBeforePhoto = view.findViewById(R.id.ivBeforePhoto);
        tvBeforeAddAction = view.findViewById(R.id.tvBeforeAddAction);
        btnSaveReport = view.findViewById(R.id.btnSaveReport);
        btnResetForm = view.findViewById(R.id.btnResetForm);
        if (!ValidationUtils.isEmpty(editingMaintenanceId)) {
            tvToolbarTitle.setText("Cập nhật phiếu sửa chữa");
            btnSaveReport.setText("Cập nhật thông tin");
        }
        roomRepository = new RoomRepository();
        maintenanceRepository =new MaintenanceRepository();
    }

    private void setupEvents() {
        btnBack.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
        actvRoomSearch.setOnClickListener(v -> actvRoomSearch.showDropDown());
        actvRoomSearch.setOnItemClickListener((parent, view, position, id) -> {
            // Lấy chuỗi văn bản của mục vừa được bấm chọn tại vị trí 'position'
            String chosen = (String) parent.getItemAtPosition(position);
            // Xóa thông báo lỗi màu đỏ trên ô nhập (nếu trước đó người dùng bấm Lưu khi chưa chọn phòng)
            actvRoomSearch.setError(null);
            // TH1: Người dùng chọn "Khu chung"
            if (COMMON_AREA_LABEL.equalsIgnoreCase(chosen)){
                isCommonAreaSelected = true;
                selectedRoomId ="";
                return;
            }
            // Th2: Người dùng chọn một phòng cụ thể -> Duyệt danh sách roomList để tìm đúng roomId tương ứng
            for (Room r: roomList){
                String label = r.roomName + " (Tầng "+r.floor+")";
                if (label.equals(chosen)){
                    isCommonAreaSelected  = false;
                    selectedRoomId = r.roomId;
                    break;
                }
            }
        });
        // tìm = gõ tkiem
        actvRoomSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // Lấy chuỗi hiện tại đang nằm trong ô nhập và cắt khoảng trắng thừa
                String currentText = s.toString().trim();
                // Nếu đang đánh dấu chọn "Khu chung" mà chữ trong ô bị sửa khác đi -> Hủy cờ Khu chung
                if (isCommonAreaSelected && !COMMON_AREA_LABEL.equalsIgnoreCase(currentText)){
                    isCommonAreaSelected=false;
                }
                // Nếu đang lưu một ID phòng cụ thể -> Kiểm tra xem chữ trong ô có còn khớp với tên phòng đó không
                if(!ValidationUtils.isEmpty(selectedRoomId)) {
                    boolean isExactMatch = false;
                    for(Room r: roomList){
                        String label = r.roomName + " (Tầng " + r.floor + ")";
                        if (r.roomId.equals(selectedRoomId) && label.equalsIgnoreCase(currentText)) {
                            isExactMatch = true;
                            break;
                        }
                    }
                    // Nếu người dùng đã sửa/xóa chữ làm sai lệch tên phòng -> Xóa trắng selectedRoomId
                    // (Lúc bấm Lưu, hàm validateAndSubmit sẽ chặn lại và báo lỗi bắt chọn lại từ danh sách)
                    if (!isExactMatch) {
                        selectedRoomId = "";
                    }
                }
            }
        });
        // cập nhật số kí tự đc nhập trong mô tả
        etDescription.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                tvCharCount.setText(s.length()+"/300");
            }
        });
        // chọn mức độ
        btnPriorityNormal.setOnClickListener(v -> {
            selectedPriority = "MEDIUM";
            updatePriorityUI();
        });
        btnPriorityUrgent.setOnClickListener(v -> {
            selectedPriority = "HIGH";
            updatePriorityUI();
        });
        // mở trình chọn ảnh cho trc sửa chữa
        boxBeforePhoto.setOnClickListener(v -> {
            isPickingBefore=true;
            pickImageLauncher.launch("image/*");
        });
        // mở trình chọn ảnh cho sau sửa chữa
        boxAfterPhoto.setOnClickListener(v -> {
            isPickingBefore=false;
            pickImageLauncher.launch("image/*");
        });
        // làm ms form
        btnResetForm.setOnClickListener(v -> resetForm());
        // lưu form
        btnSaveReport.setOnClickListener(v -> validateAndSubmit());
    }
    private void updatePriorityUI() {
        boolean isUrgent = "HIGH".equalsIgnoreCase(selectedPriority);
        btnPriorityNormal.setBackgroundTintList(ContextCompat.getColorStateList(
                requireContext(),!isUrgent ? R.color.primary : R.color.surface_secondary
        ));
        btnPriorityNormal.setTextColor(ContextCompat.getColor(
                requireContext(),!isUrgent ? R.color.on_primary : R.color.text_secondary
        ));
        btnPriorityUrgent.setBackgroundTintList(ContextCompat.getColorStateList(
                requireContext(),isUrgent ? R.color.primary : R.color.surface_secondary
        ));
        btnPriorityUrgent.setTextColor(ContextCompat.getColor(
                requireContext(),isUrgent ? R.color.on_primary : R.color.text_secondary
        ));
    }
    // Tải danh sách phòng theo buildingId, nạp adapter cho AutoCompleteTextView và tải phiếu cũ nếu đang sửa
    private void loadRoomsAndExistingReport() {
        roomRepository.getRoomsByBuilding(buildingId, new RoomRepository.OnRoomsLoadedListener() {
            @Override
            public void onSuccess(List<Room> rooms) {
                if (!isAdded()) return;
                roomList.clear();
                roomDispalyNames.clear();
                roomDispalyNames.add(COMMON_AREA_LABEL); // chèn cố dịnh lựa chọn khu chung vào
                roomList.addAll(rooms);
                for (Room r: rooms){
                    roomDispalyNames.add(r.roomName+" (Tầng "+r.floor+")");
                }
                // đổ dữ liệu nên thanh tìm kiếm và phiếu trong trạng thái sửa chữa
                ArrayAdapter<String> adap = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line,roomDispalyNames);
                actvRoomSearch.setAdapter(adap);
                if (!ValidationUtils.isEmpty(editingMaintenanceId)){
                    loadExistingReport(editingMaintenanceId);
                }
            }
            @Override
            public void onFailure(Exception e) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(),"Không tải được danh sách: "+e.getMessage(),Toast.LENGTH_LONG).show();
            }
        });
    }
    // tải chi tiết phiếu và đổ lên giao diện (chế độ chỉnh sửa)
    private void loadExistingReport( String maintenanceId){
        maintenanceRepository.getMaintenanceById(maintenanceId, new MaintenanceRepository.OnSingleMaintenanceLoadedListener() {
            @Override
            public void onSuccess(Maintenance report) {
                if (!isAdded() || report == null) return; // nếu phieesu k tồn tại => null
                existingReport=report;
                // roomId= null => khu chung, còn lại là p cụ thể
                if (ValidationUtils.isEmpty(report.roomId)){
                    isCommonAreaSelected=true;
                    selectedRoomId = "";
                    actvRoomSearch.setText(COMMON_AREA_LABEL,false);
                } else {
                    isCommonAreaSelected = false;
                    selectRoomById(report.roomId);
                }
                etIncidentType.setText(report.title != null ? report.title : "");
                etDescription.setText(report.description != null ? report.description : "");
                etTechnicianName.setText(report.handledBy != null ? report.handledBy : "");
                etTechnicianPhone.setText(report.technicianPhone != null ? report.technicianPhone : "");
                etSpecialNote.setText(report.technicianNote != null ? report.technicianNote : "");
                // chỉ hiển thị chi phí nếu >0, long để bỏ phần thập phân
                if (report.repairCost > 0){
                    etRepairCost.setText(String.valueOf((long) report.repairCost));
                }
                selectedPriority = "HIGH".equalsIgnoreCase(report.priority) ? "HIGH":"MEDIUM";
                updatePriorityUI(); // cập nhật màu mức độ
                // Sao chép danh sách link ảnh cũ từ server vào biến tạm để quản lý riêng
                //Lọc url rỗng/null
                existingBeforeUrls = sanitizeImageUrls(report.beforeImages);
                existingAfterUrls = sanitizeImageUrls(report.afterImages);
                // Nếu phiếu cũ đã có ảnh Trước/Sau thì tải tấm đầu tiên (.get(0)) từ mạng lên khung xem trước
                if (!existingBeforeUrls.isEmpty()){
                    loadImage(existingBeforeUrls.get(0),ivBeforePhoto,tvBeforeAddAction);
                }
                if (!existingAfterUrls.isEmpty()){
                    loadImage(existingAfterUrls.get(0),ivAfterPhoto,tvAfterAddAction);
                }
            }
            @Override
            public void onFailure(Exception e) {
                if (!isAdded()) return;
                Log.e(TAG,"Lỗi: ",e); //Log lỗi tải phiếu cũ
                Toast.makeText(requireContext(),"Không tải đước phiếu sửa chữa: "+e.getMessage(),Toast.LENGTH_LONG).show();
            }
        });
    }
    // hàm lọc url hợp lệ
    private List<String> sanitizeImageUrls(@Nullable List<String> rawUrls) {
        List<String> result = new ArrayList<>();
        if (rawUrls == null) return result;
        for (String url : rawUrls) {
            if (!ValidationUtils.isEmpty(url)) {
                result.add(url.trim());
            }
        }
        return result;
    }
    // tải ảnh để hiển th trên imageview
    private void loadImage(String imageUrl, ImageView targetView, TextView actionLabel) {
        if (!isAdded() || getView() == null || ValidationUtils.isEmpty(imageUrl)) return;
        actionLabel.setText("Đổi ảnh");  // trong phiếu chỉnh sửa
        targetView.setImageTintList(null);
        Glide.with(this)
                .load(imageUrl)
                .placeholder(R.drawable.ic_add_a_photo)
                .error(R.drawable.ic_add_a_photo)
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, @Nullable Object model, @NonNull Target<Drawable> target, boolean isFirstResource) {
                        Log.e(TAG,"Glide lỗi: "+imageUrl,e);
                        return false;
                    }
                    @Override
                    public boolean onResourceReady(@NonNull Drawable resource, @NonNull Object model, Target<Drawable> target, @NonNull DataSource dataSource, boolean isFirstResource) {
                        return false;
                    }
                })
                .into(targetView);
    }
    // tìm phong theo id và điền vào ô tkiem
    private void selectRoomById(String targetRoomId) {
        // duyệt ds các dtg room gốc
        for (int i=0; i < roomList.size();i++){
            // check id phòng tại vtri có khớp vs targetid phiếu cũ k
            if (targetRoomId.equals(roomList.get(i).roomId)) {
                isCommonAreaSelected = false; // p cụ thể
                selectedRoomId = targetRoomId;
                // lấy ở vtri i+1 vì vtriầu tiên mặc định là khu chung
                actvRoomSearch.setText(roomDispalyNames.get(i+1),false);
                break; // tìm thấy => thoát luôn vòng lặp
            }
        }
    }
    // lm ms
    private void resetForm(){
        isCommonAreaSelected=false;
        selectedRoomId="";
        actvRoomSearch.setText("");
        actvRoomSearch.setError(null);
        etIncidentType.setText("");
        etIncidentType.setError(null);
        etDescription.setText("");
        etDescription.setError(null);
        tvCharCount.setText("0/300");
        etTechnicianName.setText("");
        etTechnicianPhone.setText("");
        etTechnicianPhone.setError(null);
        etSpecialNote.setText("");
        etRepairCost.setText("");
        selectedPriority="MEDIUM";
        updatePriorityUI();
        beforeImageUri = null;
        afterImageUri = null;
        //existingBeforeUrls.clear();
        //existingAfterUrls.clear();
        boolean isEditing = !ValidationUtils.isEmpty(editingMaintenanceId);
        // Khôi phục khung ảnh Trước/sau về icon dấu cộng mặc định và phủ lại màu chủ đạo (R.color.primary)
        if(isEditing){
        ivBeforePhoto.setImageResource(R.drawable.ic_add_a_photo);
        ivBeforePhoto.setImageTintList(ContextCompat.getColorStateList(requireContext(),R.color.primary));
        tvBeforeAddAction.setText("+ Thêm ảnh");
        ivAfterPhoto.setImageResource(R.drawable.ic_add_a_photo);
        ivAfterPhoto.setImageTintList(ContextCompat.getColorStateList(requireContext(),R.color.primary));
        tvAfterAddAction.setText("+ Thêm ảnh");
        } else {
            if(!existingBeforeUrls.isEmpty()){
                loadImage(existingBeforeUrls.get(0),ivBeforePhoto,tvBeforeAddAction);
            }
            if(!existingAfterUrls.isEmpty()){
                loadImage(existingAfterUrls.get(0),ivAfterPhoto,tvAfterAddAction);
            }
        }
    }
    // Ktra dlieu hợp lệ
    private void validateAndSubmit() {
        String incidentType = etIncidentType.getText().toString().trim();
        String description = etDescription.getText().toString().trim();
        String techName = etTechnicianName.getText().toString().trim();
        String techPhoneClean = etTechnicianPhone.getText().toString().trim().replaceAll("\\s+", ""); // số khoảng cashc giữa các số
        String techNote = etSpecialNote.getText().toString().trim();
        String costStr = etRepairCost.getText().toString().trim();
        // Nếu lỗi ở ô nào, code sẽ hiện cảnh báo đỏ (.setError), đưa con trỏ chuột tới ô đó (.requestFocus) và dừng hàm (return)
        if (!isCommonAreaSelected && ValidationUtils.isEmpty(selectedRoomId)){
            actvRoomSearch.setError("Vui lòng chọn phòng hoặc chọn Khu chung từ danh sách!");
            actvRoomSearch.requestFocus();
            return;
        }
        if (ValidationUtils.isEmpty(incidentType)) {
            etIncidentType.setError("Vui lòng nhập loại sự cố cần xử lý!");
            etIncidentType.requestFocus();
            return;
        }
        if (ValidationUtils.isEmpty(description)) {
            etDescription.setError("Vui lòng nhập mô tả chi tiết hỏng hóc!");
            etDescription.requestFocus();
            return;
        }
        // sdt k bắt buộc nhập nhưng nếu nhập phải check theo đúng định dạng quy ước
        if (!ValidationUtils.isEmpty(techPhoneClean) && !ValidationUtils.isValidPhone(techPhoneClean)){
            etTechnicianPhone.setError("SĐT không hợp lệ!");
            etTechnicianPhone.requestFocus();
            return;
        }
        // chuyển chuỗi chi phí => double
        // dùng try-catch để tránh crash nếu user nhập chữ/ktu lạ
        double repairCost = 0;
        if(!ValidationUtils.isEmpty(costStr)){
            try{
                repairCost = Double.parseDouble(costStr);
                if(repairCost<0){
                    etRepairCost.setError("Chi phí sửa chữa không được âm!");
                    etRepairCost.requestFocus();
                    return;
                }
            } catch (NumberFormatException e){
                etRepairCost.setError("Chi phí không hợp lệ!");
                etRepairCost.requestFocus();
                return;
            }
        }
        // đóng gói dlieeuj vào dtg maintenance
        Maintenance report = (existingReport != null) ? existingReport :new Maintenance();
        report.buildingId = buildingId;
        report.roomId = isCommonAreaSelected ? null : selectedRoomId;
        report.title = incidentType;
        report.description = description;
        report.priority = selectedPriority;
        report.handledBy = techName;
        report.technicianPhone = techPhoneClean;
        report.technicianNote = techNote;
        report.repairCost = repairCost;
        report.status = "COMPLETED";

        if (ValidationUtils.isEmpty(report.reportedBy)){
            report.reportedBy = currentUserId;
        }
        if (report.completedAt == null){
            report.completedAt = Timestamp.now();
        }
        // Khởi tạo danh sách ảnh từ ảnh cũ nếu danh sách đang bị null
        if(report.beforeImages == null){
            report.beforeImages = new ArrayList<>(existingBeforeUrls);
        }
        if (report.afterImages == null) {
            report.afterImages = new ArrayList<>(existingAfterUrls);
        }
        // gửi dữ liệu lên server
        DialogUtils.showLoadingDialog(requireContext(),!ValidationUtils.isEmpty(editingMaintenanceId) ? "Đang cập nhật phiếu..." : "Đang lưu phiếu sửa chữa...");
        // Bắt đầu chuỗi xử lý bất đồng bộ: Upload ảnh Trước -> Upload ảnh Sau -> Lưu thông tin phiếu lên Database
        uploadBeforeImageThenNext(report);

    }
    // nén và upload ảnh trc sửa chữa lên cloudinary
    private void uploadBeforeImageThenNext(Maintenance report) {
        // Th1: k chọn ảnh nào từ thư viện (phiếu k có ảnh) => bỏ qua k upload
        if(beforeImageUri == null){
            uploadAfterImageThenSave(report);
            return;
        }
        final Uri targetUri = beforeImageUri; //Chụp Uri trước khi chạy executor
        imageLoaderExecutor.execute(() ->{   //Nén ảnh nền tránh block main thread
            //th2: có chọn ảnh => nén để giảm bớt dung lg và upload
            File compressed = CloudinaryHelper.compressImage(requireContext().getApplicationContext(),targetUri);
            if (!isAdded()) return;
            requireActivity().runOnUiThread(() -> {
                if(!isAdded()) return;
                // qtrinh nén bị lỗi => bỏ qua upload để k bị dừng luồng
                if(compressed==null){
                    uploadAfterImageThenSave(report);
                    return;
                }
                // Gọi hàm tải file ảnh đã nén lên dịch vụ lưu trữ đám mây Cloudinary (chạy bất đồng bộ)
                CloudinaryHelper.uploadImage(compressed.getAbsolutePath(), new CloudinaryHelper.UploadCallbackListener() {
                    @Override
                    public void onSuccess(String imageUrl) {
                        // khi cloud tải xong => trả về dg link
                        if(!ValidationUtils.isEmpty(imageUrl)){
                            // xóa ảnh cũ(nếu ở cdo sửa) và thay = ảnh ms tải lên
                            report.beforeImages.clear();
                            report.beforeImages.add(imageUrl);
                        }
                        // nếu tcong up ảnh trước => tiến hành vs ảnh sau
                        uploadAfterImageThenSave(report);

                    }
                    @Override
                    public void onError(String errorMessage) {
                        DialogUtils.dismissLoadingDialog();
                        if(!isAdded()) return;
                        Toast.makeText(requireContext(),"Lỗi tải ảnh trước sửa chữa: "+errorMessage,Toast.LENGTH_LONG).show();
                    }
                });
            });
        });
    }
    // nén và upload ảnh sau sửa chữa
    private void uploadAfterImageThenSave(Maintenance report) {
        if (afterImageUri == null) {
            saveOrUpdateReport(report);
            return;
        }
        final Uri targetUri = afterImageUri;
        // Nén ảnh Sau trước khi tải lên mạng
        imageLoaderExecutor.execute(()->{
            File compressed = CloudinaryHelper.compressImage(requireContext(), targetUri);
            if(!isAdded()) return;
            requireActivity().runOnUiThread(() ->{
                if (compressed == null) {
                    saveOrUpdateReport(report);
                    return;
                }
                // Đẩy ảnh Sau đã nén lên Cloudinary
                CloudinaryHelper.uploadImage(compressed.getAbsolutePath(), new CloudinaryHelper.UploadCallbackListener() {
                    @Override
                    public void onSuccess(String imageUrl) {
                        // Cập nhật link ảnh nghiệm thu mới vào đối tượng report
                        if (!ValidationUtils.isEmpty(imageUrl)) {
                            report.afterImages.clear();
                            report.afterImages.add(imageUrl);
                        }
                        // Đã có đủ link ảnh Trước và ảnh Sau -> Gọi hàm lưu toàn bộ đối tượng report xuống Database
                        saveOrUpdateReport(report);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        DialogUtils.dismissLoadingDialog();
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lỗi tải ảnh nghiệm thu: " + errorMessage, Toast.LENGTH_LONG).show();
                    }
                });
            });
        });
    }
    // luu or cập nhật
    private void saveOrUpdateReport(Maintenance report) {
        // Khởi tạo đối tượng lắng nghe kết quả (callback) dùng chung cho cả 2 trường hợp Thêm mới và Cập nhật
        // giúp tránh việc phải viết lặp lại code xử lý giao diện 2 lần
        MaintenanceRepository.OnActionCompleteListener callback = new MaintenanceRepository.OnActionCompleteListener() {
            @Override
            public void onSuccess() {
                DialogUtils.dismissLoadingDialog();
                if(!isAdded()) return;

                String msg = !ValidationUtils.isEmpty(editingMaintenanceId) ? "Cập nhật thành công!" : "Lưu phiếu thành công!";
                Toast.makeText(requireContext(),msg,Toast.LENGTH_LONG).show();
                // Đóng màn hình (Fragment) nhập liệu hiện tại và quay trở về màn hình danh sách trước đó
                requireActivity().getSupportFragmentManager().popBackStack();
            }

            @Override
            public void onFailure(Exception e) {
                DialogUtils.dismissLoadingDialog();
                if (!isAdded()) return;
                Toast.makeText(requireContext(),"Lưu thất bại "+e.getMessage(),Toast.LENGTH_LONG).show();
            }
        };
        // Phân nhánh hành động gửi xuống Repository:
        if (!ValidationUtils.isEmpty(editingMaintenanceId)){
            // th1: Có editingMaintenanceId -> Gán lại ID phiếu cũ và gọi hàm CẬP NHẬT (Update)
            report.maintenanceId  = editingMaintenanceId;
            maintenanceRepository.updateMaintenance(report,callback);
        } else {
            // th2: k có => gọi hàm thêm ms
            maintenanceRepository.addMaintenance(report,callback);
        }
    }


}