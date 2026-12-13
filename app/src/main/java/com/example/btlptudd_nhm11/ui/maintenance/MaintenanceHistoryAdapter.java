package com.example.btlptudd_nhm11.ui.maintenance;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.models.Maintenance;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;


public class MaintenanceHistoryAdapter extends RecyclerView.Adapter<MaintenanceHistoryAdapter.HistoryViewHolder> {
    // khởi tạo adap vs context và listener để xử lý khi user bấm xem chi tiết
    public MaintenanceHistoryAdapter(Context context, OnMaintenanceActionListener listener) {
        this.context = context;
        this.listener = listener;
    }

    // interface gửi sự kiện mở xem chi tiết kèm vtri phong về frag cha
    public interface OnMaintenanceActionListener {
        void onViewDetail(Maintenance maintenance,String roomDisplayLabel);
    }
    private final Context context;
    private final OnMaintenanceActionListener listener;
    private final List<Maintenance> items = new ArrayList<>();  // ds hthi
    private final Map<String,Room> roomMapById = new HashMap<>(); // map tra cứu theo roomId
    // định dạng ngày
    private final SimpleDateFormat shortDate = new SimpleDateFormat("dd/MM",Locale.getDefault());
    private final SimpleDateFormat full = new SimpleDateFormat("dd/MM/yyyy",Locale.getDefault());
// nạp ds p của tnha vào roomMapById để tra cứu tên p và số tầng rooif vẽ lại ds
    public void setRooms(List<Room> rooms) {
        roomMapById.clear();
        if(rooms != null){
            for(Room room : rooms){
                if(room != null && !ValidationUtils.isEmpty(room.roomId)){
                    roomMapById.put(room.roomId,room);
                }
            }
        }
        notifyDataSetChanged();
    }
    // cập nhật ds phiếu bảo trì hthi trên RecyclerView & ycau vẽ lại
    public void setItems(List<Maintenance> newItems) {
        items.clear();
        if(newItems != null){
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }
    // Trả về tên ngắn gọn của vị trí sự cố: "Khu chung" nếu roomId rỗng, tên phòng nếu tìm thấy, hoặc "Phòng" dự phòng
    public String getRoomShortLabel(String roomId) {
        // k gắn vs id cụ thể nào => chung
        if(ValidationUtils.isEmpty(roomId)){
            return "Khu chung";
        }
        // nếu có thì lấy room theo id
        Room room = roomMapById.get(roomId);
        // tìm đc p và tên hợp lệ
        if(room != null && !ValidationUtils.isEmpty(room.roomName)){
            return room.roomName;
        }
        return "Phòng";  // nếu k có (dự phòng)
    };
    // Trả về nhãn chi tiết cho badge/popup (ví dụ: "Phòng 101 • Tầng 1" hoặc "Khu chung")
    public String getRoomDetailBadge(String roomId){
        if(ValidationUtils.isEmpty(roomId)) return "Khu chung";
        Room room = roomMapById.get(roomId);
        if(room != null){
            String name = !ValidationUtils.isEmpty(room.roomName) ? room.roomName : "Phòng";
            return room.floor >0 ? (name+" • Tầng "+room.floor): name;
        }
        return "Phòng";
    }
    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_maintenance_history,parent,false);
        return new HistoryViewHolder(view);
    }
    // Đổ dữ liệu của phiếu bảo trì tại vị trí position vào ViewHolder và gắn sự kiện mở chi tiết
    @Override
    public void onBindViewHolder(@NonNull MaintenanceHistoryAdapter.HistoryViewHolder holder, int position) {
        // lấy phiếu ở vtri htai
        Maintenance item = items.get(position);
        String shortRoom = getRoomShortLabel(item.roomId);  // tên p ngắn gọn
        String title = !ValidationUtils.isEmpty(item.title) ? item.title : "Sự cố bảo trì";  // tiêu đề sự cố
        // hiển thị trên cùng 1 dòng
        holder.tvItemRoomAndTitle.setText(shortRoom+" "+title);
        // chi phí dạng -
        double cost = Math.max(0,item.repairCost);
        holder.tvItemCost.setText("-"+ FormatUtils.formatCurrency(cost));
        // hti mô tả sự cố (nếu k thì hiển thị ghi chú thợ or k có )
        String note = !ValidationUtils.isEmpty(item.description) ? item.description : (!ValidationUtils.isEmpty(item.technicianNote) ? item.technicianNote : "Không có ghi chú");
        holder.tvItemNote.setText(note);
        // lấy ngày hoàn thành phiếu
        Date date = resolveDate(item);
        holder.tvItemDate.setText(date != null ? shortDate.format(date) : "--/--");
        // hthi tên thợ kèm ngày sửa đầy đủ (d-m-y)
        String techName = !ValidationUtils.isEmpty(item.handledBy) ? item.handledBy : "Chưa cập nhật thợ";
        String fullDateStr = date != null ? full.format(date) : "--/--/----";
        holder.tvItemTech.setText("Thợ: "+techName+" • "+fullDateStr);
        // gắn chung sk cho cả item và nút view
        View.OnClickListener detailClick = v -> {
            if(listener != null) {
                listener.onViewDetail(item,getRoomDetailBadge(item.roomId));
            }
        };
        holder.itemView.setOnClickListener(detailClick);
        holder.btnViewDetail.setOnClickListener(detailClick);

    }
// lấy mốc (t) của phiếu : ưu tiên ngày hoàn thành
    private Date resolveDate(Maintenance item) {
        Timestamp ts = item.completedAt != null ? item.completedAt : item.createdAt;
        return ts != null ? ts.toDate() : null;
    }

    @Override
    public int getItemCount() {
        return items.size(); // tổng phiếu ứng vs ds đang hthi
    }
    public class HistoryViewHolder extends RecyclerView.ViewHolder {
        ImageView ivItemIcon;
        TextView tvItemRoomAndTitle;
        TextView tvItemCost;
        TextView tvItemDate;
        TextView tvItemNote;
        TextView tvItemTech;
        MaterialButton btnViewDetail;
        public HistoryViewHolder(@NonNull View itemView) {
            super(itemView);
            ivItemIcon = itemView.findViewById(R.id.ivItemIcon);
            tvItemRoomAndTitle = itemView.findViewById(R.id.tvItemRoomAndTitle);
            tvItemCost = itemView.findViewById(R.id.tvItemCost);
            tvItemDate = itemView.findViewById(R.id.tvItemDate);
            tvItemNote = itemView.findViewById(R.id.tvItemNote);
            tvItemTech = itemView.findViewById(R.id.tvItemTechnician);
            btnViewDetail = itemView.findViewById(R.id.btnViewDetail);
        }
    }
}
