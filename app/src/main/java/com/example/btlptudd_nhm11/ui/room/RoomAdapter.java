package com.example.btlptudd_nhm11.ui.room;

import android.content.Context;
import android.text.TextUtils;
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
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RoomAdapter extends RecyclerView.Adapter<RoomAdapter.RoomViewHolder> {
    // Map lưu tên người đại diện ký hợp đồng theo roomId (hoặc documentId của phòng)
    private final Map<String, String> roomTenantNames = new HashMap<>();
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
    // Cập nhật bản đồ tên người đại diện ký hợp đồng theo từng phòng
    public void setRoomTenantNames(Map<String, String> tenantNameByRoomId) {
        roomTenantNames.clear();
        if (tenantNameByRoomId != null) {
            for (Map.Entry<String, String> entry : tenantNameByRoomId.entrySet()) {
                if (!TextUtils.isEmpty(entry.getKey()) && !TextUtils.isEmpty(entry.getValue())) {
                    roomTenantNames.put(entry.getKey().trim(), entry.getValue().trim());
                }
            }
        }
        notifyDataSetChanged();
    }

    private String resolveTenantDisplay(Room room) {
        if (room != null && !TextUtils.isEmpty(room.roomId)) {
            String mappedName = roomTenantNames.get(room.roomId.trim());
            if (!TextUtils.isEmpty(mappedName)) {
                return  mappedName;
            }
        }
        return "● Đã có khách thuê";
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
        holder.tvRoomPrice.setText(formatCompactPrice(room.roomPrice)+"/th");
        holder.tvRoomDeposit.setText(formatCompactPrice(room.deposit));
        // trạng thái p
        boolean isOccupied = "OCCUPIED".equalsIgnoreCase(room.status);
        if (isOccupied) {
            holder.tvRoomStatus.setText("Đang thuê");
            holder.tvRoomStatus.setBackgroundResource(R.drawable.bg_status_success);
            holder.tvRoomStatus.setTextColor(ContextCompat.getColor(context,R.color.success));
// Hiển thị tên người đại diện ký hợp đồng nếu có, fallback về nhãn mặc định nếu chưa map được
            holder.tvTenantInfo.setText(resolveTenantDisplay(room));
            holder.tvTenantInfo.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
            android.graphics.drawable.Drawable icon = ContextCompat.getDrawable(context, R.drawable.ic_account); // đổi thành tên drawable icon của bạn nếu khác
            if (icon != null) {
                icon.setTint(ContextCompat.getColor(context, R.color.text_primary));
                int size = (int) (14 * context.getResources().getDisplayMetrics().density);
                icon.setBounds(0, 0, size, size);
                holder.tvTenantInfo.setCompoundDrawables(icon, null, null, null);
                holder.tvTenantInfo.setCompoundDrawablePadding((int) (6 * context.getResources().getDisplayMetrics().density));
            }
            holder.btAddTenant.setText("Cập nhật khách thuê"); // Đã có khách -> đổi chữ nút thành Sửa khách
        } else {
            holder.tvRoomStatus.setText("Còn trống");
            holder.tvRoomStatus.setBackgroundResource(R.drawable.bg_status_error);
            holder.tvRoomStatus.setTextColor(ContextCompat.getColor(context, R.color.error));

            holder.tvTenantInfo.setCompoundDrawables(null, null, null, null);
            holder.tvTenantInfo.setText("✓ Sẵn sàng dọn vào");
            holder.tvTenantInfo.setTextColor(ContextCompat.getColor(context, R.color.success));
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
    // thu ngắn giá tiền cho form 1x2
    // Quy đổi: >= 1.000.000.000 -> "B", >= 1.000.000 -> "M", >= 1.000 -> "K", dưới 1.000 -> "đ"
    private String formatCompactPrice(double amount) {
        if (amount <= 0) {
            return "0 đ";
        }
        double abs = Math.abs(amount);
        String sign = amount < 0 ? "-" : "";

        if (abs >= 1_000_000_000d) {
            double val = abs / 1_000_000_000d;
            return sign + formatTrimmedDecimal(val) + "B";
        }
        if (abs >= 1_000_000d) {
            double val = abs / 1_000_000d;
            return sign + formatTrimmedDecimal(val) + "M";
        }
        if (abs >= 1_000d) {
            double val = abs / 1_000d;
            return sign + formatTrimmedDecimal(val) + "K";
        }
        return sign + String.format(java.util.Locale.getDefault(), "%.0f đ", abs);
    }
    // Bỏ số 0 thập phân thừa (ví dụ: 4.0 -> "4", 4.5 -> "4.5")
    private String formatTrimmedDecimal(double value) {
        long roundedTenths = Math.round(value * 10.0);
        if (roundedTenths % 10 == 0) {
            return String.valueOf(roundedTenths / 10);
        }
        return String.format(java.util.Locale.getDefault(), "%.1f", roundedTenths / 10.0);
    }
}
