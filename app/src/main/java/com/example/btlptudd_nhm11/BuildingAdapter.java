package com.example.btlptudd_nhm11;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.core.firebase.BuildingRepository;
import com.example.btlptudd_nhm11.core.firebase.RoomRepository;
import com.example.btlptudd_nhm11.core.models.Building;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BuildingAdapter extends RecyclerView.Adapter<BuildingAdapter.BuildingViewHolder> {
    private final OnBuildingActionListener listener;  // interface gửi sk bấm nút về cho bên frag cha
    private final boolean isAdmin;  // phân quyền chỉ cho admin có thao tác sửa/xóa
    private final RoomRepository roomRepository;
    // lưu thống kế của tòa nhà trên ram
    // key (string) là id tòa nhà, value là int[]: mảng có 3 ptu" tổng, phòng trống và ang thuê
    private  final Map<String, int[]> statsCache = new HashMap<>();  // tránh gọi lại firestore ltuc khi gn dùng cuộn ds lên xuống
    private List<Building> buildingList = new ArrayList<>();  // ds tnha đang hiện tren recyclerView

    public BuildingAdapter(OnBuildingActionListener listener, boolean isAdmin, RoomRepository roomRepository) {
        this.listener = listener;
        this.isAdmin = isAdmin;
        this.roomRepository = roomRepository;
    }
    public interface OnBuildingActionListener{
        void onEditBuilding(Building building);   // sửa
        void onDeleteBuilding(Building building);  // xóa
        void onViewRooms(Building building); // xem ds phòng

    }
// cập nhật ds tòa nhà khi tải tuwf server lên or khi tkiem
    public void setBuildingList(List<Building> buildingList) {
        // building khác null thì gán còn = null thì khởi tạo 1 ds rỗng để thay ds đó
        if (buildingList !=null){
            this.buildingList = buildingList;
        } else {
            this.buildingList = new ArrayList<>();
        }
        this.statsCache.clear(); // xóa cache cũ khi lm ms
        notifyDataSetChanged();
    }
    @NonNull
    @Override
    public BuildingAdapter.BuildingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_building,parent,false);
        return new BuildingViewHolder(view); // bọc view trong viewHolderd tái dùng khi cuộn
    }
    public class BuildingViewHolder extends RecyclerView.ViewHolder {
        TextView tvTenToaNha, tvSoTang, tvDiaChi, tvSoPhong, tvDangThue, tvDangTrong;
        LinearLayout layoutAdminActions;
        MaterialButton btSua, btXoa, btXemDsPhong;
        public BuildingViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTenToaNha = itemView.findViewById(R.id.ten_toa_nha);
            tvDiaChi = itemView.findViewById(R.id.dia_chi_tnha);
            tvSoTang=itemView.findViewById(R.id.so_tang);
            tvSoPhong = itemView.findViewById(R.id.so_phong);
            tvDangThue = itemView.findViewById(R.id.p_dang_thue);
            tvDangTrong = itemView.findViewById(R.id.p_dang_trong);
            layoutAdminActions = itemView.findViewById(R.id.layoutAdminActions);
            btSua = itemView.findViewById(R.id.bt_sua_tnha);
            btXoa = itemView.findViewById(R.id.bt_xoa_tnha);
            btXemDsPhong = itemView.findViewById(R.id.bt_xem_ds_tn);
        }
    }
    @Override
    public void onBindViewHolder(@NonNull BuildingAdapter.BuildingViewHolder holder, int position) {
        Building building = buildingList.get(position);
        // đổ tt từ database lên giao diện
        // ktra tn tnha có null k nếu k lấy tên đó ra còn nếu null thì để lad tòa nhà
        holder.tvTenToaNha.setText(building.buildingName!=null? building.buildingName:"Tòa nhà");
        holder.tvDiaChi.setText(building.address!=null? building.address:"Chưa cập nhật địa chỉ");
        holder.tvSoTang.setText(building.totalFloors+" tầng");
        if (isAdmin){
            holder.layoutAdminActions.setVisibility(View.VISIBLE);
            holder.btSua.setOnClickListener(v -> listener.onEditBuilding(building));
            holder.btXoa.setOnClickListener(v-> listener.onDeleteBuilding(building));
        } else {
            holder.layoutAdminActions.setVisibility(View.GONE);
            holder.btSua.setOnClickListener(null);
            holder.btXoa.setOnClickListener(null);
        }
        // admin và nv đều có thể dùng
        holder.btXemDsPhong.setOnClickListener(v-> listener.onViewRooms(building));
        // hthi tke so phong
        String targetBuildingId = building.buildingId;
        holder.itemView.setTag(targetBuildingId); // gắn id tnha htai vào tag của itemview đề nhân diện viewholder đg giữ tnah nào
        if (targetBuildingId != null && statsCache.containsKey(targetBuildingId)) {
            // đã có dlieu trong cache => lấy ra
            int[] cachedStats = statsCache.get(targetBuildingId);
            if (cachedStats != null) {
                holder.tvSoPhong.setText(cachedStats[0]+" phòng");
                holder.tvDangThue.setText(cachedStats[1]+" phòng");
                holder.tvTenToaNha.setText(cachedStats[2]+" phòng");
            }
        } else {
            // ch có trong cache => hthi tạm số liệu mặc định (dành cho lần đầu tiên mở màn khi chưa có cache)
            int totalRoomsInDb1 = building.totalRooms;
            holder.tvSoPhong.setText(totalRoomsInDb1+" phòng");
            holder.tvDangThue.setText("0 phòng");
            holder.tvDangTrong.setText(totalRoomsInDb1+" phòng");
            // gọi firestore truy vấn số phòng thực tế (khi gọi firestore => dữ liệu luu vào cache => gọi ra => quay về TH if bên trên)
            //ktra để đảm bảo mã id hợp lệ (k bi null or là chuỗi roonxg), đtg kết nối đến phòng đc khởi tạo
            if (targetBuildingId != null && !targetBuildingId.isEmpty() && roomRepository!=null){
                roomRepository.getRoomStatsByBuilding(targetBuildingId,((totalRoomsInDb, occupiedCount, vacantCount) -> {
                    // xử lý TH nếu phòng >0 => đã co dlieu trong firebase nếu k (chỉ ms tạo tòa nhà ch vo tạo p) thì để mặc định số phòng theo totalroom trc đó
                    int displayTotal = totalRoomsInDb > 0 ? totalRoomsInDb : building.totalRooms;
                    // lưu kq vừa tải về vào cache
                    statsCache.put(targetBuildingId,new int[]{displayTotal,occupiedCount,vacantCount});
                    // ktra xem viewholder còn đang hthi đúng toa nhà ban k
                    // nếu ng dùng cuộn sang tòa khác => tag đổi => dừng k gán dlieu
                    if (!targetBuildingId.equals(holder.itemView.getTag())) return;
                    // Cap nhat dlieu lên
                    holder.tvSoPhong.setText(displayTotal+" phòng");
                    holder.tvDangThue.setText(occupiedCount+" phòng");
                    holder.tvDangTrong.setText(vacantCount+" phòng");
                }));
            }
        }
    }
    @Override
    public int getItemCount() {
        // trả về tổng số tnha
        return buildingList.size();
    }
}