package com.example.btlptudd_nhm11;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.btlptudd_nhm11.core.firebase.BuildingRepository;
import com.example.btlptudd_nhm11.core.firebase.StatisticsRepository;
import com.example.btlptudd_nhm11.core.models.Building;
import com.example.btlptudd_nhm11.core.utils.CloudinaryHelper;
import com.example.btlptudd_nhm11.core.utils.IntentsKey;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.example.btlptudd_nhm11.ui.building.BuildingFragment;
import com.example.btlptudd_nhm11.ui.overview_admin.OverviewFragment;
import com.example.btlptudd_nhm11.ui.room.RoomFragment;
import com.example.btlptudd_nhm11.ui.settings.AdminSettingsFragment;
import com.example.btlptudd_nhm11.ui.statistics.StatisticsFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private String currentId = ""; // luu id htai de truy van tnha cho nv
    private BuildingRepository buildingRepository = new BuildingRepository(); // Dùng kiểm tra số tòa nhà của nhân viên khi bấm tab Phòng trọ
    private BottomNavigationView bottomNavigationView;
    private boolean isAdmin = true; // Tạm thời để true/false test 2 quyền, sau lấy từ Session/Intent
    private final BottomNavigationView.OnItemSelectedListener navItemSelectedListener = item -> {
        int itemId = item.getItemId();
        if (!isAdmin && itemId == R.id.nav_rooms) {
            handleStaffRoomsTabClick();
            return true;
        }
        if (itemId == R.id.nav_invoices) {
            Intent intent = new Intent(MainActivity.this, InvoiceMainActivity.class);
            intent.putExtra(IntentsKey.EXTRA_USER_ROLE, isAdmin ? "ADMIN" : "STAFF");
            startActivity(intent);
            return false;
        }
        Fragment targetFragment = isAdmin ? getAdminFragment(itemId) : getStaffFragment(itemId);
        if (targetFragment != null) {
            openRootFragment(targetFragment);
            return true;
        }
        return false;
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // Đảm bảo icon trên Status Bar và Navigation Bar có màu tối (dễ nhìn trên nền sáng)
        WindowInsetsControllerCompat controller =
                new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(true);
        controller.setAppearanceLightNavigationBars(true);

        // Khởi tạo Cloudinary dùng chung cho toàn bộ app
        CloudinaryHelper.initCloudinary(this);

        // 1. Lấy trạng thái phân quyền từ SessionManager
        SessionManager session = new SessionManager(this);
        // [TẠM TEST] Gán tạm quyền để vào test giao diện
        //new SessionManager(this).saveSession("test_uid_001", "Tài khoản Test", "ADMIN"); // hoặc "STAFF"
        isAdmin = session.isAdmin();
        //currentId = session.getCurrentUserId() != null ? session.getCurrentUserId() : "";

        // 2. Ánh xạ BottomNavigationView và nạp menu theo quyền
        bottomNavigationView = findViewById(R.id.bottom_navigation);
        setupBottomNavigation();
        setupFragmentTabSync(); // Tự động cập nhật màu tô tab khi Fragment được resume

        // 3. Mở tab theo Intent (nếu có) hoặc tab mặc định khi khởi tạo lần đầu
        if (savedInstanceState == null) {
            int defaultTabId = isAdmin ? R.id.nav_overview : R.id.nav_tasks;
            String targetTab = getIntent() != null
                    ? getIntent().getStringExtra(InvoiceMainActivity.EXTRA_TARGET_TAB)
                    : null;
            int resolvedTabId = !TextUtils.isEmpty(targetTab) ? mapTargetTabToMenuId(targetTab) : 0;
            if (resolvedTabId != 0 && bottomNavigationView.getMenu().findItem(resolvedTabId) != null) {
                bottomNavigationView.setSelectedItemId(resolvedTabId);
            } else {
                bottomNavigationView.setSelectedItemId(defaultTabId);
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        applyTargetTabFromIntent(intent);
    }

    private void applyTargetTabFromIntent(@Nullable Intent intent) {
        if (intent == null || bottomNavigationView == null) return;
        String targetTab = intent.getStringExtra(InvoiceMainActivity.EXTRA_TARGET_TAB);
        if (TextUtils.isEmpty(targetTab)) return;
        int resolvedTabId = mapTargetTabToMenuId(targetTab);
        if (resolvedTabId != 0 && bottomNavigationView.getMenu().findItem(resolvedTabId) != null) {
            bottomNavigationView.setSelectedItemId(resolvedTabId);
        }
    }

    private int mapTargetTabToMenuId(@NonNull String targetTab) {
        switch (targetTab.toLowerCase(Locale.ROOT)) {
            case "overview":
                return R.id.nav_overview;
            case "tasks":
                return R.id.nav_tasks;
            case "rooms":
                return R.id.nav_rooms;
            case "statistics":
                return R.id.nav_statistics;
            case "settings":
                return R.id.nav_settings;
            case "account":
                return R.id.nav_account;
            default:
                return 0;
        }
    }

    // Xử lý khi nhân viên bấm tab Phòng trọ trên BottomNavigationView
    private void handleStaffRoomsTabClick() {
        // Phòng trường hợp buildingRepository chưa khởi tạo
        if (buildingRepository == null) {
            buildingRepository = new BuildingRepository();
        }
        buildingRepository.getBuildings(false, currentId, new BuildingRepository.OnBuildingsLoadedListener() {
            @Override
            public void onSuccess(List<Building> buildings) {
                if(isFinishing() || isDestroyed()) return;
                if(buildings == null || buildings.isEmpty()){
                    Toast.makeText(MainActivity.this,"Bạn chưa được phân công tòa nhà nào!",Toast.LENGTH_LONG).show();
                    return;
                }
                if(buildings.size() == 1){
                    // Chỉ được phân 1 tòa nhà => mở thẳng danh sách phòng của tòa đó
                    Building onlyBuilding = buildings.get(0);
                    RoomFragment roomFragment = RoomFragment.newInstance(
                            onlyBuilding.buildingId,
                            onlyBuilding.buildingName,
                            onlyBuilding.totalFloors
                    );
                    openRootFragment(roomFragment);
                    highlightBottomTab(R.id.nav_rooms);
                } else {
                    // xử lý cho phụ trách nhiều tòa (<1)
                    Toast.makeText(MainActivity.this,"Vui lòng một tòa nhà cụ thể trong danh sách tòa nhà phụ trách!",Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Exception e) {
                if(isFinishing() || isDestroyed()) return;
                Toast.makeText(MainActivity.this,"Không kiểm tra được danh sách tòa nhà: "+e.getMessage(),Toast.LENGTH_LONG).show();
            }
        });
    }
    // hàm để các frag con yc tô màu lại tab trên thanh điều hg
    public void highlightBottomTab(int menuItemId){
        if(bottomNavigationView == null) return;
        // Chỉ chọn nếu item có trong menu hiện tại (tránh lỗi khi menu Admin/Staff khác nhau)
        if(bottomNavigationView.getMenu().findItem(menuItemId) == null) return;
        if(bottomNavigationView.getSelectedItemId() == menuItemId){ return;
        }
        bottomNavigationView.setOnItemSelectedListener(null);
        bottomNavigationView.setSelectedItemId(menuItemId);
        bottomNavigationView.setOnItemSelectedListener(navItemSelectedListener);
    }
    private void setupFragmentTabSync() {
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(
                new FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {
                        super.onFragmentResumed(fm, f);
                        int targetTabId = -1;
                        if(isAdmin) {
                            if(f instanceof OverviewFragment){
                                targetTabId = R.id.nav_overview;
                            } else if (f instanceof BuildingFragment || f instanceof RoomFragment) {
                                targetTabId=R.id.nav_rooms;
                            } else if (f instanceof StatisticsFragment) {
                                targetTabId = R.id.nav_statistics;
                            } else if (f instanceof AdminSettingsFragment){
                                targetTabId = R.id.nav_settings;
                            }
                        } else {
                            if(f instanceof BuildingFragment){
                                targetTabId = R.id.nav_tasks;
                            } else if (f instanceof RoomFragment) {
                                targetTabId=R.id.nav_rooms;
                            }
                        }
                        if(targetTabId != -1){
                            highlightBottomTab(targetTabId);
                        }
                    }
                },
                false
        );
    }

    private void setupBottomNavigation() {
        bottomNavigationView.getMenu().clear();
        bottomNavigationView.inflateMenu(isAdmin ? R.menu.menu_bottom_admin : R.menu.menu_bottom_staff);
        bottomNavigationView.setOnItemSelectedListener(navItemSelectedListener);
    }

    private Fragment getAdminFragment(int itemId) {
        if (itemId == R.id.nav_overview) {
            return new OverviewFragment();
        } else if (itemId == R.id.nav_rooms) {
            return BuildingFragment.newInstance(false);
        } else if (itemId == R.id.nav_statistics) {
            return StatisticsFragment.newInstance(StatisticsRepository.ALL_BUILDINGS_ID, "Tất cả tòa nhà");
        } else if (itemId == R.id.nav_settings) {
            return new AdminSettingsFragment();
        }
        return null;
    }

    private Fragment getStaffFragment(int itemId) {
        if (itemId == R.id.nav_tasks) {
            return BuildingFragment.newInstance(false);
        } else if (itemId == R.id.nav_rooms) {
            return RoomFragment.newInstance("", "", 0);
        } else if (itemId == R.id.nav_invoices) {
            return new Fragment(); // Thay bằng StaffInvoicesFragment()
        } else if (itemId == R.id.nav_account) {
            return new AdminSettingsFragment(); // Thay bằng StaffAccountFragment()
        }
        return null;
    }

    private void openRootFragment(@NonNull Fragment fragment) {
        FragmentManager fm = getSupportFragmentManager();
        if(fm.getBackStackEntryCount() >0){
            fm.popBackStack(null,FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
        fm.beginTransaction()
                .replace(R.id.nav_host_fragment, fragment)
                .commitAllowingStateLoss();
    }
}