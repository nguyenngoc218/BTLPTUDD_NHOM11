package com.example.btlptudd_nhm11.ui.overview_admin;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.example.btlptudd_nhm11.InvoiceMainActivity;
import com.example.btlptudd_nhm11.MainActivity;
import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.OverviewRepository;
import com.example.btlptudd_nhm11.core.firebase.StatisticsRepository;
import com.example.btlptudd_nhm11.core.models.Building;
import com.example.btlptudd_nhm11.core.models.Invoice;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.example.btlptudd_nhm11.ui.building.BuildingFragment;
import com.example.btlptudd_nhm11.ui.settings.AddStaffActivity;
import com.example.btlptudd_nhm11.ui.settings.StaffListActivity;
import com.example.btlptudd_nhm11.ui.statistics.RevenueBarChartView;
import com.example.btlptudd_nhm11.ui.statistics.StatisticsFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.Firebase;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class OverviewFragment extends Fragment {
    private boolean isFirstResume = true; // đánh dấu khi quay lại từ màn của nhân viên thì s nhân sự và tnah đc capapj nhật ms nhất
    private SessionManager sessionManager;
    private OverviewRepository overviewRepository;
    // dữ liệu bản ms nhất
    private OverviewRepository.OverviewSummary latestSummary;
    private String selectedBuildingId = null; // null cho lọc Tất cả tòa nhà
    private ImageView ivAdminAvatar;
    private TextView tvAdminName, tvAdminMeta, tvBuildingCountBadge;
    private LinearLayout layoutBuildingChips;
    private TextView tvRentedRooms, tvOccupancyChip, tvVacantRooms, tvMaintenanceRooms, tvMaintenanceRoomsNote;
    private TextView tvTotalTenants;
    private TextView tvUnpaidBadge, tvTotalUnpaidAmount;
    private LinearLayout layoutUnpaidInvoicesList;
    private MaterialButton btnViewAll, btnAddStaff, btnStaffDetail, btnAddBuilding;
    private TextView tvFinancePeriodBadge, tvNetProfitOverview, tvIncomeOverview, tvExpenseOverriew;
    private View btnOpenFullStats;
    private FrameLayout flOverviewBarChartContainer;
    private RevenueBarChartView revenueBarChartView;
    private  TextView tvStaffTitle;
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_overview, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionManager= new SessionManager(requireContext());
        overviewRepository = new OverviewRepository();
        initViews(view);
        initChart();
        setUpEvents();
        loadData();
    }

    private void initViews(View view) {
        ivAdminAvatar = view.findViewById(R.id.ivAdminAvatar);
        tvAdminName = view.findViewById(R.id.tvAdminName);
        tvAdminMeta = view.findViewById(R.id.tvAdminMeta);
        tvBuildingCountBadge = view.findViewById(R.id.tvBuildingCountBadge);
        layoutBuildingChips = view.findViewById(R.id.layoutBuildingChips);
        tvRentedRooms = view.findViewById(R.id.tvRentedRooms);
        tvOccupancyChip = view.findViewById(R.id.tvOccupancyChip);
        tvVacantRooms = view.findViewById(R.id.tvVacantRooms);
        tvMaintenanceRooms = view.findViewById(R.id.tvMaintenanceRooms);
        tvMaintenanceRoomsNote = view.findViewById(R.id.tvMaintenanceRoomsNote);
        tvTotalTenants = view.findViewById(R.id.tvTotalTenants);
        tvUnpaidBadge = view.findViewById(R.id.tvUnpaidBadge);
        tvTotalUnpaidAmount = view.findViewById(R.id.tvTotalUnpaidAmount);
        layoutUnpaidInvoicesList=view.findViewById(R.id.layoutUnpaidInvoicesList);
        btnViewAll = view.findViewById(R.id.btnViewAllUnpaidInvoices);
        tvFinancePeriodBadge = view.findViewById(R.id.tvFinancePeriodBadge);
        tvNetProfitOverview =view.findViewById(R.id.tvNetProfitOverview);
        tvIncomeOverview = view.findViewById(R.id.tvIncomeOverview);
        tvExpenseOverriew = view.findViewById(R.id.tvExpenseOverview);
        btnOpenFullStats = view.findViewById(R.id.btnOpenFullStatistics);
        flOverviewBarChartContainer = view.findViewById(R.id.flOverviewBarChartContainer);
        tvStaffTitle = view.findViewById(R.id.tvStaffTitle);
        btnAddStaff = view.findViewById(R.id.btnAddStaff);
        btnStaffDetail = view.findViewById(R.id.btnStaffDetail);
        btnAddBuilding = view.findViewById(R.id.btnAddBuilding);
        // tên quản trị viên
        String fullname = sessionManager.getCurrentUserName();
        tvAdminName.setText(!ValidationUtils.isEmpty(fullname) ? fullname : "Quản trị viên");
        // tt và id
        String uid = sessionManager.getCurrentUserId();
        String role = sessionManager.getCurrentUserRole();
        // rút ngắn id tự sinh lại
        if(!ValidationUtils.isEmpty(uid)){
            String shortUid = uid.length() > 8
                    ? uid.substring(0, 4).toUpperCase(Locale.getDefault()) + "..." + uid.substring(uid.length() - 4).toUpperCase(Locale.getDefault())
                    : uid.toUpperCase(Locale.getDefault());
            tvAdminMeta.setText("Toàn Quyền Quản trị • ID: " + shortUid);
        }
        //tvAdminMeta.setText(!ValidationUtils.isEmpty(uid) ? "Toàn Quyền Quản trị • ID: "+uid : (!ValidationUtils.isEmpty(role) ? role : "Toàn quyền Quản Trị"));
        // Gán nhãn tháng/năm hiện tại cho khu vực tài chính tổng quan
        Calendar now = Calendar.getInstance();
        tvFinancePeriodBadge.setText(String.format(Locale.getDefault(),"Tháng %02d/%04d",now.get(Calendar.MONTH)+1,now.get(Calendar.YEAR)));
    }
    // khởi tạo biểu đồ cột và nhúng khớp kích thc vào khung
    private void initChart() {
        flOverviewBarChartContainer.removeAllViews();
        revenueBarChartView = new RevenueBarChartView(requireContext());
        flOverviewBarChartContainer.addView(revenueBarChartView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
    }

    private void setUpEvents() {
        // ấn nút thêm tnha => chuyển sang màn quản lý tòa nhà
        btnAddBuilding.setOnClickListener(v ->{
                highlightAdminBottomTab(R.id.nav_rooms);
                requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.nav_host_fragment, BuildingFragment.newInstance(true))
                .addToBackStack("building_fragment")
                .commit();
        });
        // bắt sk sang trang thống kê
        btnOpenFullStats.setOnClickListener(v -> {
            highlightAdminBottomTab(R.id.nav_statistics);
            // xđ ID tnha
            String targetId = selectedBuildingId != null ? selectedBuildingId : StatisticsRepository.ALL_BUILDINGS_ID;
            // lấy tên ứng vs tnha đg chọn
            String targetName = getSelectedBuildingDisplayName();
            requireActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.nav_host_fragment, StatisticsFragment.newInstance(targetId,targetName))
                    .addToBackStack(null)
                    .commit();
        });
        // mở sang màn thêm nhân sự ms
        // để khi lưu / hủy / bấm Back ở AddStaffActivity sẽ quay về danh sách nhân sự (StaffListActivity)
        btnAddStaff.setOnClickListener(v -> {
            highlightAdminBottomTab(R.id.nav_settings);
            Intent listIntent = new Intent(requireContext(), StaffListActivity.class);
            Intent addIntent = new Intent(requireContext(), AddStaffActivity.class);
            requireContext().startActivities(new Intent[]{listIntent,addIntent});
        });
        // Mở danh sách đội ngũ nhân sự (StaffListActivity)
        btnStaffDetail.setOnClickListener(v -> {
            highlightAdminBottomTab(R.id.nav_settings);
            startActivity(new Intent(requireContext(), StaffListActivity.class));
        });
        // mở sang trang hóa đơn
        btnViewAll.setOnClickListener(v -> {
            highlightAdminBottomTab(R.id.nav_invoices);
            Intent intent = new Intent(requireContext(), InvoiceMainActivity.class);
            intent.putExtra(IntentsKey.EXTRA_IS_ADMIN,true);
            intent.putExtra(IntentsKey.EXTRA_USER_ROLE,"ADMIN");
            if (!ValidationUtils.isEmpty(selectedBuildingId)) {
                intent.putExtra(IntentsKey.EXTRA_BUILDING_ID,selectedBuildingId);
            }
            startActivity(intent);
        });
    }
