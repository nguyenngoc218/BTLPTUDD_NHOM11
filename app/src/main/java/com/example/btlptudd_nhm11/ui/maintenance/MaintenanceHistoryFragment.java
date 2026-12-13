package com.example.btlptudd_nhm11.ui.maintenance;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.firebase.MaintenanceRepository;
import com.example.btlptudd_nhm11.core.firebase.RoomRepository;
import com.example.btlptudd_nhm11.core.models.Maintenance;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MaintenanceHistoryFragment extends Fragment {
    private static final String ARG_BUILDING_ID = IntentsKey.EXTRA_BUILDING_ID;
    private static final String ARG_BUILDING_NAME = IntentsKey.EXTRA_BUILDING_NAME;
    // id, tên tnha đnag xem lsu
    private String buildingId;
    private String buildingName;

    private MaintenanceRepository maintenanceRepository;
    private RoomRepository roomRepository;
    private MaintenanceHistoryAdapter historyAdapter;
    private AlertDialog detailDialog;

    private ImageButton btnBack;
    private TextView tvToolbarTile;
    private TextView tvFinancialOverviewTitle;
    private TextView tvTotalRepairCost;
    private EditText etSearchMain;
    private LinearLayout btnFilterMonth;
    private TextView tvSelectdMonth;
    private TextView tvReportCount;
    private RecyclerView rv_mh;
    private TextView tvEmptyMaintenance;
    // ds các phiếu sửa chữa . map tra cứu nhanhddtg room theo id
    private final List<Maintenance> allMaintenances = new ArrayList<>();
    private final Map<String, Room> roomById = new HashMap<>();

    private int selectedMonth ;
    private int selectedYear;
    private final SimpleDateFormat fullDateFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

    // Phương thức khởi tạo chuẩn để truyền buildingId và buildingName vào Fragment
    public  static MaintenanceHistoryFragment newInstance(String buildingId,String buildingName){
        MaintenanceHistoryFragment fragment = new MaintenanceHistoryFragment();
        Bundle args = new Bundle();
        args.putString(ARG_BUILDING_ID,buildingId);
        args.putString(ARG_BUILDING_NAME,buildingName);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if(getArguments() != null) {
            buildingId = getArguments().getString(ARG_BUILDING_ID);
            buildingName = getArguments().getString(ARG_BUILDING_NAME);
        }
        Calendar now = Calendar.getInstance();// Lấy tt ngày h htai của hệ thống
        selectedMonth=now.get(Calendar.MONTH)+1; // bắt đầu là 0 nên +1
        selectedYear=now.get(Calendar.YEAR);
    }
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_maintenance_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initViews(view);
        setupRecyclerView();
        setupEvents();
        updateMonthLabels();
        if (!ValidationUtils.isEmpty(buildingId)){
            loadRoomsandHistory();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        DialogUtils.dismissLoadingDialog();
        if(detailDialog != null && detailDialog.isShowing()){
            detailDialog.dismiss();
        }
        detailDialog=null;
    }

    private void initViews(View view) {
        btnBack=view.findViewById(R.id.btnBack);
        tvToolbarTile = view.findViewById(R.id.tvToolbarTitle);
        tvFinancialOverviewTitle =view.findViewById(R.id.tvFinancialOverviewTitle);
        tvTotalRepairCost = view.findViewById(R.id.tvTotalRepairCost);
        etSearchMain = view.findViewById(R.id.etSearchMaintenance);
        btnFilterMonth = view.findViewById(R.id.btnFilterMonth);
        tvSelectdMonth = view.findViewById(R.id.tvSelectedMonth);
        tvReportCount = view.findViewById(R.id.tvReportCount);
        rv_mh=view.findViewById(R.id.rv_mh);
        tvEmptyMaintenance=view.findViewById(R.id.tvEmptyMaintenance);
        maintenanceRepository = new MaintenanceRepository();
        roomRepository = new RoomRepository();
    }
    // Thiết lập LinearLayoutManager dọc và khởi tạo MaintenanceHistoryAdapter với callback mở popup chi tiết
    private void setupRecyclerView() {
        rv_mh.setLayoutManager(new LinearLayoutManager(requireContext()));
        historyAdapter = new MaintenanceHistoryAdapter(requireContext(), this::showDetailPopup);
        rv_mh.setAdapter(historyAdapter);
    }

    private void setupEvents() {
        btnBack.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
        btnFilterMonth.setOnClickListener(v-> showMonthPickerDialog());
        etSearchMain.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFiltersAndSummary();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });
    }
