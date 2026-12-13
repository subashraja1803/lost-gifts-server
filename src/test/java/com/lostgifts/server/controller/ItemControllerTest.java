package com.lostgifts.server.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostgifts.server.model.User;
import com.lostgifts.server.repository.UserRepository;
import com.lostgifts.server.service.EmailService;
import com.lostgifts.server.util.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.firebase.enabled=false",
        "app.crypto-key=test-crypto-key",
        "app.jwt-secret=test-jwt-secret-key-at-least-32-bytes"
})
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class ItemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private EmailService emailService;

    @Test
    void endpointsRequireValidSessionToken() throws Exception {
        mockMvc.perform(get("/items"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value("not ok"));

        mockMvc.perform(post("/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Keys",
                                "itemType", "LOST",
                                "address", "123 Main St",
                                "location", "Downtown",
                                "photos", List.of("data:image/jpeg;base64,abc")
                        ))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadReordersPrimaryPhotoFirstAndSupportsFiltering() throws Exception {
        String token = jwtUtil.generateToken("alice");
        User alice = new User(1L, "alice", "alice@example.com", "hash", "Alice", 1000L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        mockMvc.perform(post("/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Leather Wallet",
                                "description", "Brown wallet with zip",
                                "itemType", "FOUND",
                                "category", "Wallet & IDs",
                                "address", "45 Oak Avenue",
                                "location", "Midtown",
                                "photos", List.of("photo-0", "photo-1-primary", "photo-2"),
                                "primaryIndex", 1
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.data.photos[0]").value("photo-1-primary"))
                .andExpect(jsonPath("$.data.photos[1]").value("photo-0"))
                .andExpect(jsonPath("$.data.uploadedBy").value("alice"));

        mockMvc.perform(get("/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("itemType", "FOUND")
                        .param("location", "Midtown"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].title").value("Leather Wallet"))
                .andExpect(jsonPath("$.data.items[0].photos[0]").value("photo-1-primary"))
                .andExpect(jsonPath("$.data.hasMore").value(false));

        mockMvc.perform(get("/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("itemType", "LOST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)))
                .andExpect(jsonPath("$.data.hasMore").value(false));

        // Upload 2 more items to verify page/size pagination (size=2 -> hasMore=true)
        for (int i = 1; i <= 2; i++) {
            mockMvc.perform(post("/items")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "title", "Item " + i,
                                    "itemType", "LOST",
                                    "address", "Addr " + i,
                                    "location", "City",
                                    "photos", List.of("pic-" + i)
                            ))))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.hasMore").value(true));

        mockMvc.perform(get("/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.hasMore").value(false));
    }

    @Test
    void userCanListEditAndDeleteOwnPostsAndCannotModifyOthers() throws Exception {
        String ownerToken = jwtUtil.generateToken("ownerUser");
        String bobToken = jwtUtil.generateToken("bob");
        when(userRepository.findByUsername("ownerUser"))
                .thenReturn(Optional.of(new User(1L, "ownerUser", "owner@example.com", "hash", "Owner", 1000L)));

        String createdResp = mockMvc.perform(post("/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Blue Umbrella",
                                "itemType", "LOST",
                                "address", "Library Gate",
                                "location", "Campus",
                                "photos", List.of("p1", "p2")
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long itemId = objectMapper.readTree(createdResp).path("data").path("itemId").asLong();

        mockMvc.perform(get("/items/mine")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].title").value("Blue Umbrella"));

        // Bob cannot edit or delete ownerUser's post
        mockMvc.perform(put("/items/{id}", itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Hacked",
                                "itemType", "FOUND",
                                "address", "Elsewhere",
                                "location", "City",
                                "photos", List.of("p1")
                        ))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/items/{id}", itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // ownerUser edits their post and swaps primary photo
        mockMvc.perform(put("/items/{id}", itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Navy Umbrella",
                                "description", "Found near front desk",
                                "itemType", "FOUND",
                                "category", "Accessories",
                                "address", "Library Desk",
                                "location", "Campus",
                                "photos", List.of("p1", "p2"),
                                "primaryIndex", 1
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Navy Umbrella"))
                .andExpect(jsonPath("$.data.photos[0]").value("p2"));

        // ownerUser deletes their post
        mockMvc.perform(delete("/items/{id}", itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        mockMvc.perform(get("/items/mine")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void userCanReportAnotherUsersPostOnceAndCannotReportOwn() throws Exception {
        String authorToken = jwtUtil.generateToken("author1");
        String reporterToken = jwtUtil.generateToken("reporter1");
        when(userRepository.findByUsername("author1"))
                .thenReturn(Optional.of(new User(1L, "author1", "a@example.com", "hash", "Author", 1000L)));

        String createdResp = mockMvc.perform(post("/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + authorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Keys",
                                "itemType", "FOUND",
                                "address", "Park",
                                "location", "North",
                                "photos", List.of("k1")
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long itemId = objectMapper.readTree(createdResp).path("data").path("itemId").asLong();

        mockMvc.perform(post("/items/{id}/report", itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + authorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Spam"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/items/{id}/report", itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reporterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "Spam or misleading",
                                "details", "Duplicate post"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.data.reportedBy").value("reporter1"));

        mockMvc.perform(post("/items/{id}/report", itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reporterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Spam"))))
                .andExpect(status().isBadRequest());
    }
}