// Gọi hàm đồng bộ tab trên MainActivity
    private void highlightAdminBottomTab(int menuItemId) {
        if (getActivity() instanceof MainActivity){
            ((MainActivity) requireActivity()).highlightBottomTab(menuItemId);
        }
    }

    // Gọi OverviewRepository.loadOverview(...) để tải dữ liệu tổng quan, hiển thị loading và cập nhật giao diện khi thành công
    private void loadData() {
        DialogUtils.showLoadingDialog(requireContext(),"Đang tải tổng quan...");
        boolean isAdmin = sessionManager.isAdmin();
        String currentUserId = sessionManager.getCurrentUserId();
        //  Nếu SessionManager bị rỗng/null, lấy trực tiếp UID từ FirebaseAuth
        if (currentUserId == null) {
            currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : ""; // Trả về chuỗi rỗng nếu chưa đăng nhập để tránh NullPointerException ở các bước sau
        }
        loadAdminAvatar(currentUserId); //    //Tải ảnh đại diện (Avatar) của người dùng từ Firestore lên góc màn hình
        // Gọi Repository để lấy số liệu thống kê tổng quan dựa theo quyền (isAdmin) và UID
        overviewRepository.loadOverview(isAdmin, currentUserId, new OverviewRepository.OnOverviewLoadedListener() {
            @Override
            public void onSuccess(OverviewRepository.OverviewSummary summary) {
                DialogUtils.dismissLoadingDialog();
                if(!isAdded()) return;
                latestSummary=summary;
                // Dựng các chip chọn tòa nhà và đổ số liệu theo lựa chọn hiện tại
                renderBuildingChips(summary.buildings);
                renderBySelection();
            }
            @Override
            public void onFailure(Exception e) {
                DialogUtils.dismissLoadingDialog();
                if(!isAdded()) return;
                Toast.makeText(requireContext(),"Lỗi tải tổng quan: "+e.getMessage(),Toast.LENGTH_LONG).show();
            }
        });
    }
