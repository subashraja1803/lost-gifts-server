package com.lostgifts.server.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.GiftItem;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Firestore v1 REST API backed {@link ItemRepository} using {@code FIREBASE_API_KEY}.
 */
public class RestFirestoreItemRepository implements ItemRepository {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String projectId;
    private final String apiKey;
    private final String collectionName;

    public RestFirestoreItemRepository(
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
        this.collectionName = fb.getItemsCollection();
    }

    @Override
    public List<GiftItem> findAllOrderByCreatedAtDesc() {
        return findPageOrderByCreatedAtDesc(0, 200);
    }

    @Override
    public List<GiftItem> findPageOrderByCreatedAtDesc(int offset, int limit) {
        Map<String, Object> structuredQuery = new LinkedHashMap<>();
        structuredQuery.put("from", List.of(Map.of("collectionId", collectionName)));
        structuredQuery.put("orderBy", List.of(Map.of(
                "field", Map.of("fieldPath", "createdAt"),
                "direction", "DESCENDING"
        )));
        if (offset > 0) {
            structuredQuery.put("offset", offset);
        }
        structuredQuery.put("limit", Math.max(1, limit));
        return executeRunQuery(Map.of("structuredQuery", structuredQuery));
    }

    @Override
    public List<GiftItem> findByUploadedByOrderByCreatedAtDesc(String username) {
        Map<String, Object> query = Map.of(
                "structuredQuery", Map.of(
                        "from", List.of(Map.of("collectionId", collectionName)),
                        "where", Map.of(
                                "fieldFilter", Map.of(
                                        "field", Map.of("fieldPath", "uploadedBy"),
                                        "op", "EQUAL",
                                        "value", stringValue(username)
                                )
                        ),
                        "limit", 200
                )
        );
        List<GiftItem> items = new ArrayList<>(executeRunQuery(query));
        items.sort(Comparator.comparing(
                GiftItem::getCreatedAt,
                Comparator.nullsLast(Comparator.reverseOrder())
        ));
        return items;
    }

