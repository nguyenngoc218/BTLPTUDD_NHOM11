package com.example.btlptudd_nhm11.ui.statistics;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.firebase.StatisticsRepository;
import com.example.btlptudd_nhm11.core.models.Building;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.FormatUtils;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class StatisticsFragment extends Fragment {
    private  static final String ARG_BUILDING_ID = IntentsKey.EXTRA_BUILDING_ID;
    private  static final String ARG_BUILDING_NAME = IntentsKey.EXTRA_BUILDING_NAME;
    private static final String ALL_BUILDINGS_ID = "ALL"; // lọc tất cả tòa
    // Các chế độ lọc thời gian: theo Tháng, theo Quý hoặc theo Năm
    private static final  int MODE_MONTH=1;
    private static final int MODE_QUARTER = 2;
    private static final int MODE_YEAR = 3;
    private static final int MODE_CUSTOM = 4;
    // id và tên tòa ang đc thống kê
    private  String buildingId;
    private  String buildingName;
    private boolean isAllBuildingsSelected = false; // Cờ trạng thái đang xem Tất cả tòa nhà
    private SessionManager sessionManager;
    private StatisticsRepository statisticsRepository;
    private final List<Building> availableBuildings = new ArrayList<>();
    private boolean isBuildingDropdownExpanded = false;

    private LinearLayout btnSelectBuilding;
    private TextView tvSelectedBuilding;
    private ImageView ivBuildingDropdownArrow;
    private MaterialCardView cardBuildingDropdown;
    private LinearLayout layoutBuildingDropdownList;
    private MaterialButton btnFilterMonth, btnFilterQuarter, btnFilterYear,btnFilterCustom;
    private TextView tvRevenueTitle, tvTotalRevenue,tvOccupancyRate,tvCollectionRateBadge;
    private TextView tvDebtTitle, tvTotalDebt,tvDebtSub;
    private MaterialCardView cardMaintenanceSummary;
    private TextView tvMaintenanceTitle,tvTotalMaintenanceCost,tvMaintenanceSub;
    private TextView tvBarChartTitle, tvBarChartPeriodBadge, tvBarChartFooterTotal, tvBarChartGrowth;
    private FrameLayout flBarChartContainer;
    private RevenueBarChartView revenueBarChartView;
    private TextView tvDonutTitle, tvRoomIncomeStat, tvUtilityIncomeStat, tvServiceIncomeStat;
    private TextView tvDonutMaintenanceLabel, tvDonutMaintenanceCost;
    private FrameLayout flDonutChartContainer;
    private IncomeDonutChartView incomeDonutChartView;
    private TextView tvNetProfit, tvProfitMarginBadge;
    private int filterMode = MODE_QUARTER; // mặc định ban đầu là lọc theo quý
    private int currentMonth;
    private int currentQuarter;
    private int currentYear;
    private int selectedMonth;
    private int selectedQuarter;
    private int selectedYear;

    // Phương thức khởi tạo chuẩn truyền buildingId và buildingName vào StatisticsFragment
    public static StatisticsFragment newInstance(String buildingId,String buildingName){
        StatisticsFragment fragment = new StatisticsFragment();
        Bundle args = new Bundle();
        args.putString(ARG_BUILDING_ID,buildingId);
        args.putString(ARG_BUILDING_NAME,buildingName);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if(getArguments() != null){
            buildingId = getArguments().getString(ARG_BUILDING_ID);
            buildingName = getArguments().getString(ARG_BUILDING_NAME);
        }
        if(ALL_BUILDINGS_ID.equalsIgnoreCase(buildingId) || "Tất cả tòa nhà".equalsIgnoreCase(buildingName)){
            isAllBuildingsSelected= true;
            buildingId=ALL_BUILDINGS_ID;
            buildingName = "Tất cả tòa nhà";
        }
        sessionManager = new SessionManager(requireContext());
        Calendar now = Calendar.getInstance();
        currentMonth=now.get(Calendar.MONTH)+1;
        // quý
        currentQuarter = ((currentMonth-1)/3)+1;
        currentYear=now.get(Calendar.YEAR);
        selectedMonth = currentMonth;
        selectedYear = currentYear;
        selectedQuarter = currentQuarter;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_statistics, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initViews(view);
        initCharts();
        setupEvents();
        updateFilterButtonsUI();
        updatePeriodLabels();
        loadBuildingsList();

        // Nếu đã có buildingId từ trước or chọn tất cả tòa thì tải số liệu thống kê ngay
        if (isAllBuildingsSelected || !ValidationUtils.isEmpty(buildingId)) {
            loadStatistics();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        DialogUtils.dismissLoadingDialog();
    }
    private boolean isAdmin(){
        String role = sessionManager.getCurrentUserRole();
        return role != null && ("ADMIN".equalsIgnoreCase(role));
    }
    // Thêm mới để làm mới dữ liệu khi quay lại màn Thống kê sau khi thay đổi hóa đơn, phòng hoặc sự cố bảo trì.
    @Override
    public void onResume() {
        super.onResume();
        if (statisticsRepository != null && (isAllBuildingsSelected || !ValidationUtils.isEmpty(buildingId))) {
            loadStatistics();
        }
    }
    private void initViews(View view) {
        btnSelectBuilding = view.findViewById(R.id.btnSelectBuilding);
        tvSelectedBuilding = view.findViewById(R.id.tvSelectedBuilding);
        ivBuildingDropdownArrow = view.findViewById(R.id.ivBuildingDropdownArrow);
        cardBuildingDropdown = view.findViewById(R.id.cardBuildingDropdown);
        layoutBuildingDropdownList = view.findViewById(R.id.layoutBuildingDropdownList);
        btnFilterMonth = view.findViewById(R.id.btnFilterMonth);
        btnFilterQuarter = view.findViewById(R.id.btnFilterQuarter);
        btnFilterYear = view.findViewById(R.id.btnFilterYear);
        btnFilterCustom = view.findViewById(R.id.btnFilterCustom);
        tvRevenueTitle = view.findViewById(R.id.tvRevenueTitle);
        tvTotalRevenue = view.findViewById(R.id.tvTotalRevenue);
        tvOccupancyRate = view.findViewById(R.id.tvOccupancyRate); // Tỉ lệ lấp đầy
        tvCollectionRateBadge = view.findViewById(R.id.tvCollectionRateBadge); // Tỉ lệ thu đc đạt ...%
        // công nợ
        tvDebtSub = view.findViewById(R.id.tvDebtSub);
        tvDebtTitle = view.findViewById(R.id.tvDebtTitle);
        tvTotalDebt = view.findViewById(R.id.tvTotalDebt);

        cardMaintenanceSummary = view.findViewById(R.id.cardMaintenanceSummary);
        tvMaintenanceSub = view.findViewById(R.id.tvMaintenanceSub);
        tvMaintenanceTitle = view.findViewById(R.id.tvMaintenanceTitle);
        tvTotalMaintenanceCost = view.findViewById(R.id.tvTotalMaintenanceCost);

        tvDonutTitle = view.findViewById(R.id.tvDonutTitle);
        tvRoomIncomeStat = view.findViewById(R.id.tvRoomIncomeStat);
        tvUtilityIncomeStat = view.findViewById(R.id.tvUtilityIncomeStat);
        tvServiceIncomeStat = view.findViewById(R.id.tvServiceIncomeStat);
        tvDonutMaintenanceLabel = view.findViewById(R.id.tvDonutMaintenanceLabel);
        tvDonutMaintenanceCost = view.findViewById(R.id.tvDonutMaintenanceCost);
        flDonutChartContainer = view.findViewById(R.id.flDonutChartContainer);

        tvBarChartTitle = view.findViewById(R.id.tvBarChartTitle);
        tvBarChartPeriodBadge = view.findViewById(R.id.tvBarChartPeriodBadge); // nhãn theo quý-năm-tháng góc phải
        tvBarChartFooterTotal = view.findViewById(R.id.tvBarChartFooterTotal); // tổng kỳ
        tvBarChartGrowth = view.findViewById(R.id.tvBarChartGrowth); // % so vs trc đó
        flBarChartContainer = view.findViewById(R.id.flBarChartContainer); // khung chứa biểu đồ

        tvNetProfit = view.findViewById(R.id.tvNetProfit);
        tvProfitMarginBadge = view.findViewById(R.id.tvProfitMarginBadge);

        tvSelectedBuilding.setText(!ValidationUtils.isEmpty(buildingName) ? buildingName : "Tòa nhà đang chọn");
        statisticsRepository = new StatisticsRepository();
    }
    // Khởi tạo và nhúng RevenueBarChartView và IncomeDonutChartView vào 2 FrameLayout container
    private void initCharts() {
        flBarChartContainer.removeAllViews(); // xóa hết các view con trong khung chứa (nếu có)
        revenueBarChartView = new RevenueBarChartView(requireContext());
        // đưa biểu đồ cột vừa tạo ở dòng trên vào khung
        flBarChartContainer.addView(revenueBarChartView,new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        flDonutChartContainer.removeAllViews();
        incomeDonutChartView = new IncomeDonutChartView(requireContext());
        flDonutChartContainer.addView(incomeDonutChartView,new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
    }
    private void setupEvents() {
        // Bật/tắt danh sách xổ xuống chọn tòa nhà khi bấm vào nút chọn tòa nhà
        btnSelectBuilding.setOnClickListener(v -> toggleBuildingDropdown());
        // lọc tháng htai
        btnFilterMonth.setOnClickListener(v->{
            collapseBuidingDropdown(); //Đóng/thu gọn danh sách chọn tòa nhà nếu menu đó đang mở,
            filterMode=MODE_MONTH;
            selectedMonth = currentMonth;
            selectedYear = currentYear;
            updateFilterButtonsUI();
            updatePeriodLabels();
            loadStatistics();
        });
        // lọc quý
        btnFilterQuarter.setOnClickListener(v -> {
            collapseBuidingDropdown();
            filterMode = MODE_QUARTER;
            selectedQuarter = currentQuarter;
            selectedYear = currentYear;
            updateFilterButtonsUI();
            updatePeriodLabels();
            loadStatistics();
        });
        // lọc năm
        btnFilterYear.setOnClickListener(v -> {
            collapseBuidingDropdown();
            filterMode = MODE_YEAR;
            selectedYear = currentYear;
            updateFilterButtonsUI();
            updatePeriodLabels();
            loadStatistics();
        });
        // lọc tùy chọn (t-n)
        btnFilterCustom.setOnClickListener(v -> {
            collapseBuidingDropdown();
            showMonthYearPickerDialog();
        });
    }
// mở hộp lịch chọn t-n
    private void showMonthYearPickerDialog() {
        float density = getResources().getDisplayMetrics().density;
        int pad = (int) (16*density);
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER);
        container.setPadding(pad,pad,pad,pad);
        NumberPicker monthPicker = new NumberPicker(requireContext());
        monthPicker.setMinValue(1);
        monthPicker.setMaxValue(12);
        monthPicker.setValue(selectedMonth);
        monthPicker.setFormatter(val -> String.format(Locale.getDefault(),"Tháng %02d",val));
        monthPicker.setWrapSelectorWheel(false); // tắt cdo cuộn vô tận (khi kéo từ tháng 1=> 12 là sẽ dùng lại k về tháng 1 lần nx)
// cho phép lấy dlieu trong khoảng 5 năm gần nhất
        NumberPicker yearPicker = new NumberPicker(requireContext());
        yearPicker.setMinValue(currentYear-5);
        yearPicker.setMaxValue(currentYear+1);
        yearPicker.setValue(selectedYear);
        yearPicker.setWrapSelectorWheel(false);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f);
        lp.setMarginEnd((int) (12*density));
        container.addView(monthPicker,lp);
        container.addView(yearPicker,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f));

        new AlertDialog.Builder(requireContext())
                .setTitle("Chọn tháng - năm")
                .setView(container)
                .setPositiveButton("Áp dụng",(dialog, which) -> {
                    selectedMonth = monthPicker.getValue();
                    selectedYear = yearPicker.getValue();
                    selectedQuarter=((selectedMonth-1)/3)+1; // tính lại quý tương ứng
                    filterMode = MODE_CUSTOM;
                    updatePeriodLabels();
                    updateFilterButtonsUI();
                    loadStatistics();
                })
                .setNegativeButton("Hủy",null)
                .show();
    }

    // Cập nhật trạng thái màu sắc của 3 nút lọc Tháng / Quý / Năm theo filterMode đang chọn
    private void updateFilterButtonsUI() {
        styleFilterButton(btnFilterMonth,filterMode==MODE_MONTH);
        styleFilterButton(btnFilterQuarter,filterMode==MODE_QUARTER);
        styleFilterButton(btnFilterYear,filterMode==MODE_YEAR);
        styleFilterButton(btnFilterCustom,filterMode==MODE_CUSTOM);

        float density = getResources().getDisplayMetrics().density;
        if(filterMode==MODE_CUSTOM) {
            btnFilterCustom.setText(String.format(Locale.getDefault(),"%02d/%04d",selectedMonth,selectedYear));
            btnFilterCustom.setIconPadding((int) (4*density));
        } else {
            btnFilterCustom.setIconPadding(0);
            btnFilterCustom.setText("");
        }
    }
    // tô màu cho nút lọc được chọn (avctive)
    private void styleFilterButton(MaterialButton button,boolean active){
        int bgColor = ContextCompat.getColor(requireContext(),active ? R.color.primary :R.color.surface_secondary);
        int textColor = ContextCompat.getColor(requireContext(),active ? R.color.on_primary : R.color.text_secondary);
        button.setBackgroundTintList(ColorStateList.valueOf(bgColor));
        button.setTextColor(textColor);
        if(button.getIcon() != null){
            button.setIconTint(ColorStateList.valueOf(textColor));
        }
    }
    // Cập nhật các nhãn & badge kỳ thời gian (Tháng / Quý / Năm)
    private void updatePeriodLabels() {
        String badge;
        String shortLabel;
        if(filterMode == MODE_MONTH || filterMode==MODE_CUSTOM){
            badge = String.format(Locale.getDefault(),"T%02d/%04d",selectedMonth,selectedYear);
            shortLabel = badge;
            tvBarChartTitle.setText("Dòng tiền & chi phí tháng");
        } else if (filterMode == MODE_QUARTER){
            badge = String.format(Locale.getDefault(),"QUÝ %d/%04d",selectedQuarter,selectedYear);
            shortLabel = String.format(Locale.getDefault(),"Quý %d/%04d",selectedQuarter,selectedYear);
            tvBarChartTitle.setText("So sánh doanh thu các tháng");
        } else {
            badge = String.format(Locale.getDefault(),"NĂM %04d",selectedYear);
            shortLabel = String.format(Locale.getDefault(),"Năm %04d", selectedYear);
            tvBarChartTitle.setText("So sánh doanh thu các tháng");
        }
        // Khi chọn Tất cả tòa nhà, biểu đồ cột chuyển sang so sánh doanh thu giữa các tòa
        if (isAllBuildingsSelected) {
            tvBarChartTitle.setText("So sánh doanh thu các tòa");
        } else if (filterMode == MODE_MONTH || filterMode == MODE_CUSTOM) {
            tvBarChartTitle.setText("Dòng tiền & chi phí tháng");
        } else {
            tvBarChartTitle.setText("So sánh doanh thu các tháng");
        }
        tvBarChartPeriodBadge.setText(shortLabel);
        tvRevenueTitle.setText("TỔNG THỰC THU "+badge);
        tvMaintenanceTitle.setText("BẢO TRÌ "+badge);
        tvDebtTitle.setText("CÔNG NỢ "+badge);
        tvDonutTitle.setText("Cơ cấu nguồn thu & chi phí "+shortLabel);
        tvDonutMaintenanceLabel.setText("Chi bảo tri "+shortLabel);
    }

    private void loadBuildingsList() {
        String uid = sessionManager.getCurrentUserId();
        statisticsRepository.getBuildings(isAdmin(), uid, new StatisticsRepository.OnBuildingsLoadedListener() {
            @Override
            public void onSuccess(List<Building> buildings) {
                if(!isAdded()){
                    return;
                }
                availableBuildings.clear();
                availableBuildings.addAll(buildings);
                // nếu ch có id tòa nào thì mặc định chọn tòa đầu tiên trong ds
                if (!isAllBuildingsSelected && ValidationUtils.isEmpty(buildingId) && !availableBuildings.isEmpty()){
                    Building first = availableBuildings.get(0);
                    buildingId = first.buildingId;
                    buildingName = formatBuildingLabel(first);
                    tvSelectedBuilding.setText(buildingName);
                    loadStatistics();
                    // có id nhưng k có tên tòa nhà
                } else if(!isAllBuildingsSelected && !ValidationUtils.isEmpty(buildingId) && ValidationUtils.isEmpty(buildingName)){
                    for(Building b: availableBuildings){
                        if(buildingId.equals(b.buildingId)) {
                            buildingName = formatBuildingLabel(b);
                            tvSelectedBuilding.setText(buildingName);
                            break;
                        }
                    }
                }
                // Cập nhật lại các dòng lựa chọn trong dropdown sau khi danh sách tòa nhà thay đổi
                renderBuildingDropdownItems();
            }
            // Giữ nguyên tòa nhà đã truyền vào nếu tải danh sách phụ thất bại
            @Override
            public void onFailure(Exception e) {
            }
        });
    }
    // Ghép tên tòa nhà và địa chỉ (nếu có) thành chuỗi nhãn hiển thị
    private String formatBuildingLabel(Building b) {
        if(b==null) return "Tòa nhà";
        if(!ValidationUtils.isEmpty(b.buildingName) && !ValidationUtils.isEmpty(b.address)){
            return b.buildingName + " - " +b.address;
        }
        return !ValidationUtils.isEmpty(b.buildingName) ? b.buildingName : b.buildingId;
    }
// tạo ds lựa chon các tòa trong menu dropdown
    private void renderBuildingDropdownItems() {
        layoutBuildingDropdownList.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int padH = (int) (14*density);
        int padV = (int) (10*density);
        TextView allItemView = createDropdownItemView("Tất cả tòa nhà",isAllBuildingsSelected,padH,padV);
        allItemView.setOnClickListener(v -> {
            isAllBuildingsSelected=true;
            buildingId = ALL_BUILDINGS_ID;
            buildingName = "Tất cả tòa nhà";
            tvSelectedBuilding.setText(buildingName);
            collapseBuidingDropdown();
            updatePeriodLabels();
            loadStatistics();
        });
        layoutBuildingDropdownList.addView(allItemView);
        for(Building b: availableBuildings){
            String label = formatBuildingLabel(b);
            boolean isSelected =!isAllBuildingsSelected && !ValidationUtils.isEmpty(buildingId) && buildingId.equals(b.buildingId);
            // tạo và định dạng giao diện chữ
            TextView itemView = createDropdownItemView(label, isSelected, padH, padV);
            itemView.setOnClickListener(v -> {
                isAllBuildingsSelected = false;
                buildingId = b.buildingId;
                buildingName = label;
                tvSelectedBuilding.setText(buildingName);
                collapseBuidingDropdown();
                updatePeriodLabels();
                loadStatistics();
            });
            layoutBuildingDropdownList.addView(itemView);
        }
    }
// lm nổi bật mục đã chọn ấn vào menu ds tòa nhà
    private TextView createDropdownItemView(String label, boolean isSelected, int padH, int padV) {
        TextView itemView = new TextView(requireContext());
        itemView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        itemView.setPadding(padH, padV, padH, padV);
        itemView.setText(isSelected ? "✓  " + label : label);
        itemView.setTextSize(13f);
        itemView.setTextColor(ContextCompat.getColor(
                requireContext(),
                isSelected ? R.color.primary : R.color.text_primary
        ));
        itemView.setTypeface(itemView.getTypeface(), isSelected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        itemView.setClickable(true);
        itemView.setFocusable(true);
        return itemView;
    }

    // Thu gọn dropdown tòa nhà
    private void collapseBuidingDropdown() {
        isBuildingDropdownExpanded = false; // đánh dấu mũi tên đã đóng (hg xuống dưới ch mở ds)
        if(cardBuildingDropdown != null){
            cardBuildingDropdown.setVisibility(View.GONE);
        }
        if(ivBuildingDropdownArrow != null){
            ivBuildingDropdownArrow.animate().rotation(0f).setDuration(150).start();
        }
    }
    // đảo trạng thái đóng mở dropdown , dựng lại ds
    private void toggleBuildingDropdown(){
        if (availableBuildings.isEmpty()){
            Toast.makeText(requireContext(),"Chưa có danh sách tòa nhà",Toast.LENGTH_LONG).show();
            return;
        }
        renderBuildingDropdownItems(); // cập nhật lại ds trong menu trc khi hthi
        // đảo trạng thái: true (mở) thì thành false(đóng) và ngc lại
        isBuildingDropdownExpanded = !isBuildingDropdownExpanded;
        cardBuildingDropdown.setVisibility(isBuildingDropdownExpanded ? View.VISIBLE : View.GONE);
        // true thì mũi tên lên trên, false xoay bên dưới
        ivBuildingDropdownArrow.animate().rotation(isBuildingDropdownExpanded ? 180f : 0f).setDuration(150).start();
    }
    // Đổ dữ liệu StatisticsSummary lên các thẻ chỉ số, lợi nhuận ròng, biểu đồ cột và biểu đồ donut
    private void bindSummary(StatisticsRepository.StatisticsSummary summary){
        // Cập nhật thẻ thực thu, tỷ lệ lấp đầy phòng và tỷ lệ thu tiền
        tvTotalRevenue.setText(FormatUtils.formatCurrency(summary.totalRevenue));
        tvOccupancyRate.setText(String.format(Locale.getDefault(),"Lấp đầy: %.1f%% (%d/%d phòng)",
                summary.occupancyRate,summary.occupiedRooms,summary.totalRooms));
        tvCollectionRateBadge.setText(String.format(Locale.getDefault(),"Thu đạt %.1f%%",summary.collectionRate));
        // Cập nhật thẻ công nợ và số hóa đơn chưa thu
        tvTotalDebt.setText(FormatUtils.formatCurrency(summary.totalDebt));
        tvDebtSub.setText(summary.unpaidInvoiceCount + "  hóa đơn chưa thu");
        // Cập nhật thẻ chi phí bảo trì và số sự cố đã ghi nhận
        tvTotalMaintenanceCost.setText(FormatUtils.formatCurrency(summary.maintenanceCost));
        tvMaintenanceSub.setText(summary.maintenanceCount + " sự cố đã ghi nhận");
        // Cập nhật lợi nhuận ròng và tỷ suất lợi nhuận trên tổng thực thu
        tvNetProfit.setText(FormatUtils.formatCurrency(summary.netProfit));
        // tính tỉ suất lợi nhuận
        double margin = summary.totalRevenue > 0 ? (summary.netProfit*100.0/summary.totalRevenue):0.0;
        tvProfitMarginBadge.setText(String.format(Locale.getDefault(), "Tỷ suất %.1f%%", margin));
        // Cập nhật tổng kỳ và phần trăm tăng/giảm so với kỳ trước cho biểu đồ cột
        tvBarChartFooterTotal.setText("Tổng kỳ: "+FormatUtils.formatCurrency(summary.totalRevenue));
        if (summary.previousPeriodRevenue > 0){
            // tính tỉ lệ phần trăm thay đổi
            double diffPct = ((summary.totalRevenue - summary.previousPeriodRevenue)*100.0)/summary.previousPeriodRevenue;
            String sign = diffPct >=0 ? "+":""; // nếu dict dương thêm dấu + còn nếu ấm thì dể rỗng vì khi tính dictt nếu âm thì đã có sẵn r
            tvBarChartGrowth.setText(String.format(Locale.getDefault(),"%s%.1f%% so với kỳ trước",sign,diffPct));
        } else {
            tvBarChartGrowth.setText("Kỳ hiện tại"); // neeus kì trc k có doanh thu
        }
        List<RevenueBarChartView.BarItem> barItems = new ArrayList<>();
        if (isAllBuildingsSelected && !summary.buildingBreakdowns.isEmpty()){
            double maxRev = -1;  // lưu mức doanh thu max
            int maxId = 0; // vtri của tòa đó trong ds các tòa
            for(int i=0;i<summary.buildingBreakdowns.size();i++){
                if(summary.buildingBreakdowns.get(i).paidRevenue > maxRev){
                    maxRev = summary.buildingBreakdowns.get(i).paidRevenue;
                    maxId=i;
                }
            }
            for (int i = 0; i < summary.buildingBreakdowns.size(); i++) {
                StatisticsRepository.BuildingPoint bp = summary.buildingBreakdowns.get(i);
                barItems.add(new RevenueBarChartView.BarItem(bp.label, bp.paidRevenue, i == maxId && maxRev>0));
            }
            // nếu lọc tháng tách thành 3 cột thực thu - công nợ - bảo trì
        } else if((filterMode==MODE_MONTH || filterMode==MODE_CUSTOM) && !summary.chartMonths.isEmpty()) {
            StatisticsRepository.MonthlyPoint mp = summary.chartMonths.get(0);
            barItems.add(new RevenueBarChartView.BarItem("Thực thu", mp.paidRevenue, true)); // true để tô màu nổi bật
            barItems.add(new RevenueBarChartView.BarItem("Công nợ", mp.debtAmount, false));
            barItems.add(new RevenueBarChartView.BarItem("Bảo trì", mp.maintenanceCost, false));
        } else if(filterMode==MODE_YEAR){
            int curQuarter = ((currentMonth-1)/3)+1;  // tính xem tháng htai đnag ở quý mấy
            double[] quarterTotals = new double[4];
            for(StatisticsRepository.MonthlyPoint mp: summary.chartMonths){
                if (mp.month >=1 && mp.month<=12){
                    int q = (mp.month-1)/3;  // quy đổi tháng sang quý
                    quarterTotals[q] += mp.paidRevenue; // cộng dồn doanh thu tháng đó vào trong vtri quý tương ứng
                }
            }
            for(int i=0;i<4;i++){
                int quarterNumber = i+1;
                boolean isCurrentQuarter = (selectedYear == currentYear && quarterNumber==curQuarter); // check cột quý đang xét có phải là ứng vs tháng htai k thì highlight
                barItems.add(new RevenueBarChartView.BarItem("Q"+quarterNumber,quarterTotals[i],isCurrentQuarter)); // tạo cột vs nhãn là Q1-2-3...
            }
        } else{
            for(StatisticsRepository.MonthlyPoint mp: summary.chartMonths){
                boolean isCurrent = (selectedYear == currentYear && mp.month == currentMonth);
                barItems.add(new RevenueBarChartView.BarItem(mp.label,mp.paidRevenue,isCurrent));
            }
        }
        if(revenueBarChartView != null){
            revenueBarChartView.setData(barItems); // truyền ds các cột vừa dựng vào trong biểu đồ, setData sẽ tìm gtln và gọi invalidate() để vẽ lên màn
        }
        // đổ slieu vào biểu đồ donut
        if (incomeDonutChartView != null){
            incomeDonutChartView.setIncomeBreakdown(summary.roomIncome, summary.utilityIncome, summary.serviceIncome,summary.maintenanceCost);
        }
        // tính tỷ lệ % của từng khoản
        double totalIncome = summary.roomIncome + summary.serviceIncome + summary.utilityIncome;
        int roomPct = totalIncome>0 ? (int) Math.round(summary.roomIncome*100.0/totalIncome):0;
        int ulityPct = totalIncome>0 ? (int) Math.round(summary.utilityIncome*100.0/totalIncome):0;
        int serPct = totalIncome>0 ? (int) Math.max(0,100-roomPct-ulityPct):0;
        tvRoomIncomeStat.setText(String.format(Locale.getDefault(), "%s (%d%%)",
                FormatUtils.formatCurrency(summary.roomIncome), roomPct));
        tvUtilityIncomeStat.setText(String.format(Locale.getDefault(), "%s (%d%%)",
                FormatUtils.formatCurrency(summary.utilityIncome), ulityPct));
        tvServiceIncomeStat.setText(String.format(Locale.getDefault(), "%s (%d%%)",
                FormatUtils.formatCurrency(summary.serviceIncome), serPct));
        tvDonutMaintenanceCost.setText("-" + FormatUtils.formatCurrency(summary.maintenanceCost));
    }
    private void loadStatistics(){
        if(ValidationUtils.isEmpty((buildingId))) return;
        // Nếu người dùng đang chọn chế độ tùy chỉnh (MODE_CUSTOM — ví dụ chọn một tháng/năm bất kỳ từ hộp thoại lịch), hệ thống sẽ ánh xạ nó về chế độ lọc theo tháng (MODE_MONTH) để StatisticsRepository hiểu và truy vấn đúng theo selectedMonth và selectedYear.
        int repoMode = (filterMode==MODE_CUSTOM) ? MODE_MONTH:filterMode;
        DialogUtils.showLoadingDialog(requireContext(),"Đang tổng hợp thống kê...");
        boolean isAdmin = isAdmin();
        String currentUserId = sessionManager.getCurrentUserId();
        if (currentUserId == null) currentUserId = "";
        //Gọi hàm bất đồng bộ từ StatisticsRepository, truyền vào đầy đủ tham số phân quyền
        statisticsRepository.loadStatistics(
                isAdmin,
                currentUserId,
                buildingId,
                repoMode,
                selectedMonth,
                selectedQuarter,
                selectedYear,
                new StatisticsRepository.OnStatisticsLoadedListener() {
                    @Override
                    public void onSuccess(StatisticsRepository.StatisticsSummary summary) {
                        DialogUtils.dismissLoadingDialog();
                        if(!isAdded()) return;
                        bindSummary(summary);
                    }
                    @Override
                    public void onFailure(Exception e) {
                        DialogUtils.dismissLoadingDialog();
                        if(!isAdded()) return;
                        Toast.makeText(requireContext(),"Lỗi tải thống kê: "+e.getMessage(),Toast.LENGTH_LONG).show();
                    }
                }
        );
    }
}