//  Truy vấn thông tin người dùng trên Cloud Firestore theo UID để lấy link ảnh đại diện (avatarUrl)
    private void loadAdminAvatar(String currentUserId) {
        if (!isAdded() || ivAdminAvatar == null || TextUtils.isEmpty(currentUserId)) return;
        // Truy cập Firestore -> vào bảng USERS -> tìm đúng document có ID trùng với currentUserUrl -> gọi get() lấy dữ liệu 1 lần
        FirebaseFirestore.getInstance()
                .collection(FirestoreCollections.USERS)
                .document(currentUserId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!isAdded() || ivAdminAvatar == null || !doc.exists()) return;
                    // lấy gtri trường "avatarUrl" từ document Firestore
                    String avatarUrl = doc.getString("avatarUrl");
                    // chỉ tải ảnh lên nếu link ảnh hop le
                    if (!TextUtils.isEmpty(avatarUrl)) {
                        // xóa lớp màu phủ ban đầu
                        ivAdminAvatar.setImageTintList(null);
                        ivAdminAvatar.setPadding(0, 0, 0, 0);
                        Glide.with(this)
                                .load(avatarUrl)
                                .circleCrop()
                                .placeholder(R.drawable.ic_account)
                                .error(R.drawable.ic_account)
                                .into(ivAdminAvatar);
                    }
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        if(isFirstResume){
            isFirstResume = false;
            return;
        }
        loadData(); // Tự động làm mới dữ liệu khi quay về từ AddStaffActivity / StaffListActivity
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        DialogUtils.dismissLoadingDialog();
    }
    // Bấm chọn 1 tòa để lọc; bấm lại chính tòa đó để bỏ chọn (về mặc định Tất cả tòa nhà)
    private void renderBuildingChips(List<Building> buildings){
        layoutBuildingChips.removeAllViews();
        if(tvBuildingCountBadge != null){
            String label2 = (buildings.size() == 0) ? "0 Tòa nhà": String.format(Locale.getDefault(),"%02d Tòa nhà",buildings.size());
            tvBuildingCountBadge.setText(label2);
        }
//        tvBuildingCountBadge.setText(String.format(Locale.getDefault(),"%02d Tòa nhà",buildings.size()));
        float density = getResources().getDisplayMetrics().density;
        int marginEnd = (int) (8*density);
        for(Building b: buildings){
            boolean isSelected = selectedBuildingId != null && selectedBuildingId.equals(b.buildingId);
            String label  = !ValidationUtils.isEmpty(b.buildingName) ? b.buildingName : b.buildingId;
            // Tạo chip dạng MaterialButton bo tròn và tô màu nổi bật nếu đang được chọn
            MaterialButton chip = new MaterialButton(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    (int) (34*density)
            );
            lp.setMarginEnd(marginEnd);
            chip.setLayoutParams(lp);
            chip.setInsetTop(0);
            chip.setInsetBottom(0);
            chip.setCornerRadius((int) (17*density));
            chip.setTextSize(12f);
            chip.setText(isSelected ? "✓ "+label:label);
            int bgColor = ContextCompat.getColor(requireContext(), isSelected ? R.color.primary : R.color.secondary_stat_container);
            int textColor = ContextCompat.getColor(requireContext(),isSelected ? R.color.on_primary : R.color.text_primary);
            chip.setBackgroundTintList(ColorStateList.valueOf(bgColor));
            chip.setTextColor(textColor);
            // đảo trạng thái chọn tnha khi bấm 
            chip.setOnClickListener(v -> {
                if(b.buildingId.equals(selectedBuildingId)){
                    //TH1: bấm chọn đúng thẻ đang chọn (tức bỏ chọn thẻ đang chọn) - bắm 1 lần nx vào chính thẻ đó
                    // gắn là null để quay về chế độ xem tất cả
                    selectedBuildingId=null;
                } else{
                    //TH2: bấm sang 1 thẻ lọc khác or ch chọn
                    selectedBuildingId = b.buildingId; // cập nhật thành mã tương ứng mà user chọn
                }
                renderBuildingChips(buildings); // gọi lại hàm để vẽ ds có thẻ lọc và tô màu
                renderBySelection(); // tính toán và hthi số liệu
            });
            layoutBuildingChips.addView(chip);
        }
    }
    // Đổ số liệu thống kê phòng, khách thuê, hóa đơn chưa thu, tài chính, biểu đồ và nhân sự theo tòa đang chọn hoặc tất cả tòa
    private void renderBySelection() {
        if (latestSummary == null) return;
        // Xác định bộ thống kê đang áp dụng (toàn bộ tòa nhà hoặc riêng 1 tòa)
        boolean isAll = (selectedBuildingId == null);
        // activ...: slieu đang đc chọn
        OverviewRepository.BuildingOverviewStats activeStats = isAll ? latestSummary.allBuildingsStats : latestSummary.perBuildingStats.get(selectedBuildingId); // per..: 1 biến kiểu từ điển tả cứu theo key-val (lưu riêng sẽ các số liệu của từng tnha)
        // xử lsy cho Th tòa nhà vừa bị xóa or tạo ms nhưng chưa có dữ liệu
        if(activeStats == null){
            activeStats = latestSummary.allBuildingsStats; // lùi về gói số liệu của tất cả tnha
            isAll = true; // true để khớp vs tất cả tnha
        }
        // thke phòng- dân cư
        tvRentedRooms.setText(activeStats.rentedRooms +"/" + activeStats.totalRooms);
        // tỉ lệ lấp đầy
        double occRate = activeStats.totalRooms > 0 ? (activeStats.rentedRooms*100.0 / activeStats.totalRooms): 0.0;
        tvOccupancyChip.setText(String.format(Locale.getDefault(),"%.1f%% Đầy",occRate));
        tvVacantRooms.setText(activeStats.vacantRooms + " Phòng");
        tvMaintenanceRooms.setText(activeStats.maintenanceRooms+" Phiếu");
        tvMaintenanceRoomsNote.setText(activeStats.maintenanceRoomNames.isEmpty() ? "Không có": TextUtils.join(", ",activeStats.maintenanceRoomNames));
        tvTotalTenants.setText(activeStats.totalTenants + " Khách thuê");

        // biểu đồ cột
        // danh sách rỗng bars để chứa dữ liệu các cột sẽ hiển thị lên biểu đồ.
        List<RevenueBarChartView.BarItem> bars = new ArrayList<>();
        for(Building b: latestSummary.buildings){
            OverviewRepository.BuildingOverviewStats bStats = latestSummary.perBuildingStats.get(b.buildingId);
            // nhẫn bên dưới mỗi cột
            String label = !ValidationUtils.isEmpty(b.buildingName) ? b.buildingName : b.buildingId;
            // lâ tổng thu nhập lm chiều cao cột
            double rev = bStats != null ? bStats.totalIncome : 0.0;
            // nếu là tất cả thì tô highlight tất cả cc cột, còn nếu chọn tehr tnah nhất định thì tô màu tòa đó thôi
            boolean hightlight = isAll || b.buildingId.equals(selectedBuildingId);
            bars.add(new RevenueBarChartView.BarItem(label,rev,hightlight));
        }
        revenueBarChartView.setData(bars); // Truyền toàn bộ danh sách cột vừa tạo vào view biểu đồ để kích hoạt vẽ lại lên màn hình ( trong setData chứa invalidate())

        // hóa đơn ch thu
        tvNetProfitOverview.setText(FormatUtils.formatCurrency(activeStats.netProfit));
        tvIncomeOverview.setText(FormatUtils.formatCurrency(activeStats.totalIncome));
        tvExpenseOverriew.setText(FormatUtils.formatCurrency(activeStats.totalExpense));
        List<OverviewRepository.UnpaidInvoiceItem> filteredUnpaid = new ArrayList<>();
        if (activeStats != null && activeStats.unpaidInvoices != null){
            for(OverviewRepository.UnpaidInvoiceItem inv: activeStats.unpaidInvoices){
                if(inv == null) continue;
                if(isAll || selectedBuildingId.equals(inv.buildingId)){
                    filteredUnpaid.add(inv);
                }
            }
        }
        int count = filteredUnpaid.size();
        if(tvUnpaidBadge != null){
            String label = (count == 0) ? "0 phiếu": String.format(Locale.getDefault(),"%02d hóa đơn",count);
            tvUnpaidBadge.setText(label);
        }
        double totalUnpaid = 0.0;
        for(OverviewRepository.UnpaidInvoiceItem inv : filteredUnpaid){
            totalUnpaid += inv.amount;
        }
        if(tvTotalUnpaidAmount != null){
            tvTotalUnpaidAmount.setText(FormatUtils.formatCurrency(totalUnpaid));
        }
        renderTopUnpaidInvoices(filteredUnpaid);
        // số nhân sự
        //tvStaffTitle.setText(String.format(Locale.getDefault(),"Đội ngũ nhân sự (%02d nhân sự)",latestSummary.staffCount));
        if(tvStaffTitle != null){
            String label1 = (latestSummary.staffCount == 0) ? "0 nhân sự": String.format(Locale.getDefault(),"%02d nhân sự",latestSummary.staffCount);
            tvStaffTitle.setText(label1);
        }
    }
    // Lấy tên hiển thị của tòa nhà đang chọn, hoặc "Tất cả tòa nhà" nếu đang ở chế độ tổng hợp toàn bộ
    private String getSelectedBuildingDisplayName(){
        if(selectedBuildingId == null || latestSummary==null){
            return "Tất cả tòa nhà";
        };
        OverviewRepository.BuildingOverviewStats stats = latestSummary.perBuildingStats.get(selectedBuildingId);
        return stats != null ? stats.buildingName : " Tất cả tòa nhà";
    }
    // tối đa 2 thẻ hóa đơn ch thu trong ds
    private void  renderTopUnpaidInvoices(List<OverviewRepository.UnpaidInvoiceItem> items){
        if (layoutUnpaidInvoicesList == null) return;
        layoutUnpaidInvoicesList.removeAllViews();
        if (items == null || items.isEmpty()){
            return;
        }
        boolean isAllBuildings = (selectedBuildingId == null);
        float density = getResources().getDisplayMetrics().density;
        int limit = Math.min(items.size(), 2); // max hthi 2 hóa đơn
        for(int i=0;i<limit;i++){
            OverviewRepository.UnpaidInvoiceItem inv = items.get(i);
            // Tạo card con cho từng hóa đơn chưa thu, cách nhau 6dp từ item thứ 2 trở đi
            MaterialCardView rowCard = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.topMargin = (i == 0) ? (int) (8 * density) : (int) (10 * density);
            rowCard.setLayoutParams(lp);
            rowCard.setRadius(10f*density);
            rowCard.setCardElevation(0f);
            rowCard.setCardBackgroundColor(ContextCompat.getColor(requireContext(),R.color.secondary_stat_container));
            rowCard.setStrokeWidth(0);
// bố cục bên trong rowCard
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding((int) (10 * density), (int) (8 * density), (int) (10 * density), (int) (8 * density));

            String roomText = !ValidationUtils.isEmpty(inv.roomLabel) ? inv.roomLabel.trim() : "Phòng";
            String buildingPrefix = (isAllBuildings && !ValidationUtils.isEmpty(inv.buildingName)) ? inv.buildingName.trim() + " • " : "";
            String tenantText = !ValidationUtils.isEmpty(inv.tenantName) ? " - "+ inv.tenantName.trim() :"";
            TextView tvTitle = new TextView(requireContext());
            tvTitle.setText(buildingPrefix + roomText + tenantText);
            tvTitle.setTextColor(ContextCompat.getColor(requireContext(),R.color.text_primary));
            tvTitle.setTextSize(12f);
            tvTitle.setTypeface(tvTitle.getTypeface(), Typeface.BOLD);
            TextView tvAmt = new TextView(requireContext());
            tvAmt.setText(FormatUtils.formatCurrency(inv.amount));
            tvAmt.setTextColor(ContextCompat.getColor(requireContext(),R.color.primary));
            tvAmt.setTextSize(12f);

            row.addView(tvTitle);
            row.addView(tvAmt);
            rowCard.addView(row);
            layoutUnpaidInvoicesList.addView(rowCard);
        }
    }
}