    @Override
    public Optional<GiftItem> findByItemId(Long itemId) {
        Map<String, Object> query = Map.of(
                "structuredQuery", Map.of(
                        "from", List.of(Map.of("collectionId", collectionName)),
                        "where", Map.of(
                                "fieldFilter", Map.of(
                                        "field", Map.of("fieldPath", "itemId"),
                                        "op", "EQUAL",
                                        "value", integerValue(itemId)
                                )
                        ),
                        "limit", 1
                )
        );
        List<GiftItem> results = executeRunQuery(query);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    @Override
    public Optional<Long> findMaxItemId() {
        Map<String, Object> query = Map.of(
                "structuredQuery", Map.of(
                        "from", List.of(Map.of("collectionId", collectionName)),
                        "orderBy", List.of(Map.of(
                                "field", Map.of("fieldPath", "itemId"),
                                "direction", "DESCENDING"
                        )),
                        "limit", 1
                )
        );
        List<GiftItem> results = executeRunQuery(query);
        if (results.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(results.get(0).getItemId());
    }

    @Override
    public GiftItem save(GiftItem item) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("itemId", integerValue(item.getItemId()));
        fields.put("title", stringValue(item.getTitle()));
        fields.put("description", stringValue(item.getDescription()));
        fields.put("itemType", stringValue(item.getItemType()));
        fields.put("category", stringValue(item.getCategory()));
        fields.put("address", stringValue(item.getAddress()));
        fields.put("location", stringValue(item.getLocation()));
        fields.put("photos", stringArrayValue(item.getPhotos()));
        fields.put("uploadedBy", stringValue(item.getUploadedBy()));
        fields.put("contactEmail", stringValue(item.getContactEmail()));
        fields.put("createdAt", integerValue(item.getCreatedAt()));

        String responseJson = restClient.post()
                .uri("/projects/{projectId}/databases/(default)/documents/{collection}?key={apiKey}",
                        projectId, collectionName, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fields", fields))
                .retrieve()
                .body(String.class);

        if (responseJson != null && !responseJson.isBlank()) {
            try {
                JsonNode doc = objectMapper.readTree(responseJson);
                String fullName = doc.path("name").asText("");
                if (!fullName.isEmpty()) {
                    int lastSlash = fullName.lastIndexOf('/');
                    item.setId(lastSlash >= 0 ? fullName.substring(lastSlash + 1) : fullName);
                }
            } catch (Exception ignored) {
                // Keep saved item even if document id extraction fails.
            }
        }
        return item;
    }

    @Override
    public GiftItem update(GiftItem item) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("title", stringValue(item.getTitle()));
        fields.put("description", stringValue(item.getDescription()));
        fields.put("itemType", stringValue(item.getItemType()));
        fields.put("category", stringValue(item.getCategory()));
        fields.put("address", stringValue(item.getAddress()));
        fields.put("location", stringValue(item.getLocation()));
        fields.put("photos", stringArrayValue(item.getPhotos()));

        restClient.patch()
                .uri("/projects/{projectId}/databases/(default)/documents/{collection}/{docId}"
                                + "?key={apiKey}"
                                + "&updateMask.fieldPaths=title"
                                + "&updateMask.fieldPaths=description"
                                + "&updateMask.fieldPaths=itemType"
                                + "&updateMask.fieldPaths=category"
                                + "&updateMask.fieldPaths=address"
                                + "&updateMask.fieldPaths=location"
                                + "&updateMask.fieldPaths=photos",
                        projectId, collectionName, item.getId(), apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fields", fields))
                .retrieve()
                .toBodilessEntity();
        return item;
    }

    @Override
    public void delete(GiftItem item) {
        restClient.delete()
                .uri("/projects/{projectId}/databases/(default)/documents/{collection}/{docId}?key={apiKey}",
                        projectId, collectionName, item.getId(), apiKey)
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void updateUploadedBy(String oldUsername, String newUsername) {
        for (GiftItem item : findByUploadedByOrderByCreatedAtDesc(oldUsername)) {
            restClient.patch()
                    .uri("/projects/{projectId}/databases/(default)/documents/{collection}/{docId}"
                                    + "?key={apiKey}&updateMask.fieldPaths=uploadedBy",
                            projectId, collectionName, item.getId(), apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("fields", Map.of("uploadedBy", stringValue(newUsername))))
                    .retrieve()
                    .toBodilessEntity();
        }
    }

    private List<GiftItem> executeRunQuery(Map<String, Object> queryBody) {
        String responseJson = restClient.post()
                .uri("/projects/{projectId}/databases/(default)/documents:runQuery?key={apiKey}",
                        projectId, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(queryBody)
                .retrieve()
                .body(String.class);

        List<GiftItem> items = new ArrayList<>();
        if (responseJson == null || responseJson.isBlank()) {
            return items;
        }

        try {
            JsonNode root = objectMapper.readTree(responseJson);
            if (!root.isArray()) {
                return items;
            }
            for (JsonNode entry : root) {
                JsonNode doc = entry.get("document");
                if (doc != null && !doc.isNull()) {
                    items.add(mapDocument(doc));
                }
            }
            return items;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse Firestore REST item query response", ex);
        }
    }

    private GiftItem mapDocument(JsonNode doc) {
        GiftItem item = new GiftItem();
        String fullName = doc.path("name").asText("");
        if (!fullName.isEmpty()) {
            int lastSlash = fullName.lastIndexOf('/');
            item.setId(lastSlash >= 0 ? fullName.substring(lastSlash + 1) : fullName);
        }
        JsonNode fields = doc.path("fields");
        item.setItemId(readLongField(fields.get("itemId")));
        item.setTitle(readStringField(fields.get("title")));
        item.setDescription(readStringField(fields.get("description")));
        item.setItemType(readStringField(fields.get("itemType")));
        item.setCategory(readStringField(fields.get("category")));
        item.setAddress(readStringField(fields.get("address")));
        item.setLocation(readStringField(fields.get("location")));
        item.setPhotos(readStringArrayField(fields.get("photos")));
        item.setUploadedBy(readStringField(fields.get("uploadedBy")));
        item.setContactEmail(readStringField(fields.get("contactEmail")));
        item.setCreatedAt(readLongField(fields.get("createdAt")));
        return item;
    }

    private static Map<String, Object> stringValue(String val) {
        return Map.of("stringValue", val == null ? "" : val);
    }

    private static Map<String, Object> integerValue(Long val) {
        return Map.of("integerValue", String.valueOf(val == null ? 0L : val));
    }

    private static Map<String, Object> stringArrayValue(List<String> values) {
        List<Map<String, Object>> wrapped = new ArrayList<>();
        if (values != null) {
            for (String v : values) {
                wrapped.add(stringValue(v));
            }
        }
        return Map.of("arrayValue", Map.of("values", wrapped));
    }

    private static String readStringField(JsonNode fieldNode) {
        if (fieldNode == null || fieldNode.isMissingNode() || fieldNode.isNull()) {
            return null;
        }
        JsonNode strNode = fieldNode.get("stringValue");
        return strNode != null && !strNode.isNull() ? strNode.asText() : null;
    }

    private static List<String> readStringArrayField(JsonNode fieldNode) {
        List<String> list = new ArrayList<>();
        if (fieldNode == null || fieldNode.isMissingNode() || fieldNode.isNull()) {
            return list;
        }
        JsonNode values = fieldNode.path("arrayValue").path("values");
        if (values.isArray()) {
            for (JsonNode valNode : values) {
                String val = readStringField(valNode);
                if (val != null && !val.isEmpty()) {
                    list.add(val);
                }
            }
        }
        return list;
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
