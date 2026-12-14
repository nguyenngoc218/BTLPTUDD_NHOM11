package com.example.btlptudd_nhm11.ui.building;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.MainActivity;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.ui.room.RoomFragment;
import com.example.btlptudd_nhm11.core.firebase.BuildingRepository;
import com.example.btlptudd_nhm11.core.firebase.RoomRepository;
import com.example.btlptudd_nhm11.core.models.Building;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

public class BuildingFragment extends Fragment {
    // Thành phần cuộn, header thống kê và tìm kiếm
    private NestedScrollView scrollView;
    private TextView tvSoToaNha, tvFormTitle;
    private EditText edtTimKiem;
    private MaterialButton btThemToaNha;

    // Form Thêm
    private MaterialCardView cardFormToaNha;
    private EditText edtTenToaNha, edtDiaChi, edtSoTang, edtSoPhong;
    private MaterialButton btLuuToaNha, btHuyToaNha;

    // Trạng thái tải và danh sách tòa nhà
    private ProgressBar progressLoading;
    private RecyclerView rvToaNha;

    private SessionManager sessionManager;
    private BuildingRepository buildingRepository;
    private RoomRepository roomRepository;
    private BuildingAdapter adap;
    private boolean isAdmin = false; // xđ user htai có là admin k
    private String currentUserId = "";  // id ng dùng đăng nhập vào
    private Building editingBuilding = null; // null cho tòa nhà owr cdo chỉnh sửa (thêm ms)
    // khoi tao 1 ds rỗng chứa toàn bộ ds toa nha, final : k gán 1 lần nx vào chỗ khác
    private  final List<Building> fullBuildingList = new ArrayList<>();

