package com.lostgifts.server.repository;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.QuerySnapshot;
import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.GiftItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

/**
 * Firestore Admin SDK backed {@link ItemRepository}.
 */
public class FirestoreItemRepository implements ItemRepository {

    private final Firestore firestore;
    private final String collectionName;

    public FirestoreItemRepository(Firestore firestore, AppProperties properties) {
        this.firestore = firestore;
        this.collectionName = properties.getFirebase().getItemsCollection();
    }

    @Override
    public List<GiftItem> findAllOrderByCreatedAtDesc() {
        return findPageOrderByCreatedAtDesc(0, 200);
    }

    @Override
    public List<GiftItem> findPageOrderByCreatedAtDesc(int offset, int limit) {
        try {
            QuerySnapshot snapshot = itemsCollection()
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .offset(Math.max(0, offset))
                    .limit(Math.max(1, limit))
                    .get()
                    .get();
            List<GiftItem> items = new ArrayList<>();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                GiftItem item = mapDocument(doc);
                if (item != null) {
                    items.add(item);
                }
            }
            return items;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while querying items from Firestore", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error querying items from Firestore", ex.getCause());
        }
    }

    @Override
    public List<GiftItem> findByUploadedByOrderByCreatedAtDesc(String username) {
        try {
            QuerySnapshot snapshot = itemsCollection()
                    .whereEqualTo("uploadedBy", username)
                    .get()
                    .get();
            List<GiftItem> list = new ArrayList<>();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                GiftItem item = mapDocument(doc);
                if (item != null) {
                    list.add(item);
                }
            }
            list.sort(Comparator.comparing(
                    GiftItem::getCreatedAt,
                    Comparator.nullsLast(Comparator.reverseOrder())
            ));
            return list;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while querying user items from Firestore", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error querying user items from Firestore", ex.getCause());
        }
    }

    @Override
    public Optional<GiftItem> findByItemId(Long itemId) {
        try {
            QuerySnapshot snapshot = itemsCollection()
                    .whereEqualTo("itemId", itemId)
                    .limit(1)
                    .get()
                    .get();
            if (snapshot.isEmpty()) {
                return Optional.empty();
            }
            return Optional.ofNullable(mapDocument(snapshot.getDocuments().get(0)));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while querying item by itemId from Firestore", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error querying item by itemId from Firestore", ex.getCause());
        }
    }

    @Override
    public Optional<Long> findMaxItemId() {
        try {
            QuerySnapshot snapshot = itemsCollection()
                    .orderBy("itemId", Query.Direction.DESCENDING)
                    .limit(1)
                    .get()
                    .get();
            if (snapshot.isEmpty()) {
                return Optional.empty();
            }
            GiftItem item = mapDocument(snapshot.getDocuments().get(0));
            return Optional.ofNullable(item != null ? item.getItemId() : null);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while querying max itemId from Firestore", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error querying max itemId from Firestore", ex.getCause());
        }
    }

    @Override
    public GiftItem save(GiftItem item) {
        try {
            Map<String, Object> docData = new HashMap<>();
            docData.put("itemId", item.getItemId());
            docData.put("title", item.getTitle());
            docData.put("description", item.getDescription());
            docData.put("itemType", item.getItemType());
            docData.put("category", item.getCategory());
            docData.put("address", item.getAddress());
            docData.put("location", item.getLocation());
            docData.put("photos", item.getPhotos());
            docData.put("uploadedBy", item.getUploadedBy());
            docData.put("contactEmail", item.getContactEmail());
            docData.put("createdAt", item.getCreatedAt());

            DocumentReference docRef = itemsCollection().document();
            docRef.set(docData).get();
            item.setId(docRef.getId());
            return item;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while saving item to Firestore", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error saving item to Firestore", ex.getCause());
        }
    }

    @Override
    public GiftItem update(GiftItem item) {
        try {
            Map<String, Object> updates = new HashMap<>();
            updates.put("title", item.getTitle());
            updates.put("description", item.getDescription());
            updates.put("itemType", item.getItemType());
            updates.put("category", item.getCategory());
            updates.put("address", item.getAddress());
            updates.put("location", item.getLocation());
            updates.put("photos", item.getPhotos());
            itemsCollection().document(item.getId()).update(updates).get();
            return item;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while updating item in Firestore", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error updating item in Firestore", ex.getCause());
        }
    }

    @Override
    public void delete(GiftItem item) {
        try {
            itemsCollection().document(item.getId()).delete().get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while deleting item from Firestore", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error deleting item from Firestore", ex.getCause());
        }
    }

    @Override
    public void updateUploadedBy(String oldUsername, String newUsername) {
        for (GiftItem item : findByUploadedByOrderByCreatedAtDesc(oldUsername)) {
            try {
                itemsCollection().document(item.getId()).update("uploadedBy", newUsername).get();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while updating item owner", ex);
            } catch (ExecutionException ex) {
                throw new IllegalStateException("Error updating item owner", ex.getCause());
            }
        }
    }

    private CollectionReference itemsCollection() {
        return firestore.collection(collectionName);
    }

    private GiftItem mapDocument(DocumentSnapshot doc) {
        GiftItem item = doc.toObject(GiftItem.class);
        if (item != null) {
            item.setId(doc.getId());
        }
        return item;
    }
}
