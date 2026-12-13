package com.lostgifts.server.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.User;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Firestore-backed {@link UserRepository} using the Firestore v1 REST API with {@code FIREBASE_API_KEY}.
 */
public class RestFirestoreUserRepository implements UserRepository {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String projectId;
    private final String apiKey;
    private final String collectionName;

    public RestFirestoreUserRepository(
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
        this.collectionName = fb.getUsersCollection();
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return findFirstByField("username", username);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return findFirstByField("email", email);
    }

    @Override
    public Optional<Long> findMaxUserId() {
        Map<String, Object> query = Map.of(
                "structuredQuery", Map.of(
                        "from", List.of(Map.of("collectionId", collectionName)),
                        "orderBy", List.of(Map.of(
                                "field", Map.of("fieldPath", "userId"),
                                "direction", "DESCENDING"
                        )),
                        "limit", 1
                )
        );
        return executeRunQuery(query).map(User::getUserId);
    }

    @Override
    public void save(User user) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("userId", integerValue(user.getUserId()));
        fields.put("username", stringValue(user.getUsername()));
        fields.put("email", stringValue(user.getEmail()));
        fields.put("password", stringValue(user.getPassword()));
        fields.put("fullName", stringValue(user.getFullName()));
        fields.put("profilePicture", stringValue(user.getProfilePicture()));
        fields.put("createdAt", integerValue(user.getCreatedAt()));

        restClient.post()
                .uri("/projects/{projectId}/databases/(default)/documents/{collection}?key={apiKey}",
                        projectId, collectionName, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fields", fields))
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void updateUsername(String oldUsername, User user) {
        patchSingleStringField(user.getId(), "username", user.getUsername());
    }

    @Override
    public void updatePassword(User user) {
        patchSingleStringField(user.getId(), "password", user.getPassword());
    }

    @Override
    public void updateProfilePicture(User user) {
        patchSingleStringField(user.getId(), "profilePicture", user.getProfilePicture());
    }

    private void patchSingleStringField(String docId, String field, String value) {
        restClient.patch()
                .uri("/projects/{projectId}/databases/(default)/documents/{collection}/{docId}"
                                + "?key={apiKey}&updateMask.fieldPaths={field}",
                        projectId, collectionName, docId, apiKey, field)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fields", Map.of(field, stringValue(value))))
                .retrieve()
                .toBodilessEntity();
    }

    private Optional<User> findFirstByField(String field, String value) {
        Map<String, Object> query = Map.of(
                "structuredQuery", Map.of(
                        "from", List.of(Map.of("collectionId", collectionName)),
                        "where", Map.of(
                                "fieldFilter", Map.of(
                                        "field", Map.of("fieldPath", field),
                                        "op", "EQUAL",
                                        "value", stringValue(value)
                                )
                        ),
                        "limit", 1
                )
        );
        return executeRunQuery(query);
    }

    private Optional<User> executeRunQuery(Map<String, Object> queryBody) {
        String responseJson = restClient.post()
                .uri("/projects/{projectId}/databases/(default)/documents:runQuery?key={apiKey}",
                        projectId, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(queryBody)
                .retrieve()
                .body(String.class);

        if (responseJson == null || responseJson.isBlank()) {
            return Optional.empty();
        }

        try {
            JsonNode root = objectMapper.readTree(responseJson);
            if (!root.isArray()) {
                return Optional.empty();
            }
            for (JsonNode entry : root) {
                JsonNode doc = entry.get("document");
                if (doc != null && !doc.isNull()) {
                    return Optional.of(mapDocument(doc));
                }
            }
            return Optional.empty();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse Firestore REST query response", ex);
        }
    }

    private User mapDocument(JsonNode doc) {
        User user = new User();
        String fullName = doc.path("name").asText("");
        if (!fullName.isEmpty()) {
            int lastSlash = fullName.lastIndexOf('/');
            user.setId(lastSlash >= 0 ? fullName.substring(lastSlash + 1) : fullName);
        }
        JsonNode fields = doc.path("fields");
        user.setUserId(readLongField(fields.get("userId")));
        user.setUsername(readStringField(fields.get("username")));
        user.setEmail(readStringField(fields.get("email")));
        user.setPassword(readStringField(fields.get("password")));
        user.setFullName(readStringField(fields.get("fullName")));
        user.setProfilePicture(readStringField(fields.get("profilePicture")));
        user.setCreatedAt(readLongField(fields.get("createdAt")));
        return user;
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
        JsonNode strNode = fieldNode.get("stringValue");
        if (strNode != null && !strNode.isNull()) {
            try {
                return Long.parseLong(strNode.asText().trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
