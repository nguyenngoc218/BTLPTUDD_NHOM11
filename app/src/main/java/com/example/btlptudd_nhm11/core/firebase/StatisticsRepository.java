package com.example.btlptudd_nhm11.core.firebase;

import androidx.annotation.NonNull;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.Building;
import com.example.btlptudd_nhm11.core.models.Invoice;
import com.example.btlptudd_nhm11.core.models.Maintenance;
import com.example.btlptudd_nhm11.core.utils.ValidationUtils;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

public class StatisticsRepository {

    public static final String ALL_BUILDINGS_ID = "ALL"; // [MỚI]

    public static class MonthlyPoint {
        public final int month;
        public final String label;
        public final double paidRevenue;
        public final double debtAmount;
        public final double maintenanceCost;

        public MonthlyPoint(int month, String label, double paidRevenue, double debtAmount, double maintenanceCost) {
            this.month = month;
            this.label = label;
            this.paidRevenue = paidRevenue;
            this.debtAmount = debtAmount;
            this.maintenanceCost = maintenanceCost;
        }
    }

    // [MỚI] Điểm dữ liệu doanh thu của từng tòa để vẽ biểu đồ cột khi chọn "Tất cả tòa nhà"
    public static class BuildingPoint {
        public final String buildingId;
        public final String label;
        public final double paidRevenue;

        public BuildingPoint(String buildingId, String label, double paidRevenue) {
            this.buildingId = buildingId;
            this.label = label;
            this.paidRevenue = paidRevenue;
        }
    }

    public static class StatisticsSummary {
        public double totalRevenue;
        public double previousPeriodRevenue;
        public double totalDebt;
        public int unpaidInvoiceCount;
        public double maintenanceCost;
        public int maintenanceCount;
        public double netProfit;
        public double roomIncome;
        public double utilityIncome;
        public double serviceIncome;
        public int totalRooms;
        public int occupiedRooms;
        public double occupancyRate;
        public double collectionRate;
        public final List<MonthlyPoint> chartMonths = new ArrayList<>();
        public final List<BuildingPoint> buildingBreakdowns = new ArrayList<>(); // [MỚI]
    }

    public interface OnBuildingsLoadedListener {
        void onSuccess(List<Building> buildings);
        void onFailure(Exception e);
    }

    public interface OnStatisticsLoadedListener {
        void onSuccess(StatisticsSummary summary);
        void onFailure(Exception e);
    }

    private final FirebaseFirestore db;

