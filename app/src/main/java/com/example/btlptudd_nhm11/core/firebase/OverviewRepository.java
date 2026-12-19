package com.example.btlptudd_nhm11.core.firebase;

import androidx.annotation.NonNull;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.Building;
import com.example.btlptudd_nhm11.core.models.Maintenance;
import com.example.btlptudd_nhm11.core.models.User;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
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
        public final String buildingName;
        public final String roomLabel;
        public final String tenantName;
        public final double amount;

        public UnpaidInvoiceItem(String invoiceId,
                                 String buildingId,
                                 String buildingName,
                                 String roomLabel,
                                 String tenantName,
                                 double amount) {
            this.invoiceId = invoiceId;
            this.buildingId = buildingId;
            this.buildingName = buildingName;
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

        // Số nhân sự được phân công phụ trách riêng tòa nhà này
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
        // Tổng số nhân sự toàn hệ thống (role = "EMP")
        public int staffCount;
    }

    public interface OnOverviewLoadedListener {
        void onSuccess(OverviewSummary summary);
        void onFailure(Exception e);
    }

    private final FirebaseFirestore db;

    public OverviewRepository() {
        this.db = FirebaseHelper.getFirestore();
    }

    public void loadOverview(@NonNull OnOverviewLoadedListener listener) {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                : "";
        loadOverview(true, currentUserId, listener);
    }

    public void loadOverview(boolean isAdmin, String currentUserId, @NonNull OnOverviewLoadedListener listener) {
        if (ValidationUtils.isEmpty(currentUserId)) {
            listener.onSuccess(new OverviewSummary());
            return;
        }

        Query query;
        if (isAdmin) {
            query = db.collection(FirestoreCollections.BUILDINGS)
                    .whereEqualTo("createdBy", currentUserId);
        } else {
            query = db.collection(FirestoreCollections.BUILDINGS)
                    .whereArrayContains("employeeIds", currentUserId);
        }

        query.get()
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

                    if (buildings.isEmpty()) {
                        listener.onSuccess(summary);
                        return;
                    }

                    // Tải trước bảng tra cứu tên khách thuê (tenantId -> fullName) để map cho hóa đơn chưa thu
                    Map<String, String> tenantNameMap = new HashMap<>();
                    db.collection(FirestoreCollections.TENANTS)
                            .get()
                            .addOnSuccessListener(tenantSnap -> {
                                for (QueryDocumentSnapshot tDoc : tenantSnap) {
                                    String tId = tDoc.getString("tenantId");
                                    if (ValidationUtils.isEmpty(tId)) {
                                        tId = tDoc.getId();
                                    }
                                    String fullName = tDoc.getString("fullName");
                                    if (ValidationUtils.isEmpty(fullName)) {
                                        fullName = tDoc.getString("name");
                                    }
                                    if (!ValidationUtils.isEmpty(tId) && !ValidationUtils.isEmpty(fullName)) {
                                        tenantNameMap.put(tId.trim(), fullName.trim());
                                    }
                                }
                                loadStaffAndDetails(isAdmin, currentUserId, buildings, tenantNameMap, summary, listener);
                            })
                            .addOnFailureListener(e ->
                                    loadStaffAndDetails(isAdmin, currentUserId, buildings, tenantNameMap, summary, listener)
                            );
                })
                .addOnFailureListener(listener::onFailure);
    }

    // [CẬP NHẬT] Tách bước tải danh sách nhân sự để truyền kèm tenantNameMap xuống loadBuildingDetails
    private void loadStaffAndDetails(boolean isAdmin,
                                     String currentUserId,
                                     List<Building> buildings,
                                     Map<String, String> tenantNameMap,
                                     OverviewSummary summary,
                                     OnOverviewLoadedListener listener) {
        Query staffQuery;
        if (isAdmin) {
            staffQuery = db.collection(FirestoreCollections.USERS)
                    .whereEqualTo("createdBy", currentUserId);
        } else {
            staffQuery = db.collection(FirestoreCollections.USERS)
                    .whereEqualTo("role", "EMP");
        }

        staffQuery.get()
                .addOnSuccessListener(staffSnap -> {
                    List<User> staffList = new ArrayList<>();
                    for (QueryDocumentSnapshot uDoc : staffSnap) {
                        User u = uDoc.toObject(User.class);
                        if (u != null && "EMP".equalsIgnoreCase(u.role)) {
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

                    loadBuildingDetails(buildings, staffList, tenantNameMap, summary, listener);
                })
                .addOnFailureListener(e -> {
                    if (buildings.isEmpty()) {
                        listener.onSuccess(summary);
                        return;
                    }
                    loadBuildingDetails(buildings, new ArrayList<>(), tenantNameMap, summary, listener);
                });
    }

    private void loadBuildingDetails(List<Building> buildings,
                                     List<User> staffList,
                                     Map<String, String> tenantNameMap,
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

            int assignedStaff = 0;
            for (User staff : staffList) {
                if (staff.assignedBuildingIds != null && staff.assignedBuildingIds.contains(bId)) {
                    assignedStaff++;
                }
            }
            bStats.staffCount = assignedStaff;

            db.collection(FirestoreCollections.ROOMS)
                    .whereEqualTo("buildingId", bId)
                    .get()
                    .addOnSuccessListener(roomSnap -> {
                        // [CẬP NHẬT] Lưu bản đồ roomId -> tên phòng thật để tra cứu khi dựng danh sách hóa đơn chưa thu
                        Map<String, String> roomNameMap = new HashMap<>();
                        Map<String, String> roomTenantIdMap = new HashMap<>();

                        bStats.totalRooms = roomSnap.size();
                        for (QueryDocumentSnapshot rDoc : roomSnap) {
                            Boolean occupied = rDoc.getBoolean("occupied");
                            String status = rDoc.getString("status");
                            String roomName = rDoc.getString("roomName");
                            if (ValidationUtils.isEmpty(roomName)) {
                                roomName = rDoc.getString("name");
                            }
                            String displayRoomName = !ValidationUtils.isEmpty(roomName)
                                    ? roomName.trim()
                                    : rDoc.getId();

                            // [CẬP NHẬT] Map theo cả document ID và roomId (nếu có) để tránh lệch key
                            roomNameMap.put(rDoc.getId(), displayRoomName);
                            String roomIdField = rDoc.getString("roomId");
                            if (!ValidationUtils.isEmpty(roomIdField)) {
                                roomNameMap.put(roomIdField.trim(), displayRoomName);
                            }

                            // [CẬP NHẬT] Lưu dự phòng tenantId đang gắn với phòng (nếu có)
                            String roomTenantId = rDoc.getString("tenantId");
                            if (!ValidationUtils.isEmpty(roomTenantId)) {
                                roomTenantIdMap.put(rDoc.getId(), roomTenantId.trim());
                                if (!ValidationUtils.isEmpty(roomIdField)) {
                                    roomTenantIdMap.put(roomIdField.trim(), roomTenantId.trim());
                                }
                            }

                            Long tenantCountLong = rDoc.getLong("tenantCount");
                            if (tenantCountLong != null && tenantCountLong > 0) {
                                bStats.totalTenants += tenantCountLong.intValue();
                            }

                            if ("MAINTENANCE".equalsIgnoreCase(status) || "REPAIR".equalsIgnoreCase(status)) {
                                bStats.maintenanceRooms++;
                                bStats.maintenanceRoomNames.add(displayRoomName);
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

                        // [CẬP NHẬT] Đọc thêm hợp đồng của tòa nhà để lấy tên khách theo roomId khi hóa đơn không lưu tenantName
                        db.collection(FirestoreCollections.CONTRACTS)
                                .whereEqualTo("buildingId", bId)
                                .get()
                                .addOnSuccessListener(contractSnap -> {
                                    Map<String, String> roomContractTenantNameMap = new HashMap<>();
                                    for (QueryDocumentSnapshot cDoc : contractSnap) {
                                        String cStatus = cDoc.getString("status");
                                        String cRoomId = cDoc.getString("roomId");
                                        String cTenantId = cDoc.getString("tenantId");
                                        if (!ValidationUtils.isEmpty(cRoomId) && !ValidationUtils.isEmpty(cTenantId)) {
                                            String tName = tenantNameMap.get(cTenantId.trim());
                                            if (!ValidationUtils.isEmpty(tName)) {
                                                // Ưu tiên hợp đồng ACTIVE nếu có
                                                if (!roomContractTenantNameMap.containsKey(cRoomId.trim())
                                                        || "ACTIVE".equalsIgnoreCase(cStatus)) {
                                                    roomContractTenantNameMap.put(cRoomId.trim(), tName);
                                                }
                                            }
                                        }
                                    }

                                    loadInvoicesForBuilding(
                                            bId, bStats, curMonth, curYear,
                                            roomNameMap, roomTenantIdMap,
                                            roomContractTenantNameMap, tenantNameMap,
                                            count, done, lock, summary, listener
                                    );
                                })
                                .addOnFailureListener(e -> loadInvoicesForBuilding(
                                        bId, bStats, curMonth, curYear,
                                        roomNameMap, roomTenantIdMap,
                                        new HashMap<>(), tenantNameMap,
                                        count, done, lock, summary, listener
                                ));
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

    // [CẬP NHẬT] Tách riêng hàm đọc hóa đơn & map tên phòng + tên khách thuê cho UnpaidInvoiceItem
    private void loadInvoicesForBuilding(String bId,
                                         BuildingOverviewStats bStats,
                                         int curMonth,
                                         int curYear,
                                         Map<String, String> roomNameMap,
                                         Map<String, String> roomTenantIdMap,
                                         Map<String, String> roomContractTenantNameMap,
                                         Map<String, String> tenantNameMap,
                                         int count,
                                         AtomicInteger done,
                                         Object lock,
                                         OverviewSummary summary,
                                         OnOverviewLoadedListener listener) {
        db.collection(FirestoreCollections.INVOICES)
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
                            String docId = iDoc.getId();
                            boolean alreadyExists = false;
                            for (UnpaidInvoiceItem existing : bStats.unpaidInvoices) {
                                if (docId.equals(existing.invoiceId)) {
                                    alreadyExists = true;
                                    break;
                                }
                            }
                            if (!alreadyExists) {
                                bStats.unpaidInvoiceCount++;
                                bStats.totalUnpaidAmount += total;

                                // [CẬP NHẬT] Tra cứu tên phòng thật từ roomNameMap trước khi dùng roomId
                                String roomId = iDoc.getString("roomId");
                                String roomLabel = iDoc.getString("roomName");
                                if (ValidationUtils.isEmpty(roomLabel) && !ValidationUtils.isEmpty(roomId)) {
                                    roomLabel = roomNameMap.get(roomId.trim());
                                }
                                if (ValidationUtils.isEmpty(roomLabel)) {
                                    roomLabel = !ValidationUtils.isEmpty(roomId) ? roomId.trim() : "Phòng";
                                }
                                // [CẬP NHẬT] Tra cứu tên khách thuê từ tenantNameMap / hợp đồng / phòng
                                String tenantName = iDoc.getString("tenantName");
                                if (ValidationUtils.isEmpty(tenantName)) {
                                    String tenantId = iDoc.getString("tenantId");
                                    if (!ValidationUtils.isEmpty(tenantId)) {
                                        tenantName = tenantNameMap.get(tenantId.trim());
                                    }
                                }
                                if (ValidationUtils.isEmpty(tenantName) && !ValidationUtils.isEmpty(roomId)) {
                                    tenantName = roomContractTenantNameMap.get(roomId.trim());
                                }
                                if (ValidationUtils.isEmpty(tenantName) && !ValidationUtils.isEmpty(roomId)) {
                                    String fallbackTenantId = roomTenantIdMap.get(roomId.trim());
                                    if (!ValidationUtils.isEmpty(fallbackTenantId)) {
                                        tenantName = tenantNameMap.get(fallbackTenantId);
                                    }
                                }
                                if (ValidationUtils.isEmpty(tenantName)) {
                                    tenantName = "";
                                }
                                bStats.unpaidInvoices.add(new UnpaidInvoiceItem(
                                        docId, bId,bStats.buildingName, roomLabel, tenantName.trim(), total
                                ));
                            }
                        }
                    }

                    bStats.netProfit = bStats.totalIncome - bStats.totalExpense;
                    loadMaintenancesForBuilding(
                            bId, bStats, curMonth, curYear,
                            roomNameMap, count, done, lock, summary, listener
                    );
                })
                .addOnFailureListener(e -> {
                    loadMaintenancesForBuilding(
                            bId, bStats, curMonth, curYear,
                            roomNameMap, count, done, lock, summary, listener
                    );
                });
    }
    private void loadMaintenancesForBuilding(String bId,
                                             BuildingOverviewStats bStats,
                                             int curMonth,
                                             int curYear,
                                             Map<String, String> roomNameMap,
                                             int count,
                                             AtomicInteger done,
                                             Object lock,
                                             OverviewSummary summary,
                                             OnOverviewLoadedListener listener) {
        db.collection(FirestoreCollections.MAINTENANCE)
                .whereEqualTo("buildingId", bId)
                .get()
                .addOnSuccessListener(mSnap -> {
                    int ticketCount = 0;
                    List<String> ticketLabels = new ArrayList<>();

                    for (QueryDocumentSnapshot mDoc : mSnap) {
                        Maintenance m = mDoc.toObject(Maintenance.class);
                        if (m == null) continue;

                        // Lọc theo tháng/năm hiện tại (ưu tiên completedAt, lùi về createdAt)
                        Timestamp ts = m.completedAt != null ? m.completedAt : m.createdAt;
                        if (ts == null) continue;
                        Calendar c = Calendar.getInstance();
                        c.setTime(ts.toDate());
                        int mMonth = c.get(Calendar.MONTH) + 1;
                        int mYear = c.get(Calendar.YEAR);
                        if (mMonth != curMonth || mYear != curYear) continue;

                        ticketCount++;
                        String label = null;
                        if (!ValidationUtils.isEmpty(m.roomId) && roomNameMap != null) {
                            label = roomNameMap.get(m.roomId.trim());
                        }
                        if (ValidationUtils.isEmpty(label)) {
                            label = "Khu chung";
                        }
                        if (!ticketLabels.contains(label)) {
                            ticketLabels.add(label);
                        }
                    }

                    // Ghi đè bằng số phiếu thực tế của tòa nhà trong tháng hiện tại
                    bStats.maintenanceRooms = ticketCount;
                    bStats.maintenanceRoomNames.clear();
                    bStats.maintenanceRoomNames.addAll(ticketLabels);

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