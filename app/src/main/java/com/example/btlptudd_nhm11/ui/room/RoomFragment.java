package com.example.btlptudd_nhm11.ui.room;

import android.content.Intent;
import android.content.IntentSender;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.InvoiceMainActivity;
import com.example.btlptudd_nhm11.MainActivity;
import com.example.btlptudd_nhm11.RoomTenantDetailActivity;
import com.example.btlptudd_nhm11.core.firebase.SettingsRepository;
import com.example.btlptudd_nhm11.core.models.PriceConfig;
import com.example.btlptudd_nhm11.ui.building.BuildingFragment;
import com.example.btlptudd_nhm11.ui.maintenance.MaintenanceHistoryFragment;
import com.example.btlptudd_nhm11.ui.maintenance.MaintenanceReportFragment;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.firebase.RoomRepository;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.example.btlptudd_nhm11.ui.tenants.RentalHistoryActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RoomFragment extends Fragment {
    // các hằng số lm key => đóng gói và lấy dữ liệu từ màn trc sang
    private static final String ARG_BUILDING_ID = IntentsKey.EXTRA_BUILDING_ID;
    private static final String ARG_BUILDING_NAME = IntentsKey.EXTRA_BUILDING_NAME;
    private static final String ARG_TOTAL_FLOORS = IntentsKey.EXTRA_FLOOR_NUMBER;
    private RoomAdapter roomAdapter;
    private String buildingId;
    private String buildingName;
    private  int totalFloors =1; // số tầng tối thiểu là 1
    private boolean isAdmin = false; // xxd có phải admin k
    private String currentUserId ="";  // id ng dùng đang đăng nhập

    private SessionManager sessionManager ;
    private RoomRepository roomRepository;

    private NestedScrollView scrollView;
    private MaterialButton  btOpenAddRoom, btRentalHistory;
    private ImageButton btBack;
    private TextView tvBuildingTitle, tvStatTotal, tvStatOccupied, tvStatVacant, tvRoomShowingCount;
    private EditText edtSearchRoom;
    private LinearLayout layoutFloorChips;
    private MaterialButton btGhiDienNuoc, btBaoSuCo;
    private TextView tvMeterSubtitle;
    private ProgressBar progressRooms;
    private RecyclerView rvRooms;
    private MaterialCardView cardRoomForm;
    private TextView tvFormTitle, tvFormSubtitle,tvFormFloorBadge, tvCloneCount ;// cloneCount: bản sao
    private EditText edtRoomName, edtRoomArea,edtRoomDesc, edtRoomPrice,edtRoomDeposit;   // desc: mô tả
    private Spinner spRoomFloor;
    private LinearLayout layoutCloneRoom;
    private MaterialButton btCloneMinus , btClonePlus, btCancelForm, btSaveRoom;
    private int selectedFloorFilter = 0; // lọc phòng theo tầng => mặc đinh nếu là tất cả = 0;
    private  int cloneCount = 1;  // số lượng p cho nhân bản
    private Room edidtingRoom =null; // nul => thêm ms, k thì là sửa
    private SettingsRepository settingsRepository;
    private final List<Room> allRooms = new ArrayList<>();   // ds p gốc
    private final Map<String, String> roomTenantNamesMap = new HashMap<>(); // Dùng Map để tra cứu nhanh tên người thuê theo roomId
    // tạo dtg roomfrag và gắn dlieu vào bundle
    public static RoomFragment newInstance(String buildingId,String buildingName, int totalFloors){
        RoomFragment fragment = new RoomFragment();
        Bundle args = new Bundle();   // 1 túi chứa gói dữ liệu
        args.putString(ARG_BUILDING_ID,buildingId);
        args.putString(ARG_BUILDING_NAME,buildingName);
        args.putInt(ARG_TOTAL_FLOORS,Math.max(totalFloors,1));
        fragment.setArguments(args);  // đưa túi đó vào frag
        return fragment;
    }
// chạy lần đầu => frag đc khoiwir tạo (trc vẽ ui) => lấy tham số truyền vào và check tt phiên đnhap
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // nếu có dữ liệu truyền vào từ mn trc thì lấy và gán dữ lieu
        if (getArguments() != null) {
            buildingId = getArguments().getString(ARG_BUILDING_ID);
            buildingName = getArguments().getString(ARG_BUILDING_NAME);
            totalFloors = getArguments().getInt(ARG_TOTAL_FLOORS,1);
        }
        // ktao session để lấy quyền cho admin và id user htai
        sessionManager = new SessionManager(requireContext());
        isAdmin = sessionManager.isAdmin();
        currentUserId = sessionManager.getCurrentUserId() != null ? sessionManager.getCurrentUserId():"";
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_room, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initViews(view);
        setupRoleUI();
        setupFloorSpinner();
        setupRecyclerView();
        setUpEvents();
        // chỉ tải ds p nếu id hợp lệ (k null)
        if (!ValidationUtils.isEmpty(buildingId)){
            loadRooms();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        DialogUtils.dismissLoadingDialog();  // đóng loading dialog nếu view bị hủy
    }
    @Override
    public void onResume() {
        super.onResume();
        if (!ValidationUtils.isEmpty(buildingId) && roomRepository != null) {
            loadRooms();
        }
    }
    private void initViews(View view) {
        scrollView = view.findViewById(R.id.scroll_rooms);
        btBack = view.findViewById(R.id.bt_back_buildings);
        tvBuildingTitle = view.findViewById(R.id.tv_building_title);
        tvStatTotal = view.findViewById(R.id.tv_stat_total);
        tvStatOccupied = view.findViewById(R.id.tv_stat_occupied);
        tvStatVacant = view.findViewById(R.id.tv_stat_vacant);
        btOpenAddRoom = view.findViewById(R.id.bt_open_add_room);
        btRentalHistory = view.findViewById(R.id.bt_rental_history);
        edtSearchRoom = view.findViewById(R.id.edt_search_room);
        layoutFloorChips = view.findViewById(R.id.layout_floor_chips);
        btGhiDienNuoc = view.findViewById(R.id.bt_ghi_dien_nuoc);
        btBaoSuCo = view.findViewById(R.id.bt_bao_su_co);
        tvMeterSubtitle = view.findViewById(R.id.tv_meter_subtitle);
        tvRoomShowingCount = view.findViewById(R.id.tv_room_showing_count);
        progressRooms = view.findViewById(R.id.progressRooms);
        rvRooms=view.findViewById(R.id.rv_rooms);
        cardRoomForm = view.findViewById(R.id.card_room_form);
        tvFormTitle=view.findViewById(R.id.tv_room_form_title);
        tvFormSubtitle=view.findViewById(R.id.tv_room_form_subtitle);
        tvFormFloorBadge=view.findViewById(R.id.tv_form_floor_badge);
        edtRoomArea = view.findViewById(R.id.edt_room_area);
        edtRoomName = view.findViewById(R.id.edt_room_name);
        edtRoomDesc = view.findViewById(R.id.edt_room_desc);
        edtRoomDeposit = view.findViewById(R.id.edt_room_deposit);
        edtRoomPrice = view.findViewById(R.id.edt_room_price);
        spRoomFloor = view.findViewById(R.id.sp_room_floor);
        layoutCloneRoom  = view.findViewById(R.id.layout_clone_room);
        btCloneMinus = view.findViewById(R.id.bt_clone_minus);
        btClonePlus = view.findViewById(R.id.bt_clone_plus);
        tvCloneCount = view.findViewById(R.id.tv_clone_count);
        btSaveRoom = view.findViewById(R.id.bt_save_room);
        btCancelForm = view.findViewById(R.id.bt_cancel_room_form);
        tvBuildingTitle.setText(!ValidationUtils.isEmpty(buildingName) ? buildingName: "Quản lý phòng trọ");
        roomRepository = new RoomRepository();
        settingsRepository = new SettingsRepository(requireContext());
    }
    private void setupRoleUI() {
        if (isAdmin){
            btOpenAddRoom.setVisibility(View.VISIBLE);
            btRentalHistory.setVisibility(View.VISIBLE);
        } else {
            btOpenAddRoom.setVisibility(View.GONE);
            btRentalHistory.setVisibility(View.GONE);
            cardRoomForm.setVisibility(View.GONE);
        }
    }
    // nạp ds tầng vào spinner (trong form thêm/ chinhr sửa)
    private void setupFloorSpinner() {
        // tạo ds nhãn từ t1=> totalfloors
        List<String> floors =new ArrayList<>();
        for (int i=1; i<= totalFloors;i++){
            floors.add("Tầng "+i);
        }
        // tạo adap mặc định cho spi và gắn nó vào spRo
        ArrayAdapter<String> spinnerAdap = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item,floors);
        spinnerAdap.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spRoomFloor.setAdapter(spinnerAdap);
        // khi gn dùng chọn tầng => hiện text ở nhãn
        spRoomFloor.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                tvFormFloorBadge.setText("Tầng "+(position+1));
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }
    private void setupRecyclerView() {
        // layout dạng lưới 2 cột (1x2)
        rvRooms.setLayoutManager(new GridLayoutManager(requireContext(),2));
        // ktao roomadap và xử lý thao tác trong các item
        roomAdapter = new RoomAdapter(requireContext(), new RoomAdapter.OnRoomActionListener() {
            @Override
            public void onAddTenant(Room room) {
                // true cho thêm khách và false cho cập nhật
                boolean isOccupied = "OCCUPIED".equalsIgnoreCase(room.status);
                boolean isAddMode = !isOccupied;

                // cbi dlieu snag man khách thuê (chi tiet phòng)
                Intent intent = new Intent(requireContext(), RoomTenantDetailActivity.class);
                intent.putExtra(IntentsKey.EXTRA_BUILDING_ID,buildingId);
                intent.putExtra(IntentsKey.EXTRA_BUILDING_NAME, buildingName);
                intent.putExtra(IntentsKey.EXTRA_ROOM_ID, room.roomId);
                intent.putExtra(IntentsKey.EXTRA_ROOM_NAME,room.roomName);
                intent.putExtra(IntentsKey.EXTRA_ROOM_PRICE, room.roomPrice);
                intent.putExtra(IntentsKey.EXTRA_DEPOSIT_AMOUNT, room.deposit);
                intent.putExtra(IntentsKey.EXTRA_ROOM_STATUS, room.status);
                if(!ValidationUtils.isEmpty(room.currentContractId)) {
                    intent.putExtra(IntentsKey.EXTRA_CONTRACT_ID,room.currentContractId);
                }
                intent.putExtra(IntentsKey.EXTRA_IS_ADMIN, isAdmin);
                intent.putExtra(IntentsKey.EXTRA_USER_ROLE, isAdmin ? "ADMIN" : "EMP");
                intent.putExtra(IntentsKey.EXTRA_IS_ADD_TENANT_MODE, isAddMode);
                startActivity(intent);
            }

            @Override
            public void onViewRoom(Room room) {
                // cbi cho màn chi tiết
                Intent intent = new Intent(requireContext(), RoomTenantDetailActivity.class);
                intent.putExtra(IntentsKey.EXTRA_BUILDING_ID,buildingId);
                intent.putExtra(IntentsKey.EXTRA_BUILDING_NAME,buildingName);
                intent.putExtra(IntentsKey.EXTRA_ROOM_ID, room.roomId);
                intent.putExtra(IntentsKey.EXTRA_ROOM_NAME, room.roomName);
                intent.putExtra(IntentsKey.EXTRA_FLOOR_NUMBER,room.floor);
                intent.putExtra(IntentsKey.EXTRA_ROOM_PRICE,room.roomPrice);
                intent.putExtra(IntentsKey.EXTRA_DEPOSIT_AMOUNT,room.deposit);
                intent.putExtra(IntentsKey.EXTRA_ROOM_STATUS,room.status);
                if(!ValidationUtils.isEmpty(room.currentContractId)){
                    intent.putExtra(IntentsKey.EXTRA_CONTRACT_ID,room.currentContractId);
                }
                intent.putExtra(IntentsKey.EXTRA_IS_ADMIN,isAdmin);
                intent.putExtra(IntentsKey.EXTRA_USER_ROLE,isAdmin ? "ADMIN" : "EMP");
                intent.putExtra(IntentsKey.EXTRA_IS_ADD_TENANT_MODE,false);
                startActivity(intent);
            }
            @Override
            public void onEditRoom(Room room) {
                openFormEdit(room);
            }

            @Override
            public void onDeleteRoom(Room room) {
                deleteRoom(room);
            }
        });
        rvRooms.setAdapter(roomAdapter);
    }
    private void setUpEvents() {
        btBack.setOnClickListener(v -> {
            if (!isAdded() || getActivity()==null) return;
            // Lấy FragmentManager của Activity chứa Fragment hiện tại để quản lý lịch sử chuyển màn hình
            FragmentManager fm = requireActivity().getSupportFragmentManager();
            // nếu màn mở đè lên mán trc đo
            if (fm.getBackStackEntryCount()>0){
                fm.popBackStack(); // lùi lại về đúng màn trc đos
                return; // dừng hàm k chạy tiếp code tiesp theo
            }
            // nếu mn đc mở từ thanh điều hg
            // điều hướng người dùng quay về màn hình Danh sách Tòa nhà (BuildingFragment)
            if(getActivity() instanceof MainActivity){
                MainActivity mainActivity = (MainActivity) requireActivity();
                // Cập nhật lại trạng thái sáng (active) trên thanh dhg
                mainActivity.highlightBottomTab(sessionManager.isAdmin() ? R.id.nav_rooms: R.id.nav_tasks);
            }
            // Thay thế Fragment hiện tại bằng BuildingFragment (truyền false = chế độ xem mặc định)
            fm.beginTransaction()
                    .replace(R.id.nav_host_fragment, BuildingFragment.newInstance(false))
                    .commitAllowingStateLoss(); // tránh crash nếu đang lưu trạng thái
        });
        btCloneMinus.setOnClickListener(v->{
            if (cloneCount >1 ){
                cloneCount--;
                tvCloneCount.setText(String.valueOf(cloneCount));
            }
        });
        btClonePlus.setOnClickListener(v ->{
            if (cloneCount<20){
                cloneCount++;
                tvCloneCount.setText(String.valueOf(cloneCount));
            }
        });
        btOpenAddRoom.setOnClickListener(v -> openFormAdd());
        if(btSaveRoom != null){
            btSaveRoom.setOnClickListener(v -> saveRoomForm());
        }
        if (btCancelForm != null){
            btCancelForm.setOnClickListener(v -> closeForm());
        }
        edtSearchRoom.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilters();
            }
        });
        btRentalHistory.setOnClickListener(v -> {
            highlightBottomTab(R.id.nav_invoices);
            Intent intent = new Intent(requireContext(), RentalHistoryActivity.class);
            if(!ValidationUtils.isEmpty(buildingId)){
                intent.putExtra(IntentsKey.EXTRA_BUILDING_ID,buildingId);
            }
            if(!ValidationUtils.isEmpty(buildingName)){
                intent.putExtra(IntentsKey.EXTRA_BUILDING_NAME,buildingName);
            }
            intent.putExtra(IntentsKey.EXTRA_IS_ADMIN,isAdmin);
            startActivity(intent);
        });
        // snag hóa đơn
        btGhiDienNuoc.setOnClickListener(v ->{
            highlightBottomTab(R.id.nav_invoices);
            Intent intent = new Intent(requireContext(), InvoiceMainActivity.class);
            intent.putExtra(IntentsKey.EXTRA_IS_ADMIN,isAdmin);
            intent.putExtra(IntentsKey.EXTRA_USER_ROLE,isAdmin ? "ADMIN" : "EMP");
            if(!ValidationUtils.isEmpty(buildingId)){
                intent.putExtra(IntentsKey.EXTRA_BUILDING_ID,buildingId);
            }
            startActivity(intent);
        });

        btBaoSuCo.setOnClickListener(v -> {
            highlightBottomTab(R.id.nav_invoices);
            requireActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.nav_host_fragment, MaintenanceReportFragment.newInstance(buildingId, buildingName))
                    .addToBackStack("maintenance_report")
                    .commit();
        });
    }