    public StatisticsRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    public void getBuildings(boolean isAdminOrOwner, String userId, @NonNull OnBuildingsLoadedListener listener) {
        if (ValidationUtils.isEmpty(userId)) {
            userId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : "";
        }
        if (ValidationUtils.isEmpty(userId)) {
            listener.onSuccess(new ArrayList<>());
            return;
        }

        Query query;
        if (isAdminOrOwner) {
            query = db.collection(FirestoreCollections.BUILDINGS)
                    .whereEqualTo("createdBy", userId);
        } else {
            query = db.collection(FirestoreCollections.BUILDINGS)
                    .whereArrayContains("employeeIds", userId);
        }

        query.get()
                .addOnSuccessListener(querySnapshot -> {
                    List<Building> result = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        Building b = doc.toObject(Building.class);
                        if (b == null) {
                            b = new Building();
                        }
                        if (ValidationUtils.isEmpty(b.buildingId)) {
                            b.buildingId = doc.getId();
                        }
                        result.add(b);
                    }
                    listener.onSuccess(result);
                })
                .addOnFailureListener(listener::onFailure);
    }

    public void loadStatistics(String buildingId,
                               int filterMode,
                               int selectedMonth,
                               int selectedQuarter,
                               int selectedYear,
                               @NonNull OnStatisticsLoadedListener listener) {
        String uid = FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                : "";
        loadStatistics(true, uid, buildingId, filterMode, selectedMonth, selectedQuarter, selectedYear, listener);
    }

    public void loadStatistics(boolean isAdmin,
                               String currentUserId,
                               String buildingId,
                               int filterMode,
                               int selectedMonth,
                               int selectedQuarter,
                               int selectedYear,
                               @NonNull OnStatisticsLoadedListener listener) {
        boolean isAllBuildings = ALL_BUILDINGS_ID.equalsIgnoreCase(buildingId) || ValidationUtils.isEmpty(buildingId);

        // [MỚI] Chế độ "Tất cả tòa nhà": lấy danh sách tòa thuộc tài khoản hiện tại, tổng hợp từng tòa và cộng gộp
        if (isAllBuildings) {
            getBuildings(isAdmin, currentUserId, new OnBuildingsLoadedListener() {
                @Override
                public void onSuccess(List<Building> buildings) {
                    if (buildings.isEmpty()) {
                        listener.onSuccess(createEmptySummary(filterMode, selectedMonth, selectedQuarter, selectedYear));
                        return;
                    }

                    final int total = buildings.size();
                    final AtomicInteger completed = new AtomicInteger(0);
                    final StatisticsSummary[] perBuildingSummaries = new StatisticsSummary[total];
                    final Exception[] firstError = new Exception[1];

                    for (int i = 0; i < total; i++) {
                        final int index = i;
                        Building b = buildings.get(i);
                        fetchSingleBuildingSummary(b.buildingId, filterMode, selectedMonth, selectedQuarter, selectedYear,
                                new OnStatisticsLoadedListener() {
                                    @Override
                                    public void onSuccess(StatisticsSummary singleSummary) {
                                        perBuildingSummaries[index] = singleSummary;
                                        if (completed.incrementAndGet() == total) {
                                            if (firstError[0] != null) {
                                                listener.onFailure(firstError[0]);
                                                return;
                                            }
                                            StatisticsSummary merged = mergeSummaries(
                                                    buildings,
                                                    perBuildingSummaries,
                                                    filterMode,
                                                    selectedMonth,
                                                    selectedQuarter,
                                                    selectedYear
                                            );
                                            listener.onSuccess(merged);
                                        }
                                    }

                                    @Override
                                    public void onFailure(Exception e) {
                                        if (firstError[0] == null) {
                                            firstError[0] = e;
                                        }
                                        if (completed.incrementAndGet() == total) {
                                            listener.onFailure(firstError[0]);
                                        }
                                    }
                                });
                    }
                }

                @Override
                public void onFailure(Exception e) {
                    listener.onFailure(e);
                }
            });
            return;
        }

        // [CẬP NHẬT] Trường hợp xem 1 tòa nhà cụ thể
        fetchSingleBuildingSummary(buildingId, filterMode, selectedMonth, selectedQuarter, selectedYear, listener);
    }

    // [MỚI] Cộng gộp kết quả của tất cả các tòa và lưu doanh thu từng tòa vào buildingBreakdowns
    private StatisticsSummary mergeSummaries(List<Building> buildings,
                                             StatisticsSummary[] summaries,
                                             int filterMode,
                                             int selectedMonth,
                                             int selectedQuarter,
                                             int selectedYear) {
        StatisticsSummary merged = createEmptySummary(filterMode, selectedMonth, selectedQuarter, selectedYear);

        for (int i = 0; i < buildings.size(); i++) {
            Building b = buildings.get(i);
            StatisticsSummary s = summaries[i];
            if (s == null) continue;

            merged.totalRevenue += s.totalRevenue;
            merged.previousPeriodRevenue += s.previousPeriodRevenue;
            merged.totalDebt += s.totalDebt;
            merged.unpaidInvoiceCount += s.unpaidInvoiceCount;
            merged.maintenanceCost += s.maintenanceCost;
            merged.maintenanceCount += s.maintenanceCount;
            merged.roomIncome += s.roomIncome;
            merged.utilityIncome += s.utilityIncome;
            merged.serviceIncome += s.serviceIncome;
            merged.totalRooms += s.totalRooms;
            merged.occupiedRooms += s.occupiedRooms;

            for (int mIdx = 0; mIdx < merged.chartMonths.size() && mIdx < s.chartMonths.size(); mIdx++) {
                MonthlyPoint targetMp = merged.chartMonths.get(mIdx);
                MonthlyPoint srcMp = s.chartMonths.get(mIdx);
                merged.chartMonths.set(mIdx, new MonthlyPoint(
                        targetMp.month,
                        targetMp.label,
                        targetMp.paidRevenue + srcMp.paidRevenue,
                        targetMp.debtAmount + srcMp.debtAmount,
                        targetMp.maintenanceCost + srcMp.maintenanceCost
                ));
            }

            String shortLabel = !ValidationUtils.isEmpty(b.buildingName) ? b.buildingName : b.buildingId;
            merged.buildingBreakdowns.add(new BuildingPoint(b.buildingId, shortLabel, s.totalRevenue));
        }

        merged.netProfit = merged.totalRevenue - merged.maintenanceCost;
        merged.occupancyRate = merged.totalRooms > 0
                ? (merged.occupiedRooms * 100.0 / merged.totalRooms)
                : 0.0;
        double billedTotal = merged.totalRevenue + merged.totalDebt;
        merged.collectionRate = billedTotal > 0
                ? (merged.totalRevenue * 100.0 / billedTotal)
                : 0.0;

        return merged;
    }

    // [CẬP NHẬT] Lấy số liệu cho 1 tòa nhà cụ thể (sẵn sàng nối InvoiceRepository / phòng / bảo trì)
    private void fetchSingleBuildingSummary(String buildingId,
                                            int filterMode,
                                            int selectedMonth,
                                            int selectedQuarter,
                                            int selectedYear,
                                            @NonNull OnStatisticsLoadedListener listener) {
        db.collection("rooms")
                .whereEqualTo("buildingId", buildingId)
                .get()
                .addOnSuccessListener(roomSnap -> {
                    int totalRooms = roomSnap.size();
                    int occupiedRooms = 0;
                    for (QueryDocumentSnapshot doc : roomSnap) {
                        Boolean occupied = doc.getBoolean("occupied");
                        String status = doc.getString("status");
                        if (Boolean.TRUE.equals(occupied) || "OCCUPIED".equalsIgnoreCase(status)) {
                            occupiedRooms++;
                        }
                    }
                    loadInvoicesAndMaintenance(
                            buildingId,
                            filterMode,
                            selectedMonth,
                            selectedQuarter,
                            selectedYear,
                            totalRooms,
                            occupiedRooms,
                            listener
                    );
                })
                .addOnFailureListener(listener::onFailure);
    }
    // [CẬP NHẬT MỚI] Truy vấn invoices và maintenance để tính thực thu, công nợ, cơ cấu nguồn thu, kỳ trước và bảo trì
    private void loadInvoicesAndMaintenance(String buildingId,
                                            int filterMode,
                                            int selectedMonth,
                                            int selectedQuarter,
                                            int selectedYear,
                                            int totalRooms,
                                            int occupiedRooms,
                                            @NonNull OnStatisticsLoadedListener listener) {
        db.collection(FirestoreCollections.INVOICES)
                .whereEqualTo("buildingId", buildingId)
                .get()
                .addOnSuccessListener(invoiceSnap -> {
                    double[] paidByMonth = new double[13];
                    double[] debtByMonth = new double[13];
                    double[] maintByMonth = new double[13];

                    int unpaidCount = 0;
                    double roomIncome = 0.0;
                    double utilityIncome = 0.0;
                    double serviceIncome = 0.0;
                    double previousPeriodRevenue = 0.0;

                    int startMonth;
                    int endMonth;
                    if (filterMode == 1) {
                        startMonth = selectedMonth;
                        endMonth = selectedMonth;
                    } else if (filterMode == 2) {
                        startMonth = (selectedQuarter - 1) * 3 + 1;
                        endMonth = startMonth + 2;
                    } else {
                        startMonth = 1;
                        endMonth = 12;
                    }

                    for (QueryDocumentSnapshot doc : invoiceSnap) {
                        Invoice inv = doc.toObject(Invoice.class);
                        if (inv == null) continue;

                        int m = inv.month;
                        int y = inv.year;
                        boolean isPaid = "PAID".equalsIgnoreCase(inv.status);

                        if (y == selectedYear && m >= 1 && m <= 12) {
                            if (isPaid) {
                                paidByMonth[m] += inv.totalAmount;
                            } else {
                                debtByMonth[m] += inv.totalAmount;
                            }

                            if (m >= startMonth && m <= endMonth) {
                                if (!isPaid) {
                                    unpaidCount++;
                                }
                                if (isPaid) {
                                    roomIncome += inv.roomAmount;
                                    utilityIncome += (inv.electricAmount + inv.waterAmount);
                                    serviceIncome += inv.serviceFee;
                                }
                            }
                        }

                        if (isPreviousPeriodInvoice(filterMode, selectedMonth, selectedQuarter, selectedYear, m, y) && isPaid) {
                            previousPeriodRevenue += inv.totalAmount;
                        }
                    }

                    final double finalRoomIncome = roomIncome;
                    final double finalUtilityIncome = utilityIncome;
                    final double finalServiceIncome = serviceIncome;
                    final int finalUnpaidCount = unpaidCount;
                    final double finalPrevRevenue = previousPeriodRevenue;

                    db.collection(FirestoreCollections.MAINTENANCE)
                            .whereEqualTo("buildingId", buildingId)
                            .get()
                            .addOnSuccessListener(maintSnap -> {
                                int maintenanceCount = 0;
                                Calendar cal = Calendar.getInstance();

                                for (QueryDocumentSnapshot doc : maintSnap) {
                                    Maintenance item = doc.toObject(Maintenance.class);
                                    if (item == null || item.createdAt == null) continue;

                                    cal.setTime(item.createdAt.toDate());
                                    int m = cal.get(Calendar.MONTH) + 1;
                                    int y = cal.get(Calendar.YEAR);

                                    if (y == selectedYear && m >= 1 && m <= 12) {
                                        maintByMonth[m] += item.repairCost;
                                        if (m >= startMonth && m <= endMonth) {
                                            maintenanceCount++;
                                        }
                                    }
                                }

                                StatisticsSummary summary = buildPeriodSummary(
                                        filterMode,
                                        selectedMonth,
                                        selectedQuarter,
                                        selectedYear,
                                        totalRooms,
                                        occupiedRooms,
                                        paidByMonth,
                                        debtByMonth,
                                        maintByMonth,
                                        finalUnpaidCount,
                                        finalRoomIncome,
                                        finalUtilityIncome,
                                        finalServiceIncome,
                                        maintenanceCount,
                                        finalPrevRevenue
                                );
                                listener.onSuccess(summary);
                            })
                            .addOnFailureListener(listener::onFailure);
                })
                .addOnFailureListener(listener::onFailure);
    }

    // [CẬP NHẬT MỚI] Xác định hóa đơn thuộc kỳ trước để tính % tăng trưởng
    private boolean isPreviousPeriodInvoice(int filterMode,
                                            int selectedMonth,
                                            int selectedQuarter,
                                            int selectedYear,
                                            int invMonth,
                                            int invYear) {
        if (filterMode == 1) {
            int prevMonth = selectedMonth == 1 ? 12 : selectedMonth - 1;
            int prevYear = selectedMonth == 1 ? selectedYear - 1 : selectedYear;
            return invMonth == prevMonth && invYear == prevYear;
        } else if (filterMode == 2) {
            int prevQuarter = selectedQuarter == 1 ? 4 : selectedQuarter - 1;
            int prevYear = selectedQuarter == 1 ? selectedYear - 1 : selectedYear;
            int qStart = (prevQuarter - 1) * 3 + 1;
            int qEnd = qStart + 2;
            return invYear == prevYear && invMonth >= qStart && invMonth <= qEnd;
        } else {
            return invYear == (selectedYear - 1);
        }
    }
    private StatisticsSummary buildPeriodSummary(int filterMode,
                                                 int selectedMonth,
                                                 int selectedQuarter,
                                                 int selectedYear,
                                                 int totalRooms,
                                                 int occupiedRooms,
                                                 double[] paidByMonth,
                                                 double[] debtByMonth,
                                                 double[] maintByMonth,
                                                 int unpaidCount,
                                                 double roomIncome,
                                                 double utilityIncome,
                                                 double serviceIncome,
                                                 int maintenanceCount,
                                                 double previousPeriodRevenue) {
        StatisticsSummary summary = new StatisticsSummary();
        summary.totalRooms = totalRooms;
        summary.occupiedRooms = occupiedRooms;
        summary.occupancyRate = totalRooms > 0 ? (occupiedRooms * 100.0 / totalRooms) : 0.0;
        summary.unpaidInvoiceCount = unpaidCount;
        summary.roomIncome = roomIncome;
        summary.utilityIncome = utilityIncome;
        summary.serviceIncome = serviceIncome;
        summary.maintenanceCount = maintenanceCount;
        summary.previousPeriodRevenue = previousPeriodRevenue;

        int startMonth;
        int endMonth;
        if (filterMode == 1) {
            startMonth = selectedMonth;
            endMonth = selectedMonth;
        } else if (filterMode == 2) {
            startMonth = (selectedQuarter - 1) * 3 + 1;
            endMonth = startMonth + 2;
        } else {
            startMonth = 1;
            endMonth = 12;
        }

        double totalRev = 0;
        double totalDebt = 0;
        double totalMaint = 0;

        for (int m = startMonth; m <= endMonth; m++) {
            double p = paidByMonth[m];
            double d = debtByMonth[m];
            double mt = maintByMonth[m];
            totalRev += p;
            totalDebt += d;
            totalMaint += mt;
            summary.chartMonths.add(new MonthlyPoint(
                    m,
                    String.format(Locale.getDefault(), "T%d", m),
                    p,
                    d,
                    mt
            ));
        }

        summary.totalRevenue = totalRev;
        summary.totalDebt = totalDebt;
        summary.maintenanceCost = totalMaint;
        summary.netProfit = totalRev - totalMaint;
        double billedTotal = totalRev + totalDebt;
        summary.collectionRate = billedTotal > 0 ? (totalRev * 100.0 / billedTotal) : 0.0;
        return summary;
    }

    private StatisticsSummary createEmptySummary(int filterMode,
                                                 int selectedMonth,
                                                 int selectedQuarter,
                                                 int selectedYear) {
        return buildPeriodSummary(
                filterMode,
                selectedMonth,
                selectedQuarter,
                selectedYear,
                0,
                0,
                new double[13],
                new double[13],
                new double[13],
                0,
                0.0,
                0.0,
                0.0,
                0,
                0.0
        );
    }
}