package com.example.btlptudd_nhm11.core.firebase;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.btlptudd_nhm11.core.constants.FirestoreCollections;
import com.example.btlptudd_nhm11.core.models.Contract;
import com.example.btlptudd_nhm11.core.models.RentalHistory;
import com.example.btlptudd_nhm11.core.models.Tenant;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TenantContractFirestoreRepository {

    public static final String COLLECTION_RENTAL_HISTORIES = "rental_histories";

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_TERMINATED = "TERMINATED";
    public static final String STATUS_INACTIVE = "INACTIVE";

    public static final String ROOM_VACANT = "VACANT";
    public static final String ROOM_OCCUPIED = "OCCUPIED";

    private final FirebaseFirestore db;

    public TenantContractFirestoreRepository() {
        this.db = FirebaseHelper.getFirestore();
    }

    public void createContractAndActivateRoom(@NonNull Tenant tenant,
                                              @NonNull Contract contract,
                                              @Nullable String roomName,
                                              @Nullable String buildingName,
                                              @NonNull BillingFirestoreRepository.DataCallback<Contract> callback) {
        if (TextUtils.isEmpty(contract.roomId)) {
            callback.onError(new IllegalArgumentException("roomId không được rỗng"));
            return;
        }

        Timestamp now = Timestamp.now();
        if (TextUtils.isEmpty(tenant.tenantId)) {
            tenant.tenantId = "TNT_" + System.currentTimeMillis();
        }
        if (TextUtils.isEmpty(contract.contractId)) {
            contract.contractId = "CTR_" + System.currentTimeMillis();
        }

        tenant.status = STATUS_ACTIVE;
        tenant.createdAt = tenant.createdAt != null ? tenant.createdAt : now;
        tenant.updatedAt = now;

        contract.tenantId = tenant.tenantId;
        contract.status = STATUS_ACTIVE;
        contract.createdAt = contract.createdAt != null ? contract.createdAt : now;

        RentalHistory history = new RentalHistory();
        history.historyId = "HIS_" + contract.contractId;
        history.tenantId = tenant.tenantId;
        history.tenantName = tenant.fullName;
        history.contractId = contract.contractId;
        history.roomId = contract.roomId;
        history.roomName = roomName;
        history.buildingId = contract.buildingId;
        history.buildingName = buildingName;
        history.checkInDate = contract.startDate != null ? contract.startDate : now;
        history.checkOutDate = contract.endDate;
        history.monthlyRent = contract.roomPrice;
        history.status = STATUS_ACTIVE;
        history.createdAt = now;

        WriteBatch batch = db.batch();
        batch.set(db.collection(FirestoreCollections.TENANTS).document(tenant.tenantId), tenant);
        batch.set(db.collection(FirestoreCollections.CONTRACTS).document(contract.contractId), contract);
        batch.set(db.collection(COLLECTION_RENTAL_HISTORIES).document(history.historyId), history);

        Map<String, Object> roomUpdates = new HashMap<>();
        roomUpdates.put("status", ROOM_OCCUPIED);
        roomUpdates.put("currentContractId", contract.contractId);
        roomUpdates.put("updatedAt", now);
        batch.update(db.collection(FirestoreCollections.ROOMS).document(contract.roomId), roomUpdates);

        batch.commit()
                .addOnSuccessListener(unused -> callback.onSuccess(contract))
                .addOnFailureListener(callback::onError);
    }

    public void terminateContractAndVacateRoom(@NonNull String contractId,
                                               @NonNull String roomId,
                                               @Nullable String tenantId,
                                               @Nullable String reason,
                                               @NonNull BillingFirestoreRepository.DataCallback<Boolean> callback) {
        if (TextUtils.isEmpty(contractId)) {
            callback.onError(new IllegalArgumentException("contractId không được rỗng"));
            return;
        }
        if (TextUtils.isEmpty(roomId)) {
            callback.onError(new IllegalArgumentException("roomId không được rỗng"));
            return;
        }

        Timestamp now = Timestamp.now();
        WriteBatch batch = db.batch();

        Map<String, Object> contractUpdates = new HashMap<>();
        contractUpdates.put("status", STATUS_TERMINATED);
        contractUpdates.put("actualEndDate", now);
        contractUpdates.put("terminationReason", reason);
        batch.update(db.collection(FirestoreCollections.CONTRACTS).document(contractId), contractUpdates);

        Map<String, Object> roomUpdates = new HashMap<>();
        roomUpdates.put("status", ROOM_VACANT);
        roomUpdates.put("currentContractId", null);
        roomUpdates.put("updatedAt", now);
        batch.update(db.collection(FirestoreCollections.ROOMS).document(roomId), roomUpdates);

        if (!TextUtils.isEmpty(tenantId)) {
            Map<String, Object> tenantUpdates = new HashMap<>();
            tenantUpdates.put("status", STATUS_INACTIVE);
            tenantUpdates.put("updatedAt", now);
            batch.update(db.collection(FirestoreCollections.TENANTS).document(tenantId), tenantUpdates);
        }

        String historyId = "HIS_" + contractId;
        Map<String, Object> historyUpdates = new HashMap<>();
        historyUpdates.put("status", STATUS_TERMINATED);
        historyUpdates.put("checkOutDate", now);
        historyUpdates.put("updatedAt", now);
        batch.update(db.collection(COLLECTION_RENTAL_HISTORIES).document(historyId), historyUpdates);

        batch.commit()
                .addOnSuccessListener(unused -> callback.onSuccess(true))
                .addOnFailureListener(callback::onError);
    }

    public void fetchTenants(@Nullable String statusFilter,
                             @NonNull BillingFirestoreRepository.DataCallback<List<Tenant>> callback) {
        db.collection(FirestoreCollections.TENANTS)
                .get()
                .addOnSuccessListener(query -> {
                    List<Tenant> list = new ArrayList<>();
                    for (DocumentSnapshot doc : query.getDocuments()) {
                        Tenant t = doc.toObject(Tenant.class);
                        if (t == null) continue;
                        if (TextUtils.isEmpty(t.tenantId)) {
                            t.tenantId = doc.getId();
                        }
                        if (TextUtils.isEmpty(statusFilter) || statusFilter.equalsIgnoreCase(t.status)) {
                            list.add(t);
                        }
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(callback::onError);
    }

    public void fetchContractsByRoom(@NonNull String roomId,
                                     @NonNull BillingFirestoreRepository.DataCallback<List<Contract>> callback) {
        db.collection(FirestoreCollections.CONTRACTS)
                .whereEqualTo("roomId", roomId)
                .get()
                .addOnSuccessListener(query -> {
                    List<Contract> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : query) {
                        Contract c = doc.toObject(Contract.class);
                        if (TextUtils.isEmpty(c.contractId)) {
                            c.contractId = doc.getId();
                        }
                        list.add(c);
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(callback::onError);
    }

    public void fetchContractsByTenant(@NonNull String tenantId,
                                       @NonNull BillingFirestoreRepository.DataCallback<List<Contract>> callback) {
        db.collection(FirestoreCollections.CONTRACTS)
                .whereEqualTo("tenantId", tenantId)
                .get()
                .addOnSuccessListener(query -> {
                    List<Contract> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : query) {
                        Contract c = doc.toObject(Contract.class);
                        if (TextUtils.isEmpty(c.contractId)) {
                            c.contractId = doc.getId();
                        }
                        list.add(c);
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(callback::onError);
    }

    public void fetchRentalHistoryByTenant(@NonNull String tenantId,
                                           @NonNull BillingFirestoreRepository.DataCallback<List<RentalHistory>> callback) {
        db.collection(COLLECTION_RENTAL_HISTORIES)
                .whereEqualTo("tenantId", tenantId)
                .get()
                .addOnSuccessListener(query -> {
                    List<RentalHistory> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : query) {
                        RentalHistory h = doc.toObject(RentalHistory.class);
                        if (TextUtils.isEmpty(h.historyId)) {
                            h.historyId = doc.getId();
                        }
                        list.add(h);
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(callback::onError);
    }

    public void fetchRentalHistoryByRoom(@NonNull String roomId,
                                         @NonNull BillingFirestoreRepository.DataCallback<List<RentalHistory>> callback) {
        db.collection(COLLECTION_RENTAL_HISTORIES)
                .whereEqualTo("roomId", roomId)
                .get()
                .addOnSuccessListener(query -> {
                    List<RentalHistory> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : query) {
                        RentalHistory h = doc.toObject(RentalHistory.class);
                        if (TextUtils.isEmpty(h.historyId)) {
                            h.historyId = doc.getId();
                        }
                        list.add(h);
                    }
                    callback.onSuccess(list);
                })
                .addOnFailureListener(callback::onError);
    }
}