// gọi MainActivity tô màu tab trên BottomNavigationView
    private void highlightBottomTab(int menuItemId) {
        if (getActivity() instanceof MainActivity){
            ((MainActivity) requireActivity()).highlightBottomTab(menuItemId);
        }
    }

    private void loadRooms() {
        progressRooms.setVisibility(View.VISIBLE);
        roomRepository.getRoomsByBuilding(buildingId, new RoomRepository.OnRoomsLoadedListener() {
            @Override
            public void onSuccess(List<Room> rooms) {
                if(!isAdded()) return;
                progressRooms.setVisibility(View.GONE);
                allRooms.clear();
                allRooms.addAll(rooms);
                loadContractRepresentativesAndBind(rooms);                // xử lý cho TH user thay đổi số tầng ở màn tnha nhưng trong ds p vẫn có p với tầng đã bị thay đổi (VD : 3 tầng => còn 2 nhưng dlieu p vẫn có p tầng 3)
                int maxFloor = totalFloors;  // luu so tang cao nhat
                for (Room r : allRooms){
                    if (r.floor > maxFloor){
                        maxFloor = r.floor;
                    }
                }
                // duyệt nếu stang thay đổi => gán = max ở trên
                if (maxFloor != totalFloors) {
                    totalFloors = maxFloor;
                    setupFloorSpinner(); // đổ ds xuống spinner
                }
                updateStas();
                buildFloorChips();
                applyFilters();
            }
            @Override
            public void onFailure(Exception e) {
                if (!isAdded()) return;
                progressRooms.setVisibility(View.GONE);
                Toast.makeText(requireContext(),"Lỗi tải danh sách phòng: "+e.getMessage(),Toast.LENGTH_LONG).show();
            }
        });
    }
