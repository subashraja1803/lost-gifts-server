package com.lostgifts.server.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RestFirestoreUserRepositoryTest {

    private MockRestServiceServer server;
    private RestFirestoreUserRepository repository;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.getFirebase().setProjectId("lost-gifts-2024");
        properties.getFirebase().setApiKey("test-api-key");
        properties.getFirebase().setUsersCollection("registeredUsers");
        properties.getFirebase().setRestBaseUrl("https://firestore.googleapis.com/v1");

        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        repository = new RestFirestoreUserRepository(builder, new ObjectMapper(), properties);
    }

    @Test
    void findByUsernameReturnsMappedUser() {
        String responseJson = """
                [
                  {
                    "document": {
                      "name": "projects/lost-gifts-2024/databases/(default)/documents/registeredUsers/doc123",
                      "fields": {
                        "userId": {"integerValue": "7"},
                        "username": {"stringValue": "alice"},
                        "email": {"stringValue": "alice@example.com"},
                        "password": {"stringValue": "$2a$10$hash"},
                        "fullName": {"stringValue": "Alice"},
                        "createdAt": {"integerValue": "1733920000000"}
                      }
                    },
                    "readTime": "2026-12-11T13:00:00Z"
                  }
                ]
                """;

        server.expect(requestTo("https://firestore.googleapis.com/v1/projects/lost-gifts-2024/databases/(default)/documents:runQuery?key=test-api-key"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("\"fieldPath\":\"username\"")))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        Optional<User> result = repository.findByUsername("alice");
        assertTrue(result.isPresent());
        assertEquals("doc123", result.get().getId());
        assertEquals(7L, result.get().getUserId());
        assertEquals("alice", result.get().getUsername());
        assertEquals("alice@example.com", result.get().getEmail());
        assertEquals(1733920000000L, result.get().getCreatedAt());
        server.verify();
    }

    @Test
    void findByEmailReturnsEmptyWhenFirestoreReturnsNoDocument() {
        String responseJson = """
                [
                  {
                    "readTime": "2026-12-11T13:00:00Z"
                  }
                ]
                """;

        server.expect(requestTo("https://firestore.googleapis.com/v1/projects/lost-gifts-2024/databases/(default)/documents:runQuery?key=test-api-key"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        assertTrue(repository.findByEmail("none@example.com").isEmpty());
        server.verify();
    }

    @Test
    void findMaxUserIdQueriesDescendingByUserIdAndHandlesStringAndDoubleValues() {
        String responseJson = """
                [
                  {
                    "document": {
                      "name": "projects/lost-gifts-2024/databases/(default)/documents/registeredUsers/doc999",
                      "fields": {
                        "userId": {"stringValue": "12"},
                        "username": {"stringValue": "latest"},
                        "createdAt": {"doubleValue": 1733925555000}
                      }
                    }
                  }
                ]
                """;

        server.expect(requestTo("https://firestore.googleapis.com/v1/projects/lost-gifts-2024/databases/(default)/documents:runQuery?key=test-api-key"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("\"fieldPath\":\"userId\"")))
                .andExpect(content().string(containsString("\"direction\":\"DESCENDING\"")))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        Optional<Long> result = repository.findMaxUserId();
        assertTrue(result.isPresent());
        assertEquals(12L, result.get());
        server.verify();
    }

    @Test
    void savePostsFirestoreDocumentFields() {
        server.expect(requestTo("https://firestore.googleapis.com/v1/projects/lost-gifts-2024/databases/(default)/documents/registeredUsers?key=test-api-key"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("\"username\":{\"stringValue\":\"bob\"}")))
                .andExpect(content().string(containsString("\"userId\":{\"integerValue\":\"3\"}")))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        repository.save(new User(3L, "bob", "bob@example.com", "hashed", "Bob", 1733926000000L));
        server.verify();
    }
}
