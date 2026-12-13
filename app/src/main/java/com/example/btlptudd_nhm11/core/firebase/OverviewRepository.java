package com.example.btlptudd_nhm11.core.firebase;

import androidx.annotation.NonNull;

// [CẬP NHẬT] Import thêm FirestoreCollections & User để đếm nhân sự (role = "EMP")
import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.Building;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class OverviewRepository {

    public static class UnpaidInvoiceItem {
        public final String invoiceId;
        public final String buildingId;
        public final String roomLabel;
        public final String tenantName;
        public final double amount;

        public UnpaidInvoiceItem(String invoiceId,
                                 String buildingId,
                                 String roomLabel,
                                 String tenantName,
                                 double amount) {
            this.invoiceId = invoiceId;
            this.buildingId = buildingId;
            this.roomLabel = roomLabel;
            this.tenantName = tenantName;
            this.amount = amount;
        }
    }

    public static class BuildingOverviewStats {
        public final String buildingId;
        public final String buildingName;
        public int totalRooms;
        public int rentedRooms;
        public int vacantRooms;
        public int maintenanceRooms;
        public final List<String> maintenanceRoomNames = new ArrayList<>();
        public int totalTenants;

        public int unpaidInvoiceCount;
        public double totalUnpaidAmount;
        public final List<UnpaidInvoiceItem> unpaidInvoices = new ArrayList<>();

        public double totalIncome;
        public double totalExpense;
        public double netProfit;

        // [CẬP NHẬT] Số nhân sự được phân công phụ trách riêng tòa nhà này
        public int staffCount;

        public BuildingOverviewStats(String buildingId, String buildingName) {
            this.buildingId = buildingId;
            this.buildingName = buildingName;
        }
    }

    public static class OverviewSummary {
        public final List<Building> buildings = new ArrayList<>();
        public final Map<String, BuildingOverviewStats> perBuildingStats = new HashMap<>();
        public final BuildingOverviewStats allBuildingsStats = new BuildingOverviewStats("ALL", "Tất cả tòa nhà");
        // [CẬP NHẬT] Tổng số nhân sự toàn hệ thống (role = "EMP")
        public int staffCount;
    }

    public interface OnOverviewLoadedListener {
        void onSuccess(OverviewSummary summary);
        void onFailure(Exception e);
    }

    private final FirebaseFirestore db;

    public OverviewRepository() {
        // [CẬP NHẬT] Dùng FirebaseHelper.getFirestore() đồng bộ với module nhân sự
        this.db = FirebaseHelper.getFirestore();
    }

    public void loadOverview(@NonNull OnOverviewLoadedListener listener) {
        // [CẬP NHẬT] Dùng hằng số FirestoreCollections.BUILDINGS thay cho chuỗi cứng "buildings"
        db.collection(FirestoreCollections.BUILDINGS)
                .get()
                .addOnSuccessListener(buildingSnap -> {
                    List<Building> buildings = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : buildingSnap) {
                        Building b = doc.toObject(Building.class);
                        if (b == null) {
                            b = new Building();
                        }
                        if (ValidationUtils.isEmpty(b.buildingId)) {
                            b.buildingId = doc.getId();
                        }
                        if (ValidationUtils.isEmpty(b.buildingName)) {
                            String nameField = doc.getString("name");
                            if (!ValidationUtils.isEmpty(nameField)) {
                                b.buildingName = nameField;
                            }
                        }
                        buildings.add(b);
                    }

                    OverviewSummary summary = new OverviewSummary();
                    summary.buildings.addAll(buildings);

                    // [CẬP NHẬT] Truy vấn danh sách nhân viên (role = "EMP") từ USERS để tính tổng & theo từng tòa
                    db.collection(FirestoreCollections.USERS)
                            .whereEqualTo("role", "EMP")
                            .get()
                            .addOnSuccessListener(staffSnap -> {
                                List<User> staffList = new ArrayList<>();
                                for (QueryDocumentSnapshot uDoc : staffSnap) {
                                    User u = uDoc.toObject(User.class);
                                    if (u != null) {
                                        u.userId = uDoc.getId();
                                        staffList.add(u);
                                    }
                                }
                                summary.staffCount = staffList.size();
                                summary.allBuildingsStats.staffCount = staffList.size();

                                if (buildings.isEmpty()) {
                                    listener.onSuccess(summary);
                                    return;
                                }

                                loadBuildingDetails(buildings, staffList, summary, listener);
                            })
                            .addOnFailureListener(e -> {
                                if (buildings.isEmpty()) {
                                    listener.onSuccess(summary);
                                    return;
                                }
                                loadBuildingDetails(buildings, new ArrayList<>(), summary, listener);
                            });
                })
                .addOnFailureListener(listener::onFailure);
    }

    // [CẬP NHẬT] Tách phần tải chi tiết phòng & hóa đơn cho từng tòa để dùng chung sau khi lấy danh sách nhân sự
    private void loadBuildingDetails(List<Building> buildings,
                                     List<User> staffList,
                                     OverviewSummary summary,
                                     OnOverviewLoadedListener listener) {
        final int count = buildings.size();
        final AtomicInteger done = new AtomicInteger(0);
        final Object lock = new Object();

        Calendar cal = Calendar.getInstance();
        int curMonth = cal.get(Calendar.MONTH) + 1;
        int curYear = cal.get(Calendar.YEAR);

        for (Building b : buildings) {
            String bId = b.buildingId;
            String bName = !ValidationUtils.isEmpty(b.buildingName) ? b.buildingName : bId;
            BuildingOverviewStats bStats = new BuildingOverviewStats(bId, bName);

            // [CẬP NHẬT] Đếm số nhân sự có bId nằm trong assignedBuildingIds
            int assignedStaff = 0;
            for (User staff : staffList) {
                if (staff.assignedBuildingIds != null && staff.assignedBuildingIds.contains(bId)) {
                    assignedStaff++;
                }
            }
            bStats.staffCount = assignedStaff;

            db.collection("rooms")
                    .whereEqualTo("buildingId", bId)
                    .get()
                    .addOnSuccessListener(roomSnap -> {
                        bStats.totalRooms = roomSnap.size();
                        for (QueryDocumentSnapshot rDoc : roomSnap) {
                            Boolean occupied = rDoc.getBoolean("occupied");
                            String status = rDoc.getString("status");
                            String roomName = rDoc.getString("roomName");
                            if (ValidationUtils.isEmpty(roomName)) {
                                roomName = rDoc.getString("name");
                            }
                            if (ValidationUtils.isEmpty(roomName)) {
                                roomName = rDoc.getId();
                            }

                            Long tenantCountLong = rDoc.getLong("tenantCount");
                            if (tenantCountLong != null && tenantCountLong > 0) {
                                bStats.totalTenants += tenantCountLong.intValue();
                            }

                            if ("MAINTENANCE".equalsIgnoreCase(status) || "REPAIR".equalsIgnoreCase(status)) {
                                bStats.maintenanceRooms++;
                                bStats.maintenanceRoomNames.add(roomName);
                            } else if (Boolean.TRUE.equals(occupied)
                                    || "OCCUPIED".equalsIgnoreCase(status)
                                    || "RENTED".equalsIgnoreCase(status)) {
                                bStats.rentedRooms++;
                                if (tenantCountLong == null || tenantCountLong == 0) {
                                    bStats.totalTenants += 1;
                                }
                            } else {
                                bStats.vacantRooms++;
                            }
                        }

                        db.collection("invoices")
                                .whereEqualTo("buildingId", bId)
                                .get()
                                .addOnSuccessListener(invSnap -> {
                                    for (QueryDocumentSnapshot iDoc : invSnap) {
                                        Double total = iDoc.getDouble("totalAmount");
                                        if (total == null) {
                                            Double roomAmt = iDoc.getDouble("roomAmount");
                                            Double elecAmt = iDoc.getDouble("electricAmount");
                                            Double waterAmt = iDoc.getDouble("waterAmount");
                                            Double svcAmt = iDoc.getDouble("serviceFee");
                                            total = (roomAmt != null ? roomAmt : 0)
                                                    + (elecAmt != null ? elecAmt : 0)
                                                    + (waterAmt != null ? waterAmt : 0)
                                                    + (svcAmt != null ? svcAmt : 0);
                                        }

                                        String status = iDoc.getString("status");
                                        boolean isPaid = "PAID".equalsIgnoreCase(status);

                                        Long mLong = iDoc.getLong("month");
                                        Long yLong = iDoc.getLong("year");
                                        boolean inCurrentPeriod = (mLong == null || mLong.intValue() == curMonth)
                                                && (yLong == null || yLong.intValue() == curYear);

                                        if (isPaid && inCurrentPeriod) {
                                            bStats.totalIncome += total;
                                        } else if (!isPaid) {
                                            bStats.unpaidInvoiceCount++;
                                            bStats.totalUnpaidAmount += total;
                                            String roomLabel = iDoc.getString("roomName");
                                            if (ValidationUtils.isEmpty(roomLabel)) {
                                                roomLabel = iDoc.getString("roomId");
                                            }
                                            String tenantName = iDoc.getString("tenantName");
                                            if (ValidationUtils.isEmpty(tenantName)) {
                                                tenantName = "Khách thuê";
                                            }
                                            bStats.unpaidInvoices.add(new UnpaidInvoiceItem(
                                                    iDoc.getId(), bId, roomLabel, tenantName, total
                                            ));
                                        }
                                    }

                                    bStats.netProfit = bStats.totalIncome - bStats.totalExpense;

                                    synchronized (lock) {
                                        summary.perBuildingStats.put(bId, bStats);
                                        accumulateToAll(summary.allBuildingsStats, bStats);
                                    }

                                    if (done.incrementAndGet() == count) {
                                        summary.allBuildingsStats.netProfit =
                                                summary.allBuildingsStats.totalIncome
                                                        - summary.allBuildingsStats.totalExpense;
                                        listener.onSuccess(summary);
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    synchronized (lock) {
                                        bStats.netProfit = bStats.totalIncome - bStats.totalExpense;
                                        summary.perBuildingStats.put(bId, bStats);
                                        accumulateToAll(summary.allBuildingsStats, bStats);
                                    }
                                    if (done.incrementAndGet() == count) {
                                        summary.allBuildingsStats.netProfit =
                                                summary.allBuildingsStats.totalIncome
                                                        - summary.allBuildingsStats.totalExpense;
                                        listener.onSuccess(summary);
                                    }
                                });
                    })
                    .addOnFailureListener(e -> {
                        synchronized (lock) {
                            summary.perBuildingStats.put(bId, bStats);
                            accumulateToAll(summary.allBuildingsStats, bStats);
                        }
                        if (done.incrementAndGet() == count) {
                            listener.onSuccess(summary);
                        }
                    });
        }
    }

    private void accumulateToAll(BuildingOverviewStats all, BuildingOverviewStats src) {
        all.totalRooms += src.totalRooms;
        all.rentedRooms += src.rentedRooms;
        all.vacantRooms += src.vacantRooms;
        all.maintenanceRooms += src.maintenanceRooms;
        all.maintenanceRoomNames.addAll(src.maintenanceRoomNames);
        all.totalTenants += src.totalTenants;

        all.unpaidInvoiceCount += src.unpaidInvoiceCount;
        all.totalUnpaidAmount += src.totalUnpaidAmount;
        all.unpaidInvoices.addAll(src.unpaidInvoices);

        all.totalIncome += src.totalIncome;
        all.totalExpense += src.totalExpense;
    }
}