// đổi text các tiêu đề khi có thay đổi
    private void updateMonthLabels() {
        String label = formMonthYear(selectedMonth,selectedYear);
        tvSelectdMonth.setText(label);
        tvFinancialOverviewTitle.setText("Tông quan tài chính "+label);
    }

    private void loadRoomsandHistory() {
        DialogUtils.showLoadingDialog(requireContext(),"Đang tải lịch sử sửa chữa...");
        // lấy ds p theo building id
        roomRepository.getRoomsByBuilding(buildingId, new RoomRepository.OnRoomsLoadedListener() {
            @Override
            public void onSuccess(List<Room> rooms) {
                if(!isAdded()) return;
                roomById.clear();  // xóa dlieu cu
                for(Room r: rooms){
                    if(r!=null && !ValidationUtils.isEmpty(r.roomId)){
                        roomById.put(r.roomId,r);
                    }
                }
                // Truyền danh sách phòng cho adapter để hiển thị nhãn phòng (hoặc Khu chung)
                historyAdapter.setRooms(rooms);
                loadMaintenanceHistory();
            }
            @Override
            public void onFailure(Exception e) {
                if(!isAdded()) return;
                loadMaintenanceHistory(); // Vẫn tải lịch sử dù danh sách phòng gặp lỗi
            }
        });
    }
    // Tải toàn bộ phiếu bảo trì thuộc buildingId từ repository rồi áp dụng bộ lọc và tổng kết tài chính
    private void loadMaintenanceHistory() {
        // truy vấn toàn bộ bản ghi
        maintenanceRepository.getMaintenancesByBuilding(buildingId, new MaintenanceRepository.OnMaintenanceLoadedListener() {
            @Override
            public void onSuccess(List<Maintenance> maintenances) {
                DialogUtils.dismissLoadingDialog();
                if(!isAdded()) return;
                allMaintenances.clear();  // xóa ds cũ
                if(maintenances != null ){
                    allMaintenances.addAll(maintenances);  // đổ hết dlieu ms vào
                }
                // allMain... là kho dlieu gốc ở cache để có thể đua ửa kq tức thì mà k cần gọi lại
                applyFiltersAndSummary();
            }
            @Override
            public void onFailure(Exception e) {
                DialogUtils.dismissLoadingDialog();
                if(!isAdded()) return;
                Toast.makeText(requireContext(),"Lỗi tải lịch sử sửa chữa: "+e.getMessage(),Toast.LENGTH_LONG).show();
                applyFiltersAndSummary();
            }
        });
    }
// hộp chọn tháng/ năm  (lich)
    private  void showMonthPickerDialog(){
        // Lưu danh sách cặp [tháng, năm]
        List<int[]> monthYearOptions = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        // luôn mặc định ban đầu là tháng năm htai
        Calendar cal = Calendar.getInstance(); // Mục đích là để dù tháng này chưa có phiếu bảo trì nào, người dùng vẫn luôn thấy tùy chọn của tháng hiện tại.
        int m = cal.get(Calendar.MONTH)+1;
        int y = cal.get(Calendar.YEAR);
        monthYearOptions.add(new int[]{m,y});
        labels.add(formMonthYear(m,y)); // Ví dụ: "Tháng 12/2026"
        // quét dlieu đê tim nhưng tháng/nam có dlieu
        for(Maintenance me: allMaintenances) {
            Date d = resolveDate(me); // lấy ngy thực hiện tạo phiếu
            if(d==null) continue;
            Calendar itemCal = Calendar.getInstance();
            itemCal.setTime(d);
            int itemM = itemCal.get(Calendar.MONTH)+1;
            int itemY = itemCal.get(Calendar.YEAR);
            // chẹck capk m-y có trong ds ch
            boolean exists = false;
            for (int[] pair : monthYearOptions){
                if(pair[0] == itemM && pair[1] == itemY){
                    exists=true;
                    break; // có thì bỏ qua
                }
            }
            // nếu ch có thì thêm ds chọn
            if(!exists){
                monthYearOptions.add(new int[] {itemM,itemY});
                labels.add(formMonthYear(itemM,itemY));
            }
        }
        // mở alert để chọn
        new AlertDialog.Builder(requireContext())
                .setTitle("Chọn tháng/năm")
                //Chuyển List<String> labels thành mảng String[] (vì Android yêu cầu kiểu mảng) để hiển thị thành danh sách các dòng có thể bấm được.
                .setItems(labels.toArray(new String[0]),(dialog,which) -> {   // (dialog,which) Sự kiện xảy ra khi người dùng chạm vào một dòng
                    // lấy cặp m-y tại vtri which
                    int[] chosen = monthYearOptions.get(which);
                    selectedMonth=chosen[0];
                    selectedYear = chosen[1];
                    // cập nhật labels(chữ) $ chạy lọc
                    updateMonthLabels();
                    applyFiltersAndSummary();
                })
                .show();
    }

    private Date resolveDate(Maintenance m) {
        /*
	    Nếu phiếu đã sửa xong (completedAt != null), lấy completedAt (vì chi phí sửa chữa thường được tính vào tháng thực tế hoàn thành ).
	    Nếu phiếu chưa xong hoặc thiếu ngày hoàn thành (completedAt == null), tự động lùi về lấy ngày tạo phiếu (createdAt).
         */
        Timestamp ts = m.completedAt != null ? m.completedAt : m.createdAt;
        return ts != null ? ts.toDate() : null;
    };

    private String formMonthYear(int m, int y) {
        return String.format(Locale.getDefault(),"T%02d/%04d",m,y);
    };
