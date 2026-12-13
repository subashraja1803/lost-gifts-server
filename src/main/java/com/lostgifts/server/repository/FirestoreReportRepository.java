package com.lostgifts.server.repository;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QuerySnapshot;
import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.ItemReport;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Firestore Admin SDK backed {@link ReportRepository}.
 */
public class FirestoreReportRepository implements ReportRepository {

    private final Firestore firestore;
    private final String collectionName;

    public FirestoreReportRepository(Firestore firestore, AppProperties properties) {
        this.firestore = firestore;
        this.collectionName = properties.getFirebase().getReportsCollection();
    }

    @Override
    public ItemReport save(ItemReport report) {
        try {
            Map<String, Object> docData = new HashMap<>();
            docData.put("itemId", report.getItemId());
            docData.put("itemTitle", report.getItemTitle());
            docData.put("ownerUsername", report.getOwnerUsername());
            docData.put("reportedBy", report.getReportedBy());
            docData.put("reason", report.getReason());
            docData.put("details", report.getDetails());
            docData.put("createdAt", report.getCreatedAt());

            DocumentReference docRef = reportsRef().document();
            docRef.set(docData).get();
            report.setId(docRef.getId());
            return report;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted saving report", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error saving report", ex.getCause());
        }
    }

    @Override
    public List<ItemReport> findByItemId(Long itemId) {
        try {
            QuerySnapshot snapshot = reportsRef()
                    .whereEqualTo("itemId", itemId)
                    .get()
                    .get();
            List<ItemReport> list = new ArrayList<>();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                ItemReport r = doc.toObject(ItemReport.class);
                if (r != null) {
                    r.setId(doc.getId());
                    list.add(r);
                }
            }
            return list;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted querying reports", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error querying reports", ex.getCause());
        }
    }

    private CollectionReference reportsRef() {
        return firestore.collection(collectionName);
    }
}