    private boolean openAddOnStart = false;  // tự bật form thêm ới khi bấm nút thêm (mặc điịnh ban đầu là đóng)
    private static final String ARG_OPEN_ADD_FORM = "open_add_form";
    public static BuildingFragment newInstance(boolean openAddFormImmediately){
        BuildingFragment fragment = new BuildingFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_OPEN_ADD_FORM,openAddFormImmediately);
        fragment.setArguments(args);
        return  fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if(getArguments() !=null){
            openAddOnStart = getArguments().getBoolean(ARG_OPEN_ADD_FORM,false);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_building, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // tạo sessionManager = context từ fragment để đọc thông tin phiên đăng nhập
        SessionManager sessionManager = new SessionManager(requireContext());
        isAdmin = sessionManager.isAdmin();
        // ktra id ng dùng nếu rỗng thì gán = chuỗi rỗng
        currentUserId = sessionManager.getCurrentUserId() != null ? sessionManager.getCurrentUserId():"";
        initViews(view);
        setupRecyclerView();
        setupRoleBasedUI();
        setupEvents();
        loadBuildings();
        if(isAdmin && openAddOnStart){
            openFormAdd();
            openAddOnStart =false;
        }
    }
    // ánh xạ view
    private void initViews(View view) {
        scrollView = view.findViewById(R.id.cuon);
        tvSoToaNha = view.findViewById(R.id.so_toa_nha);
        edtTimKiem = view.findViewById(R.id.tk_toa_nha);
        btThemToaNha = view.findViewById(R.id.bt_them_toa_nha);

        cardFormToaNha = view.findViewById(R.id.card_form_toa_nha);
        tvFormTitle = view.findViewById(R.id.tv_form_title);
        edtTenToaNha = view.findViewById(R.id.ten_tnha);
        edtDiaChi = view.findViewById(R.id.dc_tnha);
        edtSoTang = view.findViewById(R.id.so_tang);
        edtSoPhong = view.findViewById(R.id.so_phong);
        btLuuToaNha = view.findViewById(R.id.bt_luu_tnha);
        btHuyToaNha = view.findViewById(R.id.bt_huy_tnha);

        progressLoading = view.findViewById(R.id.progressLoading);
        rvToaNha = view.findViewById(R.id.rv_tnha);
        buildingRepository = new BuildingRepository();
        roomRepository = new RoomRepository();
    }
    private void setupRoleBasedUI() {
        if (isAdmin) {
            btThemToaNha.setVisibility(View.VISIBLE);  // hiện nút thêm
        } else {
            btThemToaNha.setVisibility(View.GONE);
            cardFormToaNha.setVisibility(View.GONE);
        }
    }
    // ds các tòa nhà và xử lý thao tác trong từng item
    private void setupRecyclerView() {
        // hthi các item trong ds tnha
        rvToaNha.setLayoutManager(new LinearLayoutManager(requireContext()));
        adap = new BuildingAdapter(new BuildingAdapter.OnBuildingActionListener(){
                    @Override
                    public void onEditBuilding(Building building) {
                        openFormEdit(building);
                    }
                    @Override
                    public void onDeleteBuilding(Building building) {
                        deleteBuilding(building);
                    }

                    @Override
                    public void onViewRooms(Building building) {
                        // tô màu cho tab Phòng trọ
                        if(getActivity() instanceof MainActivity){
                            ((MainActivity) requireActivity()).highlightBottomTab(R.id.nav_rooms);
                        }
                        RoomFragment roomFragment = RoomFragment.newInstance(
                                building.buildingId,
                                building.buildingName,
                                building.totalFloors
                        );
                        // chuyen man sang frag khac
                        // gets... => them-xoa-thaythe-an/hien cac frag cuar man
                        requireActivity().getSupportFragmentManager()
                                .beginTransaction()// bat dau thay doi Fragment
                                .replace(R.id.nav_host_fragment,roomFragment)  // thay doi tren thanh dieu huong
                                .addToBackStack("room_fragment")  // de co the quay lai bang nut back vs man cua nhan vien
                                .commit();
                    }
                }, isAdmin, roomRepository);
        rvToaNha.setAdapter(adap);
    }
    private void setupEvents() {
        btThemToaNha.setOnClickListener(v -> openFormAdd()); // ấn nút thêm => mở form thêm
        btLuuToaNha.setOnClickListener(v -> saveBuilding());
        btHuyToaNha.setOnClickListener(v -> closeForm());
        edtTimKiem.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {  //s la nd ms nhap trong o tkiem
                filterBuildings(s.toString());  // chuyen nd sang string => loc ds
            }
        });
    }
    // lấy ds từ reposi và  update lên ui
    private void loadBuildings() {
        progressLoading.setVisibility(View.VISIBLE); // đg tải dlieu
        // yc repos laays tnha, truyen vtro va id de repos co the loc quyen truy cap
        buildingRepository.getBuildings(isAdmin, currentUserId, new BuildingRepository.OnBuildingsLoadedListener() {
            @Override
            public void onSuccess(List<Building> buildings) {
                if (!isAdded()) return;
                progressLoading.setVisibility(View.GONE);
                fullBuildingList.clear(); // xoas dlieu cu trc do
                fullBuildingList.addAll(buildings);
                tvSoToaNha.setText(fullBuildingList.size()+" Tòa nhà"); // cập nhật số tnha lên textview
                filterBuildings(edtTimKiem.getText().toString()); // ap dung keyw htai sau khi tari xong (k lm mat dk tim kiem ng dung dien vao o tkiem)
            }
            @Override
            public void onFailure(Exception e) {
                if(!isAdded()) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(),"Lỗi tải dữ liệu: "+e.getMessage(),Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // đóng loading dialog khi rời màn
        DialogUtils.dismissLoadingDialog();
    }
    // form thêm ms
    private void openFormAdd(){
        editingBuilding = null;
        tvFormTitle.setText("THÊM TÒA NHÀ MỚI");
        edtTenToaNha.setText("");
        edtDiaChi.setText("");
        edtSoTang.setText("");
        edtSoPhong.setText("");
        cardFormToaNha.setVisibility(View.VISIBLE);
        scrollView.post(() ->{
            // cuộn tới vtri của form
            scrollView.smoothScrollTo(0,cardFormToaNha.getTop());
            edtTenToaNha.requestFocus(); // đặt con trỏ đầu tiên vào ô
        });
    }
    // form ở chế độ chỉnh sửa tt tnha
    private void openFormEdit(Building building){
        editingBuilding = building;
        tvFormTitle.setText("CẬP NHẬT THÔNG TIN TÒA NHÀ");
        edtTenToaNha.setText(building.buildingName);
        edtDiaChi.setText(building.address);
        edtSoTang.setText(String.valueOf(building.totalFloors));  // chuyeern sang dạng string
        edtSoPhong.setText(String.valueOf(building.totalRooms));
        cardFormToaNha.setVisibility(View.VISIBLE);
        scrollView.post(() -> {
            scrollView.smoothScrollTo(0,cardFormToaNha.getTop());
            edtTenToaNha.requestFocus();
        });
    }
    // đóng form, xóa trạng thái chỉnh sửa
    private void closeForm(){
        editingBuilding = null;  // đặt dtg nếu đang là sửa cx về null;
        cardFormToaNha.setVisibility(View.GONE);
    }
    // lưu dữ liệu trong form khi thêm ms or chỉnh sửa
    private void saveBuilding(){
        String name  = edtTenToaNha.getText().toString().trim();
        String address  = edtDiaChi.getText().toString().trim();
        String floor  = edtSoTang.getText().toString().trim();
        String room  = edtSoPhong.getText().toString().trim();
        if (ValidationUtils.isEmpty(name)) {
            // nếu tên trống => k lưu và hiện lỗi
            edtTenToaNha.setError("Vui lòng nhập tên tòa nhà!");
            edtTenToaNha.requestFocus();
            return;
        }
        if (ValidationUtils.isEmpty(address)) {
            edtDiaChi.setError("Vui lòng nhập địa chỉ tòa nhà!");
            edtDiaChi.requestFocus();
            return;
        }
        if (ValidationUtils.isEmpty(floor) ) {
            edtSoTang.setError("Vui lòng nhập số tầng của tòa nhà!");
            edtSoTang.requestFocus();
            return;
        }
        if (ValidationUtils.isEmpty(room)) {
            edtSoPhong.setError("Vui lòng nhập số phòng của tòa nhà!");
            edtSoPhong.requestFocus();
            return;
        }
        // chuyển string => int để lưu vào model
        int totalFloors = Integer.parseInt(floor);
        int totalRooms = Integer.parseInt(room);
        // hiện dialog chờ tướng ứng vs nd
        DialogUtils.showLoadingDialog(requireContext(),editingBuilding==null ? "Đang thêm tòa nhà..." : "Đang cập nhật...");
        if (editingBuilding == null){
            Building newBuilding = new Building(); // Tạo đtg model building ms để gom tt ms
            newBuilding.buildingName = name;
            newBuilding.address = address;
            newBuilding.totalFloors = totalFloors;
            newBuilding.totalRooms = totalRooms;
            newBuilding.createdBy =  currentUserId;
            // gọi reposi để thêm tòa nhà vào => ghi lên firebase
            buildingRepository.addBuilding(newBuilding, new BuildingRepository.OnActionCompleteListener() {
                @Override
                // khi thêm/ cập nhật tcong
                public void onSuccess() {
                    DialogUtils.dismissLoadingDialog();
                    if(!isAdded()) return;  // nếu frag bị tách khỏi màn hình (ng dùng tắt để thoats) thì dừng lại k chạy các lệnh bên dưới nx
                    Toast.makeText(requireContext(),"Thêm toà nhà thành công!",Toast.LENGTH_LONG).show();
                    closeForm();
                    loadBuildings();  // lấy ds tnha từ repos
                }
                @Override
                public void onFailure(Exception e) {
                    DialogUtils.dismissLoadingDialog();
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(),"Thêm thất bai: "+e.getMessage(),Toast.LENGTH_LONG).show();
                }
            });
            // nếu editingBuilding k null thì => cập nhật
        } else {
            editingBuilding.buildingName = name;
            editingBuilding.address = address;
            editingBuilding.totalFloors=totalFloors;
            editingBuilding.totalRooms=totalRooms;
            buildingRepository.updateBuilding(editingBuilding, new BuildingRepository.OnActionCompleteListener() {
                @Override
                public void onSuccess() {
                    DialogUtils.dismissLoadingDialog();
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(),"Cập nhật thành công!",Toast.LENGTH_LONG).show();
                    closeForm();
                    loadBuildings();
                }

                @Override
                public void onFailure(Exception e) {
                    DialogUtils.dismissLoadingDialog();
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(),"Cập nhật thất bại: "+e.getMessage(),Toast.LENGTH_LONG).show();
                }
            });
        }
    }
    // xóa tnha
    private  void  deleteBuilding(Building building){
        DialogUtils.showConfirmDialog(
                requireContext(), // lấy context hợp lệ của frag
                "Xác nhận xóa",  // tiêu đề hộp thoại
                "Bạn có chắc chắn muốn xóa tòa nhà\""+building.buildingName +"\" không?",
                ()->{  // đoạn này sẽ xảy ra khi sự kiện xóa bên trên đc thực hiện
                    DialogUtils.showLoadingDialog(requireContext(),"Đang xóa tòa nhà...");
                    // truyền id của tòa đó để truy vấn đến đúng các phòng trong đó
                    buildingRepository.deleteBuilding(building.buildingId, new BuildingRepository.OnActionCompleteListener() {
                        @Override
                        public void onSuccess() {
                            DialogUtils.dismissLoadingDialog();
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(),"Đã xóa tòa nhà",Toast.LENGTH_LONG).show();
                            loadBuildings(); // load lấy lại các tòa hiện có ừ reposi
                        }

                        @Override
                        public void onFailure(Exception e) {
                            DialogUtils.dismissLoadingDialog();
                            if(!isAdded()) return;
                            Toast.makeText(requireContext(),"Xóa thất bại: "+e.getMessage(),Toast.LENGTH_LONG).show();
                        }
                    });
                });
    }
    // Tkiem
    private void filterBuildings(String keyword){
        String query = keyword.trim().toLowerCase();
        if (ValidationUtils.isEmpty(query)){
            // k co keyw thi hthi tat ca
            adap.setBuildingList(fullBuildingList);
            return;
        }
        // tao ds cho kq loc
        List<Building> filtered = new ArrayList<>();
        for (Building b: fullBuildingList){
            // ktra ten tnha cos dlieu k va chua keyw k
            boolean matchName = !ValidationUtils.isEmpty(b.buildingName) && b.buildingName.toLowerCase().contains(query);
            boolean matchAddress = !ValidationUtils.isEmpty(b.address) && b.address.toLowerCase().contains(query);
            if (matchName || matchAddress){  // neu khop dua vao kq (list khoi tao o tren)
                filtered.add(b);
            }
        }
        adap.setBuildingList(filtered); // yc adap hthi ds kq da loc dc
    }
}