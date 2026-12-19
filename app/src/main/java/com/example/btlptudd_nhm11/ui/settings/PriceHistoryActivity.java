package com.example.btlptudd_nhm11.ui.settings;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.btlptudd_nhm11.R;
import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.firebase.FirebaseHelper;
import com.example.btlptudd_nhm11.core.models.PriceHistory;
import com.example.btlptudd_nhm11.core.utils.DialogUtils;
import com.example.btlptudd_nhm11.core.utils.SessionManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class PriceHistoryActivity extends AppCompatActivity {

    private ImageView ivBack;
    private TextView tvBuildingName, tvHistoryCount;
    private RecyclerView rvHistory;
    private LinearLayout llEmptyState;
    private PriceHistoryAdapter adapter;
    private List<PriceHistory> historyList;

    private String buildingId = "";
    private String buildingName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_price_history);

        if (getIntent() != null) {
            buildingId = getIntent().getStringExtra("building_id");
            buildingName = getIntent().getStringExtra("building_name");
        }
        if (buildingId == null) {
            buildingId = "";
        }

        initViews();
        setupListeners();
        loadHistory();
    }

    private void initViews() {
        ivBack = findViewById(R.id.iv_back);
        tvBuildingName = findViewById(R.id.tv_building_name);
        tvHistoryCount = findViewById(R.id.tv_history_count);
        rvHistory = findViewById(R.id.rv_history);
        llEmptyState = findViewById(R.id.ll_empty_state);

        if (buildingName != null && !buildingName.isEmpty()) {
            tvBuildingName.setText(buildingName);
        }

        historyList = new ArrayList<>();
        adapter = new PriceHistoryAdapter(historyList);
        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        rvHistory.setAdapter(adapter);
    }

    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());
    }

    private void loadHistory() {
        if (buildingId == null || buildingId.isEmpty()) {
            SessionManager sessionManager =
                    new SessionManager(this);
            String currentUserId = sessionManager.getCurrentUserId();
            if (currentUserId == null || currentUserId.isEmpty()) {
                currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                        ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                        : "";
            }

            if (currentUserId.isEmpty()) {
                showEmptyHistoryState();
                return;
            }

            FirebaseHelper.getFirestore().collection(FirestoreCollections.BUILDINGS)
                    .whereEqualTo("createdBy", currentUserId)
                    .limit(1)
                    .get()
                    .addOnSuccessListener(snap -> {
                        if (snap != null && !snap.isEmpty()) {
                            buildingId = snap.getDocuments().get(0).getId();
                            String name = snap.getDocuments().get(0).getString("buildingName");
                            if (name == null || name.isEmpty()) {
                                name = snap.getDocuments().get(0).getString("name");
                            }
                            if (name != null && !name.isEmpty()) {
                                buildingName = name;
                                tvBuildingName.setText(buildingName);
                            }
                            fetchHistoryForBuilding(buildingId);
                        } else {
                            showEmptyHistoryState();
                        }
                    })
                    .addOnFailureListener(e -> showEmptyHistoryState());
            return;
        }

        fetchHistoryForBuilding(buildingId);
    }

    private void fetchHistoryForBuilding(String bId) {
        DialogUtils.showLoadingDialog(this, "Đang tải lịch sử...");

        FirebaseHelper.getFirestore().collection(FirestoreCollections.PRICE_CONFIGS)
                .document(bId)
                .collection("history")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    DialogUtils.dismissLoadingDialog();
                    historyList.clear();

                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                            PriceHistory history = doc.toObject(PriceHistory.class);
                            if (history != null) {
                                historyList.add(history);
                            }
                        }
                        historyList.sort((h1, h2) -> {
                            if (h1.updatedAt == null && h2.updatedAt == null) return 0;
                            if (h1.updatedAt == null) return 1;
                            if (h2.updatedAt == null) return -1;
                            return h2.updatedAt.compareTo(h1.updatedAt);
                        });

                        tvHistoryCount.setText(historyList.size() + " lần cập nhật");
                        llEmptyState.setVisibility(View.GONE);
                        rvHistory.setVisibility(View.VISIBLE);
                    } else {
                        showEmptyHistoryState();
                    }
                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(e -> {
                    DialogUtils.dismissLoadingDialog();
                    Toast.makeText(this, "Lỗi tải lịch sử: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    showEmptyHistoryState();
                });
    }

    private void showEmptyHistoryState() {
        tvHistoryCount.setText("0 lần cập nhật");
        llEmptyState.setVisibility(View.VISIBLE);
        rvHistory.setVisibility(View.GONE);
    }
}