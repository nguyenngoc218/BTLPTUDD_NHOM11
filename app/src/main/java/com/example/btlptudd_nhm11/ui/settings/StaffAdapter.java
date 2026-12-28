package com.example.btlptudd_nhm11.ui.settings;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.firebase.StaffRepository;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.google.android.material.button.MaterialButton;

import java.util.List;

public class StaffAdapter extends RecyclerView.Adapter<StaffAdapter.StaffViewHolder> {

    private final List<User> staffList;
    private final Context context;
    private final StaffRepository repository;
    private final Runnable onDataChanged;

    public StaffAdapter(Context context, List<User> staffList, Runnable onDataChanged) {
        this.context = context;
        this.staffList = staffList;
        this.repository = new StaffRepository(context);
        this.onDataChanged = onDataChanged;
    }

    @NonNull
    @Override
    public StaffViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_staff, parent, false);
        return new StaffViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StaffViewHolder holder, int position) {
        User staff = staffList.get(position);

        holder.tvName.setText(staff.fullName != null ? staff.fullName : "Chưa có tên");
        holder.tvNote.setText(staff.note != null && !staff.note.isEmpty() ? staff.note : "Nhân viên vận hành");
        holder.tvPhone.setText(staff.phone != null ? staff.phone : "Chưa cập nhật SĐT");
        holder.tvEmail.setText(staff.email != null ? staff.email : "Chưa cập nhật Email");

        if (staff.isActive) {
            holder.tvStatus.setText("Đang hoạt động");
            holder.tvStatus.setTextColor(context.getResources().getColor(R.color.success));
            holder.tvStatus.setBackgroundTintList(ColorStateList.valueOf(context.getResources().getColor(R.color.success_container)));
            
            holder.btnLockUnlock.setText("Khóa tài khoản");
            holder.btnLockUnlock.setTextColor(context.getResources().getColor(R.color.error));
            if (holder.btnLockUnlock instanceof MaterialButton) {
                MaterialButton mBtn = (MaterialButton) holder.btnLockUnlock;
                mBtn.setIconResource(R.drawable.ic_lock);
                mBtn.setIconTint(ColorStateList.valueOf(context.getResources().getColor(R.color.error)));
            }
        } else {
            holder.tvStatus.setText("Đã khóa");
            holder.tvStatus.setTextColor(context.getResources().getColor(R.color.error));
            holder.tvStatus.setBackgroundTintList(ColorStateList.valueOf(context.getResources().getColor(R.color.error_container)));
            
            holder.btnLockUnlock.setText("Mở khóa");
            holder.btnLockUnlock.setTextColor(context.getResources().getColor(R.color.success));
            if (holder.btnLockUnlock instanceof MaterialButton) {
                MaterialButton mBtn = (MaterialButton) holder.btnLockUnlock;
                mBtn.setIconResource(R.drawable.ic_lock_reset);
                mBtn.setIconTint(ColorStateList.valueOf(context.getResources().getColor(R.color.success)));
            }
        }

        if (staff.avatarUrl != null && !staff.avatarUrl.isEmpty()) {
            Glide.with(context).load(staff.avatarUrl).circleCrop().into(holder.ivAvatar);
        } else {
            holder.ivAvatar.setImageResource(R.drawable.ic_account);
        }

        holder.btnViewDetail.setOnClickListener(v -> {
            Intent intent = new Intent(context, StaffDetailActivity.class);
            intent.putExtra("user_id", staff.userId);
            context.startActivity(intent);
        });

        holder.btnLockUnlock.setOnClickListener(v -> {
            String title = staff.isActive ? "Khóa tài khoản" : "Mở khóa tài khoản";
            String msg = staff.isActive ? "Nhân viên này sẽ không thể đăng nhập vào hệ thống nữa. Bạn chắc chắn chứ?" : "Cho phép nhân viên đăng nhập lại?";
            DialogUtils.showConfirmDialog(context, title, msg, () -> {
                DialogUtils.showLoadingDialog(context, "Đang xử lý...");
                repository.toggleStaffStatus(staff.userId, !staff.isActive, new StaffRepository.AuthActionCallback() {
                    @Override
                    public void onSuccess() {
                        DialogUtils.dismissLoadingDialog();
                        staff.isActive = !staff.isActive;
                        notifyItemChanged(position);
                        if (onDataChanged != null) onDataChanged.run();
                    }

                    @Override
                    public void onError(String message) {
                        DialogUtils.dismissLoadingDialog();
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                    }
                });
            });
        });
    }

    @Override
    public int getItemCount() {
        return staffList.size();
    }

    public static class StaffViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvNote, tvStatus, tvPhone, tvEmail;
        ImageView ivAvatar;
        Button btnLockUnlock, btnViewDetail;

        public StaffViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_staff_name);
            tvNote = itemView.findViewById(R.id.tv_staff_note);
            tvStatus = itemView.findViewById(R.id.tv_staff_status);
            tvPhone = itemView.findViewById(R.id.tv_staff_phone);
            tvEmail = itemView.findViewById(R.id.tv_staff_email);
            ivAvatar = itemView.findViewById(R.id.iv_staff_avatar);
            btnLockUnlock = itemView.findViewById(R.id.btn_lock_unlock);
            btnViewDetail = itemView.findViewById(R.id.btn_view_detail);
        }
    }
}