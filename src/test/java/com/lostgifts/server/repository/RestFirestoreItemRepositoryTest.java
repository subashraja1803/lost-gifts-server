package com.lostgifts.server.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.GiftItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RestFirestoreItemRepositoryTest {

    private MockRestServiceServer server;
    private RestFirestoreItemRepository repository;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.getFirebase().setProjectId("lost-gifts-2024");
        properties.getFirebase().setApiKey("test-api-key");
        properties.getFirebase().setItemsCollection("lostGiftsItems");
        properties.getFirebase().setRestBaseUrl("https://firestore.googleapis.com/v1");

        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        repository = new RestFirestoreItemRepository(builder, new ObjectMapper(), properties);
    }

    @Test
    void findAllOrderByCreatedAtDescMapsPhotosArray() {
        String responseJson = """
                [
                  {
                    "document": {
                      "name": "projects/lost-gifts-2024/databases/(default)/documents/lostGiftsItems/itemDoc1",
                      "fields": {
                        "itemId": {"integerValue": "1"},
                        "title": {"stringValue": "AirPods Case"},
                        "description": {"stringValue": "White case"},
                        "itemType": {"stringValue": "LOST"},
                        "category": {"stringValue": "Electronics"},
                        "address": {"stringValue": "Central Park Bench 4"},
                        "location": {"stringValue": "New York"},
                        "photos": {
                          "arrayValue": {
                            "values": [
                              {"stringValue": "primary-pic"},
                              {"stringValue": "second-pic"}
                            ]
                          }
                        },
                        "uploadedBy": {"stringValue": "alice"},
                        "contactEmail": {"stringValue": "alice@example.com"},
                        "createdAt": {"integerValue": "1733920000000"}
                      }
                    }
                  }
                ]
                """;

        server.expect(requestTo("https://firestore.googleapis.com/v1/projects/lost-gifts-2024/databases/(default)/documents:runQuery?key=test-api-key"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("\"collectionId\":\"lostGiftsItems\"")))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        List<GiftItem> items = repository.findAllOrderByCreatedAtDesc();
        assertEquals(1, items.size());
        assertEquals("AirPods Case", items.get(0).getTitle());
        assertEquals(List.of("primary-pic", "second-pic"), items.get(0).getPhotos());
        server.verify();
    }
}
