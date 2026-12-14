package com.example.btlptudd_nhm11.ui.settings;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.firebase.StaffRepository;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;

import java.util.ArrayList;
import java.util.List;

public class StaffListActivity extends AppCompatActivity {

    private ImageView ivBack;
    private TextView tvStaffCount, tvStaffStats;
    private EditText etSearch;
    private TextView chipAll, chipActive, chipInactive;
    private RecyclerView rvStaff;
    private View llEmptyState;
    private Button btnAddStaff;

    private StaffRepository repository;
    private StaffAdapter adapter;
    private List<User> allStaffList = new ArrayList<>();
    private List<User> filteredList = new ArrayList<>();
    private String currentFilter = "ALL"; // ALL, ACTIVE, INACTIVE

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_staff_list);

        repository = new StaffRepository(this);

        initViews();
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
    }

    private void initViews() {
        ivBack = findViewById(R.id.iv_back);
        tvStaffCount = findViewById(R.id.tv_staff_count);
        tvStaffStats = findViewById(R.id.tv_staff_stats);
        etSearch = findViewById(R.id.et_search_staff);
        chipAll = findViewById(R.id.chip_filter_all);
        chipActive = findViewById(R.id.chip_filter_active);
        chipInactive = findViewById(R.id.chip_filter_inactive);
        rvStaff = findViewById(R.id.rv_staff);
        llEmptyState = findViewById(R.id.ll_empty_state);
        btnAddStaff = findViewById(R.id.btn_add_staff);

        adapter = new StaffAdapter(this, filteredList, this::updateStatsUI);
        rvStaff.setLayoutManager(new LinearLayoutManager(this));
        rvStaff.setAdapter(adapter);
    }

    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());
        
        btnAddStaff.setOnClickListener(v -> {
            startActivity(new Intent(this, AddStaffActivity.class));
        });

        chipAll.setOnClickListener(v -> applyFilter("ALL"));
        chipActive.setOnClickListener(v -> applyFilter("ACTIVE"));
        chipInactive.setOnClickListener(v -> applyFilter("INACTIVE"));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilter(currentFilter);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void loadData() {
        DialogUtils.showLoadingDialog(this, "Đang tải danh sách...");
        repository.getStaffList(new StaffRepository.GetStaffListCallback() {
            @Override
            public void onSuccess(List<User> staffList) {
                DialogUtils.dismissLoadingDialog();
                allStaffList.clear();
                allStaffList.addAll(staffList);
                applyFilter(currentFilter);
            }

            @Override
            public void onError(String message) {
                DialogUtils.dismissLoadingDialog();
                Toast.makeText(StaffListActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applyFilter(String filterType) {
        currentFilter = filterType;
        String query = etSearch.getText().toString().toLowerCase().trim();
        filteredList.clear();

        for (User user : allStaffList) {
            boolean matchFilter = true;
            if (filterType.equals("ACTIVE") && !user.isActive) matchFilter = false;
            if (filterType.equals("INACTIVE") && user.isActive) matchFilter = false;

            boolean matchSearch = true;
            if (!query.isEmpty()) {
                String name = user.fullName != null ? user.fullName.toLowerCase() : "";
                String phone = user.phone != null ? user.phone.toLowerCase() : "";
                matchSearch = name.contains(query) || phone.contains(query);
            }

            if (matchFilter && matchSearch) {
                filteredList.add(user);
            }
        }

        adapter.notifyDataSetChanged();
        updateChipsUI();
        updateStatsUI();
        
        if (filteredList.isEmpty()) {
            rvStaff.setVisibility(View.GONE);
            llEmptyState.setVisibility(View.VISIBLE);
        } else {
            rvStaff.setVisibility(View.VISIBLE);
            llEmptyState.setVisibility(View.GONE);
        }
    }

    private void updateChipsUI() {
        // Reset all
        chipAll.setBackgroundResource(R.drawable.bg_chip_unselected);
        chipAll.setTextColor(getResources().getColor(R.color.text_secondary));
        chipActive.setBackgroundResource(R.drawable.bg_chip_unselected);
        chipActive.setTextColor(getResources().getColor(R.color.text_secondary));
        chipInactive.setBackgroundResource(R.drawable.bg_chip_unselected);
        chipInactive.setTextColor(getResources().getColor(R.color.text_secondary));

        // Highlight selected
        if (currentFilter.equals("ALL")) {
            chipAll.setBackgroundResource(R.drawable.bg_chip_selected);
            chipAll.setTextColor(getResources().getColor(R.color.surface));
        } else if (currentFilter.equals("ACTIVE")) {
            chipActive.setBackgroundResource(R.drawable.bg_chip_selected);
            chipActive.setTextColor(getResources().getColor(R.color.surface));
        } else {
            chipInactive.setBackgroundResource(R.drawable.bg_chip_selected);
            chipInactive.setTextColor(getResources().getColor(R.color.surface));
        }
    }

    private void updateStatsUI() {
        int total = allStaffList.size();
        int active = 0;
        for (User u : allStaffList) {
            if (u.isActive) active++;
        }
        int inactive = total - active;

        tvStaffCount.setText(total + " Nhân sự");
        tvStaffStats.setText(active + " Hoạt động • " + inactive + " Đã khóa");
        
        chipAll.setText("Tất cả (" + total + ")");
        chipActive.setText("Đang hoạt động (" + active + ")");
        chipInactive.setText("Đã khóa (" + inactive + ")");
    }
}