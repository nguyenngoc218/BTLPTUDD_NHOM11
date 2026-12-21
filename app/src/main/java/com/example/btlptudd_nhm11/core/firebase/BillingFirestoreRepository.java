package com.example.btlptudd_nhm11.core.firebase;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.Building;
import com.example.btlptudd_nhm11.core.models.Contract;
import com.example.btlptudd_nhm11.core.models.Invoice;
import com.example.btlptudd_nhm11.core.models.Payment;
import com.example.btlptudd_nhm11.core.models.PriceConfig;
import com.example.btlptudd_nhm11.core.models.Room;
import com.example.btlptudd_nhm11.core.models.ServiceItem;
import com.example.btlptudd_nhm11.core.models.UtilityReading;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BillingFirestoreRepository {

    public static final String COLLECTION_INVOICE_DETAILS = "invoice_details";

    public static final String STATUS_UNPAID = "UNPAID";
    public static final String STATUS_PAID = "PAID";
    public static final String ROOM_VACANT = "VACANT";
    public static final String ROOM_OCCUPIED = "OCCUPIED";
    public static final String CONTRACT_ACTIVE = "ACTIVE";

    public interface DataCallback<T> {
        void onSuccess(T result);
        void onError(@NonNull Exception e);
    }

    public static class BillingRateBundle {
        public double roomPrice;
        public double electricityPrice;
        public double waterPrice;
        public List<ServiceItem> activeServices = new ArrayList<>();
        public double totalServiceFee;
        @Nullable
        public String effectiveBuildingId;
        @Nullable
        public String activeContractId;
        @Nullable
        public String activeTenantId;
    }

    public static class InvoiceGenerationResult {
        public UtilityReading reading;
        public Invoice invoice;
        public Map<String, Object> invoiceDetailMap;
    }

    private final FirebaseFirestore db;

    public BillingFirestoreRepository() {
        this.db = FirebaseHelper.getFirestore();
    }

    public void fetchBuildings(@Nullable String filterEmployeeId,
                               boolean isAdmin,
                               @NonNull DataCallback<List<Building>> callback) {
        String currentUserId = filterEmployeeId;
        if (TextUtils.isEmpty(currentUserId)) {
            currentUserId = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                    : "";
        }
        if (TextUtils.isEmpty(currentUserId)) {
            callback.onSuccess(new ArrayList<>());
            return;
        }

        Query query = isAdmin
                ? db.collection(FirestoreCollections.BUILDINGS).whereEqualTo("createdBy", currentUserId)
                : db.collection(FirestoreCollections.BUILDINGS).whereArrayContains("employeeIds", currentUserId);

        query.get()
                .addOnSuccessListener(snap -> {
                    List<Building> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        Building b = doc.toObject(Building.class);
                        if (b == null) continue;
                        if (TextUtils.isEmpty(b.buildingId)) {
                            b.buildingId = doc.getId();
                        }
                        list.add(b);
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(callback::onError);
    }

    public void resolveRatesForRoom(@NonNull String buildingId,
                                    @NonNull String roomId,
                                    @NonNull DataCallback<BillingRateBundle> callback) {
        BillingRateBundle bundle = new BillingRateBundle();

        db.collection(FirestoreCollections.ROOMS).document(roomId).get()
                .addOnSuccessListener(roomSnap -> {
                    Room room = roomSnap.toObject(Room.class);
                    if (room != null) {
                        bundle.roomPrice = room.roomPrice;
                        bundle.activeContractId = room.currentContractId;
                    }
                    String effectiveBuildingId = !TextUtils.isEmpty(buildingId)
                            ? buildingId.trim()
                            : (room != null && !TextUtils.isEmpty(room.buildingId) ? room.buildingId.trim() : "");
                    bundle.effectiveBuildingId = effectiveBuildingId;

                    loadPriceConfig(effectiveBuildingId, new DataCallback<PriceConfig>() {
                        @Override
                        public void onSuccess(PriceConfig config) {
                            if (config != null) {
                                bundle.electricityPrice = config.electricityPrice;
                                bundle.waterPrice = config.waterPrice;
                                if (bundle.roomPrice <= 0) {
                                    bundle.roomPrice = config.defaultRoomPrice;
                                }
                                if (config.services != null) {
                                    for (ServiceItem item : config.services) {
                                        if (item != null && item.active) {
                                            ServiceItem copy = new ServiceItem();
                                            copy.id = item.id;
                                            copy.name = item.name;
                                            copy.price = item.price;
                                            copy.unit = item.unit;
                                            copy.active = item.active;
                                            copy.sortOrder = item.sortOrder;
                                            bundle.activeServices.add(copy);
                                            bundle.totalServiceFee += item.price;
                                        }
                                    }
                                }
                            }

                            loadActiveContract(roomId, new DataCallback<Contract>() {
                                @Override
                                public void onSuccess(Contract contract) {
                                    if (contract != null) {
                                        bundle.activeContractId = contract.contractId;
                                        bundle.activeTenantId = contract.tenantId;
                                        if (contract.roomPrice > 0) {
                                            bundle.roomPrice = contract.roomPrice;
                                        }
                                    }
                                    callback.onSuccess(bundle);
                                }

                                @Override
                                public void onError(@NonNull Exception e) {
                                    callback.onError(e);
                                }
                            });
                        }

                        @Override
                        public void onError(@NonNull Exception e) {
                            callback.onError(e);
                        }
                    });
                })
                .addOnFailureListener(callback::onError);
    }

    private void loadPriceConfig(@Nullable String buildingId,
                                 @NonNull DataCallback<PriceConfig> callback) {
        if (!TextUtils.isEmpty(buildingId)) {
            db.collection(FirestoreCollections.PRICE_CONFIGS)
                    .whereEqualTo("buildingId", buildingId)
                    .limit(1)
                    .get()
                    .addOnSuccessListener(query -> {
                        if (!query.isEmpty()) {
                            PriceConfig cfg = query.getDocuments().get(0).toObject(PriceConfig.class);
                            callback.onSuccess(cfg);
                        } else {
                            loadFallbackPriceConfig(callback);
                        }
                    })
                    .addOnFailureListener(callback::onError);
        } else {
            loadFallbackPriceConfig(callback);
        }
    }

    private void loadFallbackPriceConfig(@NonNull DataCallback<PriceConfig> callback) {
        db.collection(FirestoreCollections.PRICE_CONFIGS)
                .limit(1)
                .get()
                .addOnSuccessListener(query -> {
                    PriceConfig cfg = query.isEmpty()
                            ? null
                            : query.getDocuments().get(0).toObject(PriceConfig.class);
                    callback.onSuccess(cfg);
                })
                .addOnFailureListener(callback::onError);
    }

    private void loadActiveContract(@NonNull String roomId,
                                    @NonNull DataCallback<Contract> callback) {
        db.collection(FirestoreCollections.CONTRACTS)
                .whereEqualTo("roomId", roomId)
                .whereEqualTo("status", CONTRACT_ACTIVE)
                .limit(1)
                .get()
                .addOnSuccessListener(query -> {
                    Contract c = query.isEmpty()
                            ? null
                            : query.getDocuments().get(0).toObject(Contract.class);
                    callback.onSuccess(c);
                })
                .addOnFailureListener(callback::onError);
    }

    public void saveReadingAndGenerateInvoice(@Nullable String existingInvoiceId,
                                              @NonNull String buildingId,
                                              @NonNull String roomId,
                                              int month,
                                              int year,
                                              double oldElectricIndex,
                                              double newElectricIndex,
                                              double oldWaterIndex,
                                              double newWaterIndex,
                                              @Nullable String recordedBy,
                                              @Nullable Timestamp dueDate,
                                              @NonNull DataCallback<InvoiceGenerationResult> callback) {
        saveReadingAndGenerateInvoice(
                existingInvoiceId,
                buildingId,
                roomId,
                month,
                year,
                oldElectricIndex,
                newElectricIndex,
                oldWaterIndex,
                newWaterIndex,
                0.0,
                recordedBy,
                dueDate,
                callback
        );
    }

    public void saveReadingAndGenerateInvoice(@Nullable String existingInvoiceId,
                                              @NonNull String buildingId,
                                              @NonNull String roomId,
                                              int month,
                                              int year,
                                              double oldElectricIndex,
                                              double newElectricIndex,
                                              double oldWaterIndex,
                                              double newWaterIndex,
                                              double fallbackServiceFee,
                                              @Nullable String recordedBy,
                                              @Nullable Timestamp dueDate,
                                              @NonNull DataCallback<InvoiceGenerationResult> callback) {
        resolveRatesForRoom(buildingId, roomId, new DataCallback<BillingRateBundle>() {
            @Override
            public void onSuccess(BillingRateBundle rates) {
                String effectiveBuildingId = !TextUtils.isEmpty(rates.effectiveBuildingId)
                        ? rates.effectiveBuildingId
                        : (buildingId != null ? buildingId.trim() : "");

                double elecUsed = Math.max(0.0, newElectricIndex - oldElectricIndex);
                double waterUsed = Math.max(0.0, newWaterIndex - oldWaterIndex);

                double electricAmount = elecUsed * rates.electricityPrice;
                double waterAmount = waterUsed * rates.waterPrice;
                double serviceFee = rates.totalServiceFee > 0
                        ? rates.totalServiceFee
                        : Math.max(0.0, fallbackServiceFee);
                double roomAmount = rates.roomPrice;
                double totalAmount = roomAmount + electricAmount + waterAmount + serviceFee;

                Timestamp now = Timestamp.now();

                String readingId = "UR_" + roomId + "_" + year + "_" + String.format("%02d", month);
                UtilityReading reading = new UtilityReading();
                reading.readingId = readingId;
                reading.roomId = roomId;
                reading.buildingId = effectiveBuildingId;
                reading.month = month;
                reading.year = year;
                reading.oldElectricIndex = oldElectricIndex;
                reading.newElectricIndex = newElectricIndex;
                reading.electricityPrice = rates.electricityPrice;
                reading.oldWaterIndex = oldWaterIndex;
                reading.newWaterIndex = newWaterIndex;
                reading.waterPrice = rates.waterPrice;
                reading.readingDate = now;
                reading.recordedBy = recordedBy;

                String invoiceId = !TextUtils.isEmpty(existingInvoiceId)
                        ? existingInvoiceId.trim()
                        : ("INV_" + roomId + "_" + year + "_" + String.format("%02d", month));

                Invoice invoice = new Invoice();
                invoice.invoiceId = invoiceId;
                invoice.buildingId = effectiveBuildingId;
                invoice.roomId = roomId;
                invoice.contractId = rates.activeContractId;
                invoice.tenantId = rates.activeTenantId;
                invoice.month = month;
                invoice.year = year;
                invoice.roomAmount = roomAmount;
                invoice.electricAmount = electricAmount;
                invoice.waterAmount = waterAmount;
                invoice.appliedServices = rates.activeServices;
                invoice.serviceFee = serviceFee;
                invoice.totalAmount = totalAmount;
                invoice.status = STATUS_UNPAID;
                invoice.createdAt = now;
                invoice.dueDate = dueDate;

                Map<String, Object> detailMap = new HashMap<>();
                detailMap.put("invoiceDetailId", "INVD_" + invoiceId);
                detailMap.put("invoiceId", invoiceId);
                detailMap.put("readingId", readingId);
                detailMap.put("roomId", roomId);
                detailMap.put("buildingId", effectiveBuildingId);
                detailMap.put("month", month);
                detailMap.put("year", year);
                detailMap.put("oldElectricIndex", oldElectricIndex);
                detailMap.put("newElectricIndex", newElectricIndex);
                detailMap.put("electricUsed", elecUsed);
                detailMap.put("electricityPrice", rates.electricityPrice);
                detailMap.put("electricAmount", electricAmount);
                detailMap.put("oldWaterIndex", oldWaterIndex);
                detailMap.put("newWaterIndex", newWaterIndex);
                detailMap.put("waterUsed", waterUsed);
                detailMap.put("waterPrice", rates.waterPrice);
                detailMap.put("waterAmount", waterAmount);
                detailMap.put("roomAmount", roomAmount);
                detailMap.put("serviceFee", serviceFee);
                detailMap.put("totalAmount", totalAmount);
                detailMap.put("updatedAt", now);

                WriteBatch batch = db.batch();
                batch.set(db.collection(FirestoreCollections.UTILITY_READINGS).document(readingId), reading);
                batch.set(db.collection(FirestoreCollections.INVOICES).document(invoiceId), invoice);
                batch.set(db.collection(COLLECTION_INVOICE_DETAILS).document("INVD_" + invoiceId), detailMap);

                batch.commit()
                        .addOnSuccessListener(unused -> {
                            InvoiceGenerationResult res = new InvoiceGenerationResult();
                            res.reading = reading;
                            res.invoice = invoice;
                            res.invoiceDetailMap = detailMap;
                            callback.onSuccess(res);
                        })
                        .addOnFailureListener(callback::onError);
            }

            @Override
            public void onError(@NonNull Exception e) {
                callback.onError(e);
            }
        });
    }

    public void confirmPayment(@NonNull Invoice invoice,
                               @NonNull String paymentMethod,
                               @Nullable String receivedBy,
                               @Nullable String note,
                               @NonNull DataCallback<Payment> callback) {
        if (TextUtils.isEmpty(invoice.invoiceId)) {
            callback.onError(new IllegalArgumentException("invoiceId không được rỗng"));
            return;
        }

        String paymentId = "PAY_" + invoice.invoiceId + "_" + System.currentTimeMillis();
        Payment payment = new Payment();
        payment.paymentId = paymentId;
        payment.invoiceId = invoice.invoiceId;
        payment.amount = invoice.totalAmount;
        payment.paymentMethod = paymentMethod;
        payment.paymentDate = new Timestamp(new Date());
        payment.receivedBy = receivedBy;
        payment.note = note;

        WriteBatch batch = db.batch();
        batch.set(db.collection(FirestoreCollections.PAYMENTS).document(paymentId), payment);

        Map<String, Object> invoiceUpdates = new HashMap<>();
        invoiceUpdates.put("status", STATUS_PAID);
        batch.update(db.collection(FirestoreCollections.INVOICES).document(invoice.invoiceId), invoiceUpdates);

        if (!TextUtils.isEmpty(invoice.roomId)) {
            Map<String, Object> roomUpdates = new HashMap<>();
            roomUpdates.put("status", !TextUtils.isEmpty(invoice.contractId) ? ROOM_OCCUPIED : ROOM_VACANT);
            roomUpdates.put("updatedAt", Timestamp.now());
            batch.update(db.collection(FirestoreCollections.ROOMS).document(invoice.roomId), roomUpdates);
        }

        batch.commit()
                .addOnSuccessListener(unused -> {
                    invoice.status = STATUS_PAID;
                    callback.onSuccess(payment);
                })
                .addOnFailureListener(callback::onError);
    }

    public void fetchInvoicesByCycle(@Nullable String buildingId,
                                     int month,
                                     int year,
                                     @NonNull DataCallback<List<Invoice>> callback) {
        db.collection(FirestoreCollections.INVOICES)
                .whereEqualTo("month", month)
                .whereEqualTo("year", year)
                .get()
                .addOnSuccessListener(query -> {
                    List<Invoice> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : query) {
                        Invoice inv = doc.toObject(Invoice.class);
                        if (inv == null) continue;
                        if (TextUtils.isEmpty(inv.invoiceId)) {
                            inv.invoiceId = doc.getId();
                        }
                        if (TextUtils.isEmpty(buildingId) || buildingId.equalsIgnoreCase(inv.buildingId)) {
                            list.add(inv);
                        }
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(callback::onError);
    }

    public void fetchPayments(@NonNull DataCallback<List<Payment>> callback) {
        db.collection(FirestoreCollections.PAYMENTS)
                .get()
                .addOnSuccessListener(query -> {
                    List<Payment> list = new ArrayList<>();
                    for (DocumentSnapshot doc : query.getDocuments()) {
                        Payment p = doc.toObject(Payment.class);
                        if (p != null) {
                            if (TextUtils.isEmpty(p.paymentId)) {
                                p.paymentId = doc.getId();
                            }
                            list.add(p);
                        }
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(callback::onError);
    }
}