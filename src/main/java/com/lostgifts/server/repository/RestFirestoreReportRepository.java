package com.lostgifts.server.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.ItemReport;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Firestore v1 REST API backed {@link ReportRepository} using {@code FIREBASE_API_KEY}.
 */
public class RestFirestoreReportRepository implements ReportRepository {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String projectId;
    private final String apiKey;
    private final String collectionName;

    public RestFirestoreReportRepository(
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
        this.collectionName = fb.getReportsCollection();
    }

    @Override
    public ItemReport save(ItemReport report) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("itemId", integerValue(report.getItemId()));
        fields.put("itemTitle", stringValue(report.getItemTitle()));
        fields.put("ownerUsername", stringValue(report.getOwnerUsername()));
        fields.put("reportedBy", stringValue(report.getReportedBy()));
        fields.put("reason", stringValue(report.getReason()));
        fields.put("details", stringValue(report.getDetails()));
        fields.put("createdAt", integerValue(report.getCreatedAt()));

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
                    report.setId(lastSlash >= 0 ? fullName.substring(lastSlash + 1) : fullName);
                }
            } catch (Exception ignored) {
                // Keep saved report if id extraction fails.
            }
        }
        return report;
    }

    @Override
    public List<ItemReport> findByItemId(Long itemId) {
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
                        "limit", 100
                )
        );
        String responseJson = restClient.post()
                .uri("/projects/{projectId}/databases/(default)/documents:runQuery?key={apiKey}",
                        projectId, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(query)
                .retrieve()
                .body(String.class);

        List<ItemReport> reports = new ArrayList<>();
        if (responseJson == null || responseJson.isBlank()) {
            return reports;
        }
        try {
            JsonNode root = objectMapper.readTree(responseJson);
            if (!root.isArray()) {
                return reports;
            }
            for (JsonNode entry : root) {
                JsonNode doc = entry.get("document");
                if (doc != null && !doc.isNull()) {
                    reports.add(mapReport(doc));
                }
            }
            return reports;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse Firestore REST report response", ex);
        }
    }

    private ItemReport mapReport(JsonNode doc) {
        ItemReport report = new ItemReport();
        String fullName = doc.path("name").asText("");
        if (!fullName.isEmpty()) {
            int lastSlash = fullName.lastIndexOf('/');
            report.setId(lastSlash >= 0 ? fullName.substring(lastSlash + 1) : fullName);
        }
        JsonNode fields = doc.path("fields");
        JsonNode itemIdNode = fields.get("itemId").get("integerValue");
        if (itemIdNode != null && !itemIdNode.isNull()) {
            report.setItemId(Long.parseLong(itemIdNode.asText()));
        }
        report.setItemTitle(readString(fields.get("itemTitle")));
        report.setOwnerUsername(readString(fields.get("ownerUsername")));
        report.setReportedBy(readString(fields.get("reportedBy")));
        report.setReason(readString(fields.get("reason")));
        report.setDetails(readString(fields.get("details")));
        JsonNode createdNode = fields.get("createdAt").get("integerValue");
        if (createdNode != null && !createdNode.isNull()) {
            report.setCreatedAt(Long.parseLong(createdNode.asText()));
        }
        return report;
    }

    private static Map<String, Object> stringValue(String val) {
        return Map.of("stringValue", val == null ? "" : val);
    }

    private static Map<String, Object> integerValue(Long val) {
        return Map.of("integerValue", String.valueOf(val == null ? 0L : val));
    }

    private static String readString(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        JsonNode str = node.get("stringValue");
        return str != null && !str.isNull() ? str.asText() : null;
    }
}