// lấy dữ liệu về hợp đồng và khách thuê để lấy tên người kí hợp đồng
    private void loadContractRepresentativesAndBind(List<Room> rooms) {
        if(roomAdapter == null || roomRepository==null || ValidationUtils.isEmpty(buildingId)) return;
        roomRepository.getRoomRepresentativeNames(buildingId, new RoomRepository.OnRoomTenantNamesLoadedListener() {
            @Override
            public void onSuccess(Map<String, String> roomTenantNames) {
                if(!isAdded() || roomAdapter==null) return;
                // Xóa dữ liệu cũ trong Map để tránh lẫn lộn khi chuyển tòa nhà hoặc tải lại danh sách
                roomTenantNamesMap.clear();
                if(roomTenantNames != null){
                    roomTenantNamesMap.putAll(roomTenantNames); // Đổ toàn bộ dữ liệu mới (roomId -> tên khách) vào Map
                }
                // Truyền dữ liệu tên khách thuê sang Adapter để hiển thị lên từng thẻ phòng trên giao diện
                roomAdapter.setRoomTenantNames(roomTenantNames);
                applyFilters(); // lọc lại theo tên
            }
            @Override
            public void onFailure(Exception e) {
                if(!isAdded() || roomAdapter==null) return;
                // Nếu tải thất bại thì làm rỗng Map và cập nhật Adapter về trạng thái chưa có tên khách
                roomTenantNamesMap.clear();
                roomAdapter.setRoomTenantNames(new HashMap<>());
            }
        });
    }

    // lọc + tkiem
    private void applyFilters(){
        String keyword = edtSearchRoom.getText().toString().trim().toLowerCase();  // chuan hoa nd tim kiem
        List<Room> filtered = new ArrayList<>();
        for  (Room r: allRooms) {
            // ddk1: khớp tầng theo chip lọc
            boolean matchFloor = (selectedFloorFilter == 0) || (r.floor  == selectedFloorFilter);
            // Tra cứu tên khách thuê đại diện của phòng hiện tại từ Map
            String tenantName = (r.roomId != null) ? roomTenantNamesMap.get(r.roomId.trim()):null;
            // ddk2: khớp theo từ khóa tìm kiếm
            boolean matchKeyword = ValidationUtils.isEmpty(keyword)
                    || (!ValidationUtils.isEmpty(r.roomName) && r.roomName.toLowerCase().contains(keyword))
                    || (!ValidationUtils.isEmpty(r.description)&& r.description.toLowerCase().contains(keyword))
                    || (!ValidationUtils.isEmpty(tenantName) && tenantName.toLowerCase().contains(keyword));
            // Chỉ thêm phòng vào danh sách hiển thị nếu thỏa mãn 2 dk trên
            if (matchFloor && matchKeyword) {
                filtered.add(r);
            }
        }
        tvRoomShowingCount.setText("Hiển thi: "+filtered.size()+"/"+allRooms.size()+" phòng");
        // Đẩy danh sách phòng đã lọc sang Adapter để cập nhật RecyclerView
        if(roomAdapter != null){
            roomAdapter.setRoomList(filtered);
        }

    }
    // cuộn màn tới form
    private void scrollToForm() {
        cardRoomForm.post(() -> {
            scrollView.smoothScrollTo(0, cardRoomForm.getTop());
            edtRoomName.requestFocus();
        });
    }
    // thêm ms
    private void openFormAdd(){
        edidtingRoom = null; // mặc định cho thao tác thêm ms
        tvFormTitle.setText("Thêm phòng mới");
        tvFormSubtitle.setText("Nhập thông tin trọ cần tạo");
        btSaveRoom.setText("Lưu thông tin");
        edtRoomName.setText("");
        edtRoomDesc.setText("");
        edtRoomArea.setText("");
        edtRoomDeposit.setText("");
        edtRoomPrice.setText("");
        spRoomFloor.setSelection(0); // chọn tầng mặc định bđ là 1
        cloneCount =1 ;// đặt số nhân bản về 1
        tvCloneCount.setText("1");
        layoutCloneRoom.setVisibility(View.VISIBLE);
        cardRoomForm.setVisibility(View.VISIBLE);
        scrollToForm();
        fillfromPriceConfig(); // gọi hàm cập nhật các trg nếu có set giá
    }
    // cập nhật các trường được set giá ở setting
    private void fillfromPriceConfig(){
        if(ValidationUtils.isEmpty(buildingId) || settingsRepository==null) return;
        settingsRepository.getPriceConfig(buildingId, new SettingsRepository.GetPriceConfigCallback() {
            @Override
            public void onSuccess(PriceConfig config) {
                if(!isAdded() || config==null || edidtingRoom!=null) return;
                if(config.defaultRoomPrice>0 && edtRoomPrice.getText().toString().trim().isEmpty()){
                    edtRoomPrice.setText(String.valueOf((long) config.defaultRoomPrice));
                }
                if(config.defaultDeposit > 0 && edtRoomDeposit.getText().toString().trim().isEmpty()){
                    edtRoomDeposit.setText(String.valueOf((long) config.defaultDeposit));
                }
            }

            @Override
            public void onError(String message) {
// Không có cấu hình hoặc gặp lỗi tải thì giữ trống để người dùng tự nhập
            }
        });
    }
    // chỉnh sửa
    private void openFormEdit(Room room){
        edidtingRoom = room;
        tvFormTitle.setText("Cập nhật phòng "+room.roomName);
        tvFormSubtitle.setText("chỉnh sửa thông tin phòng trọ");
        btSaveRoom.setText("Cập nhật thông tin");
        // đổ dlieu phòng htai lên các ô nhập
        edtRoomName.setText(room.roomName);
        edtRoomArea.setText(room.area>0 ? String.valueOf((int) room.area):"");
        edtRoomDesc.setText(room.description != null ? room.description:"");
        edtRoomDeposit.setText(String.valueOf((long) room.deposit));
        edtRoomPrice.setText(String.valueOf((long) room.roomPrice));
        /* Lấy đúng vtri tầng trên spinner và chọn
        totalflo là tổng tất cả tầng, room.flo là p ở tầng mấy
        => TH1: dlieu k đổi => spinnẻ chọn đúng taangf tại room.floor
        =>TH2: dlieu thay đổi => user đổi totalfloor ở màn tòa nhà
        (vd room.flo tại 5 nma totalfloor lại thay đổi chỉ còn 3)  => so sanh và lấy min  => sau đó tìm max (để k bị bao h bị âm)
         */
        int flo = Math.max(0,Math.min(room.floor-1,totalFloors-1));
        spRoomFloor.setSelection(flo);
        layoutCloneRoom.setVisibility(View.GONE);
        cardRoomForm.setVisibility(View.VISIBLE);
        scrollToForm();
    }
    // đóng form
    private void closeForm(){
        edidtingRoom = null; // Đưa chế độ chỉnh sửa về null (thêm ms)
        cardRoomForm.setVisibility(View.GONE);
    }
    // lưu
    private void saveRoomForm(){
        String name = edtRoomName.getText().toString().trim();
        String price = edtRoomPrice.getText().toString().trim();
        String deposit = edtRoomDeposit.getText().toString().trim();
        String desc = edtRoomDesc.getText().toString().trim();
        String area = edtRoomArea.getText().toString().trim();
        int floor = spRoomFloor.getSelectedItemPosition()+1;  // tầng 1 = get...+ 1 (vtri bắt đầu là 0)
        // bắt buộc nhập thông tin
        if (ValidationUtils.isEmpty(name)){
            edtRoomName.setError("Vui lòng nhập tên/mã/số phòng trọ!");
            return;
        }
        if (ValidationUtils.isEmpty(price) || ValidationUtils.isEmpty(deposit)){
            edtRoomPrice.setError("Vui lòng nhập đầy đủ giá tiền của phòng trọ!");
            edtRoomDeposit.setError("Vui lòng nhập đầy đủ giá tiền cọc của phòng trọ!");
            return;
        }
        // Kiểm tra trùng tên phòng trong cùng tòa nhà
        if (edidtingRoom == null) {
            if (cloneCount == 1) {
                if (isDuplicateRoomName(name, null)) {
                    edtRoomName.setError("Tên phòng \"" + name + "\" đã tồn tại trong tòa nhà này!");
                    edtRoomName.requestFocus();
                    return;
                }
            } else {
                for (int i = 1; i <= cloneCount; i++) {
                    String clonedName = name + " (" + i + " )";
                    if (isDuplicateRoomName(clonedName, null)) {
                        edtRoomName.setError("Tên phòng \"" + clonedName + "\" đã tồn tại!");
                        edtRoomName.requestFocus();
                        return;
                    }
                }
            }
        } else {
            if (isDuplicateRoomName(name, edidtingRoom.roomId)) {
                edtRoomName.setError("Tên phòng \"" + name + "\" đã được dùng cho phòng khác!");
                edtRoomName.requestFocus();
                return;
            }
        }
        // chuyển chuỗi số => kiểu số thực
        double price1 = Double.parseDouble(price);
        double deposit1 = Double.parseDouble(deposit);
        double area1 = ValidationUtils.isEmpty(area) ? 0 : Double.parseDouble(area);

        DialogUtils.showLoadingDialog(requireContext(),edidtingRoom==null ? "Đang lưu phòng trọ..." : "Đang cập nhật...");

        if (edidtingRoom==null){
            // nếu tạo ms 1 phòng
            if (cloneCount==1){
                // gom các thông tin vào 1 dtg room duy nhất
                Room room = buildingRoomObject(name,floor,area1,price1,deposit1,desc);
                roomRepository.addRoom(room,new RoomRepository.OnActionCompleteListener(){
                    @Override
                    public void onSuccess() {
                        DialogUtils.dismissLoadingDialog();
                        if(!isAdded()) return;
                        Toast.makeText(requireContext(),"Tạo phòng mới thành công!",Toast.LENGTH_LONG).show();
                        closeForm();
                        loadRooms();
                    }
                    @Override
                    public void onFailure(Exception e) {
                        DialogUtils.dismissLoadingDialog();
                        if(!isAdded()) return;
                        Toast.makeText(requireContext(),"Lỗi: "+e.getMessage(),Toast.LENGTH_LONG).show();
                    }
                });
                // neesu tạo > 1 (nhân bản)
            } else {
                // tạo 1 ds gom các p cần tạo lại
                List<Room> rooms = new ArrayList<>();
                for (int i = 1; i<= cloneCount;i++) {
                    // nối thêm thu tu vào sau name phòng  =>ob  đóng gói thông tin => bỏ vào ds rooms
                    rooms.add(buildingRoomObject(name + " ("+i+" )",floor,area1,price1,deposit1,desc));
                }
                // gửi nguyên ds đến repos trong 1 lần
                roomRepository.addMultipleRooms(rooms, new RoomRepository.OnActionCompleteListener() {
                    @Override
                    public void onSuccess() {
                        DialogUtils.dismissLoadingDialog();
                         if (!isAdded()) return;
                         Toast.makeText(requireContext(),"Đã tạo thành công "+cloneCount+" phòng trọ!",Toast.LENGTH_LONG).show();
                         closeForm();
                         loadRooms();
                    }
                    @Override
                    public void onFailure(Exception e) {
                        DialogUtils.dismissLoadingDialog();
                        if(!isAdded()) return;
                        Toast.makeText(requireContext(),"Lỗi: "+e.getMessage(),Toast.LENGTH_LONG).show();
                    }
                });
            }
        } else {
            // TH chỉnh sửa phòng
            edidtingRoom.roomName =name;
            edidtingRoom.floor  =floor;
            edidtingRoom.area = area1;
            edidtingRoom.roomPrice=price1;
            edidtingRoom.description=desc;
            edidtingRoom.deposit=deposit1;

            roomRepository.updateRoom(edidtingRoom, new RoomRepository.OnActionCompleteListener() {
                @Override
                public void onSuccess() {
                    DialogUtils.dismissLoadingDialog();
                    if(!isAdded()) return;
                    Toast.makeText(requireContext(),"Đã cập nhật thông tin thành công!",Toast.LENGTH_LONG).show();
                    closeForm();
                    loadRooms();
                }
                @Override
                public void onFailure(Exception e) {
                    DialogUtils.dismissLoadingDialog();
                    if(!isAdded()) return;
                    Toast.makeText(requireContext(),"Lỗi cập nhật: "+e.getMessage(),Toast.LENGTH_LONG).show();
                }
            });
        }
    }
    private Room buildingRoomObject(String name, int floor,double area, double price, double deposit,String desc){
        Room room = new Room();
        room.buildingId = buildingId;
        room.roomName = name;
        room.floor = floor;
        room.area = area;
        room.roomPrice = price;
        room.deposit = deposit;
        room.description = desc;
        room.status = "VACANT";
        room.createdBy = currentUserId;
        return room;
    }
    //xóa
    private void deleteRoom(Room room){
        // k xóa p có ng đang thuê
        if ("OCCUPIED".equalsIgnoreCase(room.status)) {
            Toast.makeText(requireContext(),"Không thể xóa phòng đang có khách thuê!",Toast.LENGTH_LONG).show();
            return;
        }
        DialogUtils.showConfirmDialog(
                requireContext(),
                "Xóa phòng",
                "Bạn có chắc chắn muốn xóa \""+room.roomName+"\" không?",
                () -> {
                    DialogUtils.showLoadingDialog(requireContext(),"Đang xóa phòng...");
                    roomRepository.deleteRoom(room.roomId, new RoomRepository.OnActionCompleteListener() {
                        @Override
                        public void onSuccess() {
                            DialogUtils.dismissLoadingDialog();
                            if(!isAdded()) return;
                            Toast.makeText(requireContext(),"Đã xóa phòng",Toast.LENGTH_LONG).show();
                            loadRooms();
                        }
                        @Override
                        public void onFailure(Exception e) {
                            DialogUtils.dismissLoadingDialog();
                            if(!isAdded()) return;
                            Toast.makeText(requireContext(),"Lỗi xóa: "+e.getMessage(),Toast.LENGTH_LONG).show();
                        }
                    });
                }
        );
    }
    // update 3 thẻ thống kê: tổng, thuê, trống
    private void updateStas() {
        int total = allRooms.size();  // tổng p htai
        int occupied=0;
        for(Room r: allRooms) {
            if ("OCCUPIED".equalsIgnoreCase(r.status)){
                occupied++; // đếm so p dang thue
            }
        }
        int vacant = total - occupied; // tính số p trống
        // đưa dlieu lên textview
        tvStatTotal.setText(String.valueOf(total));
        tvStatOccupied.setText(String.valueOf(occupied));
        tvStatVacant.setText(String.valueOf(vacant));
        tvMeterSubtitle.setText(occupied + "/" + total + " phòng");
    }
    // tạo chip lọc theo từng tầng
    private void buildFloorChips(){
        layoutFloorChips.removeAllViews();  // xóa các các nút lọc cũ trong thành chứa của layout
        addFloorChip("Tất cả (" + allRooms.size() + ")",0); // thêm chip tất cả vs gtri là 0
        for (int floor =1; floor <= totalFloors;floor++){
            int countInFloor = 0;
            for (Room r: allRooms) {
                if (r.floor == floor) countInFloor++;
            }
            addFloorChip("Tầng "+floor+" ("+countInFloor +")",floor);  // vẽ chip lên màn hình  (vd Tầng 1 (5))
        }
    }
    // dựng nút chip và tô màu khi chọn nút
    private void addFloorChip(String label,int floorValue){
        TextView chip = new TextView(requireContext());
        chip.setText(label);
        chip.setTextSize(12f);
        chip.setSingleLine(true);
        chip.setPadding(34,16,34,16);
        // Thiết lập kích thước và khoảng cách lề phải giữa các chip
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMarginEnd(16);
        chip.setLayoutParams(params);
        // Đổi màu nền và màu chữ tùy theo chip này có đang được chọn hay không
        boolean isSelected =(selectedFloorFilter == floorValue);
        chip.setBackgroundTintList(null);
        //chip.setBackgroundResource(R.drawable.bg_chip_unselected);
        if (isSelected){
            chip.setBackgroundResource(R.drawable.bg_chip_selected);
            chip.setTextColor(ContextCompat.getColor(requireContext(),R.color.on_primary));
        } else {
            chip.setBackgroundResource(R.drawable.bg_chip_unselected);
            chip.setTextColor(ContextCompat.getColor(requireContext(),R.color.text_secondary));
        }
        // bấm nút => cập nhật tầng dc chọn , vẽ  lại màu và lọc ds p
        chip.setOnClickListener(v->{
            selectedFloorFilter = floorValue;
            buildFloorChips();
            applyFilters();
        });
        layoutFloorChips.addView(chip);  // cho chip vào layout
    }
    //Kiểm tra trùng tên phòng trong cùng tòa nhà (không phân biệt hoa/thường)
    private boolean isDuplicateRoomName(String candidateName, @Nullable String excludeRoomId) {
        if (candidateName == null) return false;
        String normalized = candidateName.trim().toLowerCase();
        for (Room r : allRooms) {
            if (excludeRoomId != null && excludeRoomId.equals(r.roomId)) {
                continue;
            }
            if (r.roomName != null && r.roomName.trim().toLowerCase().equals(normalized)) {
                return true;
            }
        }
        return false;
    }
}