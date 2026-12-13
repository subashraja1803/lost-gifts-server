package com.lostgifts.server.repository;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QuerySnapshot;
import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.ItemMessage;
import com.lostgifts.server.model.ItemRequest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

/**
 * Firestore Admin SDK backed {@link MessageRepository}.
 */
public class FirestoreMessageRepository implements MessageRepository {

    private final Firestore firestore;
    private final String requestsCollection;
    private final String messagesCollection;

    public FirestoreMessageRepository(Firestore firestore, AppProperties properties) {
        this.firestore = firestore;
        this.requestsCollection = properties.getFirebase().getRequestsCollection();
        this.messagesCollection = properties.getFirebase().getMessagesCollection();
    }

    @Override
    public Optional<ItemRequest> findRequestByConversationId(String conversationId) {
        try {
            QuerySnapshot snapshot = requestsRef()
                    .whereEqualTo("conversationId", conversationId)
                    .limit(1)
                    .get()
                    .get();
            if (snapshot.isEmpty()) {
                return Optional.empty();
            }
            return Optional.ofNullable(mapRequest(snapshot.getDocuments().get(0)));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted querying request", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error querying request", ex.getCause());
        }
    }

    @Override
    public List<ItemRequest> findRequestsForUser(String username) {
        Map<String, ItemRequest> merged = new LinkedHashMap<>();
        for (ItemRequest req : queryRequestsByField("ownerUsername", username)) {
            merged.put(req.getConversationId(), req);
        }
        for (ItemRequest req : queryRequestsByField("requesterUsername", username)) {
            merged.put(req.getConversationId(), req);
        }
        return merged.values().stream()
                .sorted(Comparator.comparing(
                        ItemRequest::getUpdatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .toList();
    }

    @Override
    public ItemRequest saveRequest(ItemRequest request) {
        try {
            Map<String, Object> docData = new HashMap<>();
            docData.put("conversationId", request.getConversationId());
            docData.put("itemId", request.getItemId());
            docData.put("itemTitle", request.getItemTitle());
            docData.put("itemType", request.getItemType());
            docData.put("itemPhoto", request.getItemPhoto());
            docData.put("ownerUsername", request.getOwnerUsername());
            docData.put("requesterUsername", request.getRequesterUsername());
            docData.put("status", request.getStatus());
            docData.put("lastMessage", request.getLastMessage());
            docData.put("createdAt", request.getCreatedAt());
            docData.put("updatedAt", request.getUpdatedAt());

            DocumentReference docRef = requestsRef().document();
            docRef.set(docData).get();
            request.setId(docRef.getId());
            return request;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted saving request", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error saving request", ex.getCause());
        }
    }

    @Override
    public ItemRequest updateRequest(ItemRequest request) {
        try {
            Map<String, Object> updates = new HashMap<>();
            updates.put("status", request.getStatus());
            updates.put("lastMessage", request.getLastMessage());
            updates.put("updatedAt", request.getUpdatedAt());
            requestsRef().document(request.getId()).update(updates).get();
            return request;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted updating request", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error updating request", ex.getCause());
        }
    }

    @Override
    public List<ItemMessage> findMessagesByConversationId(String conversationId) {
        try {
            QuerySnapshot snapshot = messagesRef()
                    .whereEqualTo("conversationId", conversationId)
                    .get()
                    .get();
            List<ItemMessage> list = new ArrayList<>();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                ItemMessage msg = doc.toObject(ItemMessage.class);
                if (msg != null) {
                    msg.setId(doc.getId());
                    list.add(msg);
                }
            }
            list.sort(Comparator.comparing(
                    ItemMessage::getCreatedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())
            ));
            return list;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted querying messages", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error querying messages", ex.getCause());
        }
    }

    @Override
    public ItemMessage saveMessage(ItemMessage message) {
        try {
            Map<String, Object> docData = new HashMap<>();
            docData.put("conversationId", message.getConversationId());
            docData.put("senderUsername", message.getSenderUsername());
            docData.put("text", message.getText());
            docData.put("createdAt", message.getCreatedAt());

            DocumentReference docRef = messagesRef().document();
            docRef.set(docData).get();
            message.setId(docRef.getId());
            return message;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted saving message", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error saving message", ex.getCause());
        }
    }

    @Override
    public void renameParticipant(String oldUsername, String newUsername) {
        for (ItemRequest req : queryRequestsByField("ownerUsername", oldUsername)) {
            updateRequestField(req.getId(), "ownerUsername", newUsername);
        }
        for (ItemRequest req : queryRequestsByField("requesterUsername", oldUsername)) {
            updateRequestField(req.getId(), "requesterUsername", newUsername);
        }
        try {
            QuerySnapshot msgSnap = messagesRef()
                    .whereEqualTo("senderUsername", oldUsername)
                    .get()
                    .get();
            for (DocumentSnapshot doc : msgSnap.getDocuments()) {
                messagesRef().document(doc.getId()).update("senderUsername", newUsername).get();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted updating message sender", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error updating message sender", ex.getCause());
        }
    }

    private void updateRequestField(String docId, String field, String value) {
        try {
            requestsRef().document(docId).update(field, value).get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted updating request " + field, ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error updating request " + field, ex.getCause());
        }
    }

    private List<ItemRequest> queryRequestsByField(String field, String value) {
        try {
            QuerySnapshot snapshot = requestsRef()
                    .whereEqualTo(field, value)
                    .get()
                    .get();
            List<ItemRequest> list = new ArrayList<>();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                ItemRequest req = mapRequest(doc);
                if (req != null) {
                    list.add(req);
                }
            }
            return list;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted querying requests", ex);
        } catch (ExecutionException ex) {
            throw new IllegalStateException("Error querying requests", ex.getCause());
        }
    }

    private ItemRequest mapRequest(DocumentSnapshot doc) {
        ItemRequest req = doc.toObject(ItemRequest.class);
        if (req != null) {
            req.setId(doc.getId());
        }
        return req;
    }

    private CollectionReference requestsRef() {
        return firestore.collection(requestsCollection);
    }

    private CollectionReference messagesRef() {
        return firestore.collection(messagesCollection);
    }
}
