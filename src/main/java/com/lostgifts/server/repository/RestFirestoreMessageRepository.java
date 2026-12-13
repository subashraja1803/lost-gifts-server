package com.lostgifts.server.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.ItemMessage;
import com.lostgifts.server.model.ItemRequest;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Firestore v1 REST API backed {@link MessageRepository} using {@code FIREBASE_API_KEY}.
 */
public class RestFirestoreMessageRepository implements MessageRepository {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String projectId;
    private final String apiKey;
    private final String requestsCollection;
    private final String messagesCollection;

    public RestFirestoreMessageRepository(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            AppProperties properties
    ) {
        AppProperties.Firebase fb = properties.getFirebase();
        this.restClient = restClientBuilder
                .baseUrl(fb.getRestBaseUrl().replaceAll("/+$", ""))
                .build();
        this.objectMapper = objectMapper;
        this.projectId = fb.getProjectId();
        this.apiKey = fb.getApiKey();
        this.requestsCollection = fb.getRequestsCollection();
        this.messagesCollection = fb.getMessagesCollection();
    }

    @Override
    public Optional<ItemRequest> findRequestByConversationId(String conversationId) {
        List<ItemRequest> results = queryRequestsByField("conversationId", conversationId, 1);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    @Override
    public List<ItemRequest> findRequestsForUser(String username) {
        Map<String, ItemRequest> merged = new LinkedHashMap<>();
        for (ItemRequest req : queryRequestsByField("ownerUsername", username, 100)) {
            merged.put(req.getConversationId(), req);
        }
        for (ItemRequest req : queryRequestsByField("requesterUsername", username, 100)) {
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
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("conversationId", stringValue(request.getConversationId()));
        fields.put("itemId", integerValue(request.getItemId()));
        fields.put("itemTitle", stringValue(request.getItemTitle()));
        fields.put("itemType", stringValue(request.getItemType()));
        fields.put("itemPhoto", stringValue(request.getItemPhoto()));
        fields.put("ownerUsername", stringValue(request.getOwnerUsername()));
        fields.put("requesterUsername", stringValue(request.getRequesterUsername()));
        fields.put("status", stringValue(request.getStatus()));
        fields.put("lastMessage", stringValue(request.getLastMessage()));
        fields.put("createdAt", integerValue(request.getCreatedAt()));
        fields.put("updatedAt", integerValue(request.getUpdatedAt()));

        String responseJson = restClient.post()
                .uri("/projects/{projectId}/databases/(default)/documents/{collection}?key={apiKey}",
                        projectId, requestsCollection, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fields", fields))
                .retrieve()
                .body(String.class);

        extractDocId(responseJson).ifPresent(request::setId);
        return request;
    }

    @Override
    public ItemRequest updateRequest(ItemRequest request) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("status", stringValue(request.getStatus()));
        fields.put("lastMessage", stringValue(request.getLastMessage()));
        fields.put("updatedAt", integerValue(request.getUpdatedAt()));

        restClient.patch()
                .uri("/projects/{projectId}/databases/(default)/documents/{collection}/{docId}"
                                + "?key={apiKey}&updateMask.fieldPaths=status"
                                + "&updateMask.fieldPaths=lastMessage&updateMask.fieldPaths=updatedAt",
                        projectId, requestsCollection, request.getId(), apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fields", fields))
                .retrieve()
                .toBodilessEntity();
        return request;
    }

    @Override
    public List<ItemMessage> findMessagesByConversationId(String conversationId) {
        Map<String, Object> query = Map.of(
                "structuredQuery", Map.of(
                        "from", List.of(Map.of("collectionId", messagesCollection)),
                        "where", Map.of(
                                "fieldFilter", Map.of(
                                        "field", Map.of("fieldPath", "conversationId"),
                                        "op", "EQUAL",
                                        "value", stringValue(conversationId)
                                )
                        ),
                        "limit", 200
                )
        );
        List<ItemMessage> messages = new ArrayList<>();
        for (JsonNode doc : executeRunQuery(query)) {
            messages.add(mapMessage(doc));
        }
        messages.sort(Comparator.comparing(
                ItemMessage::getCreatedAt,
                Comparator.nullsLast(Comparator.naturalOrder())
        ));
        return messages;
    }

    @Override
    public ItemMessage saveMessage(ItemMessage message) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("conversationId", stringValue(message.getConversationId()));
        fields.put("senderUsername", stringValue(message.getSenderUsername()));
        fields.put("text", stringValue(message.getText()));
        fields.put("createdAt", integerValue(message.getCreatedAt()));

        String responseJson = restClient.post()
                .uri("/projects/{projectId}/databases/(default)/documents/{collection}?key={apiKey}",
                        projectId, messagesCollection, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fields", fields))
                .retrieve()
                .body(String.class);

        extractDocId(responseJson).ifPresent(message::setId);
        return message;
    }

    @Override
    public void renameParticipant(String oldUsername, String newUsername) {
        for (ItemRequest req : queryRequestsByField("ownerUsername", oldUsername, 200)) {
            patchSingleField(requestsCollection, req.getId(), "ownerUsername", newUsername);
        }
        for (ItemRequest req : queryRequestsByField("requesterUsername", oldUsername, 200)) {
            patchSingleField(requestsCollection, req.getId(), "requesterUsername", newUsername);
        }
        Map<String, Object> msgQuery = Map.of(
                "structuredQuery", Map.of(
                        "from", List.of(Map.of("collectionId", messagesCollection)),
                        "where", Map.of(
                                "fieldFilter", Map.of(
                                        "field", Map.of("fieldPath", "senderUsername"),
                                        "op", "EQUAL",
                                        "value", stringValue(oldUsername)
                                )
                        ),
                        "limit", 500
                )
        );
        for (JsonNode doc : executeRunQuery(msgQuery)) {
            String docId = extractNameId(doc);
            if (docId != null) {
                patchSingleField(messagesCollection, docId, "senderUsername", newUsername);
            }
        }
    }

    private void patchSingleField(String collection, String docId, String field, String value) {
        restClient.patch()
                .uri("/projects/{projectId}/databases/(default)/documents/{collection}/{docId}"
                                + "?key={apiKey}&updateMask.fieldPaths={field}",
                        projectId, collection, docId, apiKey, field)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fields", Map.of(field, stringValue(value))))
                .retrieve()
                .toBodilessEntity();
    }

    private List<ItemRequest> queryRequestsByField(String field, String value, int limit) {
        Map<String, Object> query = Map.of(
                "structuredQuery", Map.of(
                        "from", List.of(Map.of("collectionId", requestsCollection)),
                        "where", Map.of(
                                "fieldFilter", Map.of(
                                        "field", Map.of("fieldPath", field),
                                        "op", "EQUAL",
                                        "value", stringValue(value)
                                )
                        ),
                        "limit", limit
                )
        );
        List<ItemRequest> requests = new ArrayList<>();
        for (JsonNode doc : executeRunQuery(query)) {
            requests.add(mapRequest(doc));
        }
        return requests;
    }

    private List<JsonNode> executeRunQuery(Map<String, Object> queryBody) {
        String responseJson = restClient.post()
                .uri("/projects/{projectId}/databases/(default)/documents:runQuery?key={apiKey}",
                        projectId, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(queryBody)
                .retrieve()
                .body(String.class);

        List<JsonNode> docs = new ArrayList<>();
        if (responseJson == null || responseJson.isBlank()) {
            return docs;
        }
        try {
            JsonNode root = objectMapper.readTree(responseJson);
            if (!root.isArray()) {
                return docs;
            }
            for (JsonNode entry : root) {
                JsonNode doc = entry.get("document");
                if (doc != null && !doc.isNull()) {
                    docs.add(doc);
                }
            }
            return docs;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse Firestore REST message query response", ex);
        }
    }

    private Optional<String> extractDocId(String responseJson) {
        if (responseJson == null || responseJson.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode doc = objectMapper.readTree(responseJson);
            String fullName = doc.path("name").asText("");
            if (!fullName.isEmpty()) {
                int lastSlash = fullName.lastIndexOf('/');
                return Optional.of(lastSlash >= 0 ? fullName.substring(lastSlash + 1) : fullName);
            }
        } catch (Exception ignored) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private ItemRequest mapRequest(JsonNode doc) {
        ItemRequest req = new ItemRequest();
        req.setId(extractNameId(doc));
        JsonNode fields = doc.path("fields");
        req.setConversationId(readStringField(fields.get("conversationId")));
        req.setItemId(readLongField(fields.get("itemId")));
        req.setItemTitle(readStringField(fields.get("itemTitle")));
        req.setItemType(readStringField(fields.get("itemType")));
        req.setItemPhoto(readStringField(fields.get("itemPhoto")));
        req.setOwnerUsername(readStringField(fields.get("ownerUsername")));
        req.setRequesterUsername(readStringField(fields.get("requesterUsername")));
        req.setStatus(readStringField(fields.get("status")));
        req.setLastMessage(readStringField(fields.get("lastMessage")));
        req.setCreatedAt(readLongField(fields.get("createdAt")));
        req.setUpdatedAt(readLongField(fields.get("updatedAt")));
        return req;
    }

    private ItemMessage mapMessage(JsonNode doc) {
        ItemMessage msg = new ItemMessage();
        msg.setId(extractNameId(doc));
        JsonNode fields = doc.path("fields");
        msg.setConversationId(readStringField(fields.get("conversationId")));
        msg.setSenderUsername(readStringField(fields.get("senderUsername")));
        msg.setText(readStringField(fields.get("text")));
        msg.setCreatedAt(readLongField(fields.get("createdAt")));
        return msg;
    }

    private static String extractNameId(JsonNode doc) {
        String fullName = doc.path("name").asText("");
        if (fullName.isEmpty()) {
            return null;
        }
        int lastSlash = fullName.lastIndexOf('/');
        return lastSlash >= 0 ? fullName.substring(lastSlash + 1) : fullName;
    }

    private static Map<String, Object> stringValue(String val) {
        return Map.of("stringValue", val == null ? "" : val);
    }

    private static Map<String, Object> integerValue(Long val) {
        return Map.of("integerValue", String.valueOf(val == null ? 0L : val));
    }

    private static String readStringField(JsonNode fieldNode) {
        if (fieldNode == null || fieldNode.isMissingNode() || fieldNode.isNull()) {
            return null;
        }
        JsonNode strNode = fieldNode.get("stringValue");
        return strNode != null && !strNode.isNull() ? strNode.asText() : null;
    }

    private static Long readLongField(JsonNode fieldNode) {
        if (fieldNode == null || fieldNode.isMissingNode() || fieldNode.isNull()) {
            return null;
        }
        JsonNode intNode = fieldNode.get("integerValue");
        if (intNode != null && !intNode.isNull()) {
            return Long.parseLong(intNode.asText());
        }
        JsonNode doubleNode = fieldNode.get("doubleValue");
        if (doubleNode != null && !doubleNode.isNull()) {
            return doubleNode.asLong();
        }
        return null;
    }
}
