package com.example.btlptudd_nhm11.ui.room;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class RoomAdapter extends RecyclerView.Adapter<RoomAdapter.RoomViewHolder> {
    private List<Room> roomList = new ArrayList<>();  // tạo ds p cần hthi
    private  final boolean isAdmin;
    private final OnRoomActionListener listener; // gửi sk tương tác về frag/act cha
    //constructor nhận context để  ffocj quyền ng dùng
    public RoomAdapter(Context context, OnRoomActionListener listener) {
        SessionManager sessionManager = new SessionManager(context);
        this.isAdmin = sessionManager.isAdmin();
        this.listener = listener;
    }
    public interface OnRoomActionListener {
        void onAddTenant(Room room);  // nút thêm khách thue
        void onViewRoom(Room room);  // xem chi tiết p
        void onEditRoom(Room room); // sửa tt p
        void onDeleteRoom(Room room); // xóa p
    }
    // update ds p trong lưới
    public void setRoomList(List<Room> list){
        // gán ds mới nếu null thì tạo 1 ds rỗng
        this.roomList = list != null ? list : new ArrayList<>();
        notifyDataSetChanged();
    }
    @NonNull
    @Override
    public RoomViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_room,parent,false);
        return new RoomViewHolder(view);
    }
    // gán dliu p vtri position, tô màu stats và gắn sk
    @Override
    public void onBindViewHolder(@NonNull RoomAdapter.RoomViewHolder holder, int position) {
        Room room = roomList.get(position);
        Context context = holder.itemView.getContext();
        // hthi mã ngắn trên nhãn (badge) và ten p
        String name = room.roomName != null ? room.roomName : "Phòng";
        holder.tvRoomCode.setText(name.replace("Phòng ","").replace("P.","")); // thay phòng => p.
        holder.tvRoomName.setText(name);
        // mô tả gắn cùng vs dtich và tầng
        // ktra (null) => có tồn tai k và nếu có thì có chứa ktu k
        String desc = (room.description != null && !room.description.isEmpty()) ? " • " + room.description : "";
        holder.tvRoomMeta.setText("Tầng "+room.floor + " • " +(int) room.area+ "m²" + desc );
        // gia thue + coc
        holder.tvRoomPrice.setText(FormatUtils.formatCurrency(room.roomPrice)+"/th");
        holder.tvRoomDeposit.setText(FormatUtils.formatCurrency(room.deposit));
        // trạng thái p
        boolean isOccupied = "OCCUPIED".equalsIgnoreCase(room.status);
        if (isOccupied) {
            holder.tvRoomStatus.setText("Đang thuê");
            holder.tvRoomStatus.setBackgroundResource(R.drawable.bg_status_success);
            holder.tvRoomStatus.setTextColor(ContextCompat.getColor(context,R.color.success));
            // để tạm thoiwf tt khách
            holder.tvTenantInfo.setText("● Đã có khách thuê");
            holder.tvTenantInfo.setTextColor(ContextCompat.getColor(context, R.color.success));
            holder.btAddTenant.setText("Cập nhật khách thuê"); // Đã có khách -> đổi chữ nút thành Sửa khách
        } else {
            holder.tvRoomStatus.setText("Còn trống");
            holder.tvRoomStatus.setBackgroundResource(R.drawable.bg_status_error);
            holder.tvRoomStatus.setTextColor(ContextCompat.getColor(context, R.color.error));
// tạm thời
            holder.tvTenantInfo.setText("✓ Sẵn sàng dọn vào");
            holder.tvTenantInfo.setTextColor(ContextCompat.getColor(context, R.color.error));
            // Chưa có khách -> giữ nút thêm Khách thuê
            holder.btAddTenant.setText("+ Thêm Khách thuê");
        }
        // chỉ nút more chỉ hiện bên admin
        if (isAdmin) {
            holder.btRoomMore.setVisibility(View.VISIBLE);
            holder.btRoomMore.setOnClickListener(v -> showAdminPopup(v,room));
        } else {
            holder.btRoomMore.setVisibility(View.GONE);
            holder.btRoomMore.setOnClickListener(null);
        }
        holder.btAddTenant.setOnClickListener(v->listener.onAddTenant(room));
        holder.btViewRoom.setOnClickListener(v->listener.onViewRoom(room));
    }
    // POPup gồm sửa - xóa
    private void showAdminPopup(View anchorView, Room room) {
        // thao menu thả sửa-xóa
        PopupMenu popup = new PopupMenu(anchorView.getContext(),anchorView);
        popup.getMenu().add(0,1,0,"Sửa");
        popup.getMenu().add(0,2,1,"Xóa");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1){
                listener.onEditRoom(room);
                return true;
            } else if (item.getItemId()==2) {
                listener.onDeleteRoom(room);
                return true;
            }
            return false;
        });
        popup.show();
    }
    @Override
    public int getItemCount() {
        return roomList.size();
    }

    public class RoomViewHolder extends RecyclerView.ViewHolder {
        TextView tvRoomCode, tvRoomStatus,tvRoomName,tvRoomMeta, tvRoomPrice,tvRoomDeposit,tvTenantInfo;  // meta: thong tin phu
        ImageButton btRoomMore;
        MaterialButton btAddTenant, btViewRoom;
        public RoomViewHolder(@NonNull View itemView) {
            super(itemView);
            tvRoomCode = itemView.findViewById(R.id.tv_room_code);
            tvRoomStatus = itemView.findViewById(R.id.tv_room_status);
            tvRoomName = itemView.findViewById(R.id.tv_room_name);
            tvRoomMeta = itemView.findViewById(R.id.tv_room_meta);
            tvRoomPrice = itemView.findViewById(R.id.tv_room_price) ;
            tvRoomDeposit = itemView.findViewById(R.id.tv_room_deposit);
            tvTenantInfo = itemView.findViewById(R.id.tv_room_tenant_info);
            btAddTenant = itemView.findViewById(R.id.bt_add_tenant);
            btViewRoom = itemView.findViewById(R.id.bt_view_room);
            btRoomMore = itemView.findViewById(R.id.bt_room_more);
        }
    }
}