// lọc + tính tổng
    private void applyFiltersAndSummary() {
        // Lấy từ khóa người dùng nhập ở ô tìm kiếm, xóa khoảng trắng thừa và chuyển về chữ thường
        String keyw = etSearchMain.getText().toString().trim().toLowerCase(Locale.getDefault());
        List<Maintenance> filtered = new ArrayList<>(); // ds chứa các phiếu tm đk tkiem
        double totalCost =0;
        for (Maintenance item : allMaintenances){
            Date d = resolveDate(item);
            if(d==null) continue;
            Calendar c = Calendar.getInstance();
            c.setTime(d);
            int itemMonth = c.get(Calendar.MONTH)+1;
            int itemYear = c.get(Calendar.YEAR);
            // dk1: bỏ qua nếu phiếu k nằm trong tời gian đc chọn
            if(itemMonth != selectedMonth || itemYear !=selectedYear){  //• Nếu tháng của phiếu khác tháng đang chọn HOẶC năm của phiếu khác năm đang chọn thì lập tức bỏ qua (continue), không xét tiếp nữa.
                continue;
            }
            // Chuẩn bị dữ liệu text của phiếu (chuyển về chữ thường để tìm kiếm không phân biệt hoa/thường)
            String roomLabel = historyAdapter.getRoomShortLabel(item.roomId);
            String title = item.title != null ? item.title.toLowerCase(Locale.getDefault()) : "";
            String desc = item.description != null ? item.description.toLowerCase(Locale.getDefault()) : "";
            String tech = item.handledBy != null ? item.handledBy.toLowerCase(Locale.getDefault()) : "";

            // ddk2: khớp nếu ô tkiem trống or từ khóa nằm ở trong 4 trg dlieu trên
            boolean match = ValidationUtils.isEmpty(keyw) || roomLabel.contains(keyw) || title.contains(keyw) || desc.contains(keyw) || tech.contains(keyw);

            // 2 đkdều tm thì => thêm vào ds kq v bắt đầu cộng tổng
            if (match) {
                filtered.add(item);
                totalCost += Math.max(0,item.repairCost);
            }
        }
        // cập nhật ở card toongr tài chính
        tvTotalRepairCost.setText("-" + FormatUtils.formatCurrency(totalCost));
        tvReportCount.setText(filtered.size()+ " phiếu");
        // đẩy ds đã lọc vào rv_mh
        historyAdapter.setItems(filtered);
        // Xử lý giao diện khi không có dữ liệu: Ẩn danh sách, hiện thông báo trống (và ngược lại)
        boolean isEmpty = filtered.isEmpty();
        tvEmptyMaintenance.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rv_mh.setVisibility(isEmpty ? View.GONE: View.VISIBLE);
    }
    // dựng và hthi popup
    private void showDetailPopup(Maintenance item, String roomBadgeText){
        if(!isAdded()) return;
        // đống popup cũ nếu đnag mở và tránh chống dialog
        if(detailDialog != null && detailDialog.isShowing()){
            detailDialog.dismiss();
        }
        View popupView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_maintenance_detail,null,false);
        TextView tvDetailRoomBadge = popupView.findViewById(R.id.tvDetailRoomBadge);
        ImageButton btnCloseDetail = popupView.findViewById(R.id.btnCloseDetail);
        TextView tvDetailIncidentType = popupView.findViewById(R.id.tvDetailIncidentType);
        TextView tvDetailTechName = popupView.findViewById(R.id.tvDetailTechName);
        TextView tvDetailTechPhone = popupView.findViewById(R.id.tvDetailTechPhone);
        TextView tvDetailTechNote = popupView.findViewById(R.id.tvDetailTechNote);
        TextView tvDetailCompletedDate = popupView.findViewById(R.id.tvDetailCompletedDate);
        TextView tvDetailDesc = popupView.findViewById(R.id.tvDetailDescription);
        TextView tvDetailCost = popupView.findViewById(R.id.tvDetailCost);
        ImageView ivDetailBeforePhoto = popupView.findViewById(R.id.ivDetailBeforePhoto);
        ImageView ivDetailAfterPhoto = popupView.findViewById(R.id.ivDetailAfterPhoto);
        // Đổ dữ liệu chi tiết của phiếu sửa chữa lên các view (có giá trị dự phòng khi trường dữ liệu trống)
        tvDetailRoomBadge.setText(roomBadgeText);
        tvDetailIncidentType.setText(!ValidationUtils.isEmpty(item.title) ? item.title : "Sự cố bảo trì");
        tvDetailTechName.setText(!ValidationUtils.isEmpty(item.handledBy) ? item.handledBy : "Chưa cập nhật");
        tvDetailTechPhone.setText(!ValidationUtils.isEmpty(item.technicianPhone) ? ("SĐT: "+ item.technicianPhone) : "SĐT: --");
        tvDetailTechNote.setText(!ValidationUtils.isEmpty(item.technicianNote) ? item.technicianNote : "Không có ghi chú chuyên môn");
        tvDetailDesc.setText(!ValidationUtils.isEmpty(item.description) ? item.description : "Không có mô tả chi tiết.");
        Date d = resolveDate(item);
        tvDetailCompletedDate.setText("Ngày lập: "+(d!=null ? fullDateFormat.format(d) : "--/--/----"));
        tvDetailCost.setText("-"+FormatUtils.formatCurrency(Math.max(0,item.repairCost)));
        // tải ảnh trc/sau sửa chữa
        // check ds ảnh k null, >=1 ptu, đg dẫn ảnh đầu tiên k rỗng.
        if(item.beforeImages != null && !item.beforeImages.isEmpty() && !ValidationUtils.isEmpty(item.beforeImages.get(0))){
            ivDetailBeforePhoto.setImageTintList(null);
            ivDetailBeforePhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);  // Phóng to/cắt ảnh vừa khít khung hình vuông/chữ nhật mà không làm méo tỷ lệ ảnh.
            Glide.with(this)
                    .load(item.beforeImages.get(0))
                    .placeholder(R.drawable.ic_add_a_photo)
                    .error(R.drawable.ic_add_a_photo)
                    .into(ivDetailBeforePhoto);

        }
        if (item.afterImages != null && !item.afterImages.isEmpty() && !ValidationUtils.isEmpty(item.afterImages.get(0))) {
            ivDetailAfterPhoto.setImageTintList(null);
            ivDetailAfterPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Glide.with(this)
                    .load(item.afterImages.get(0))
                    .placeholder(R.drawable.ic_add_a_photo)
                    .error(R.drawable.ic_add_a_photo)
                    .into(ivDetailAfterPhoto);
        }
        // tạo dialog
        //Tạo đối tượng AlertDialog chứa giao diện tùy chỉnh popupView
        detailDialog = new AlertDialog.Builder(requireContext())
                .setView(popupView)
                .create();
        btnCloseDetail.setOnClickListener(v -> detailDialog.dismiss());
        Window window = detailDialog.getWindow();
        if(window != null){
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); // Xóa nền khung chữ nhật mặc điịnh ở androi
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);  // Làm tối mờ màn hình phía sau hộp thoại
            window.setDimAmount((0.55f));
            window.setLayout(
                    // Ép chiều ngang của hộp thoại giãn rộng khớp với chiều ngang màn hình,  còn chiều cao tự động co giãn theo nội dung.
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }
        detailDialog.show();
    }
}