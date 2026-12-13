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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.firebase.enabled=false",
        "app.crypto-key=test-crypto-key",
        "app.jwt-secret=test-jwt-secret-key-at-least-32-bytes"
})
@AutoConfigureMockMvc
class MessageControllerTest {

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
    void requestAndChatConversationFlowWorksEndToEnd() throws Exception {
        String aliceToken = jwtUtil.generateToken("alice");
        String bobToken = jwtUtil.generateToken("bob");
        String charlieToken = jwtUtil.generateToken("charlie");

        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(new User(1L, "alice", "alice@example.com", "hash", "Alice", 1000L)));

        // Alice uploads an item
        String itemResp = mockMvc.perform(post("/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Silver Watch",
                                "itemType", "FOUND",
                                "address", "Station Platform 2",
                                "location", "Downtown",
                                "photos", List.of("watch-primary")
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long itemId = objectMapper.readTree(itemResp).path("data").path("itemId").asLong();

        // Alice cannot request her own item
        mockMvc.perform(post("/requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", itemId,
                                "message", "Mine"
                        ))))
                .andExpect(status().isBadRequest());

        // Bob requests the item
        String reqResp = mockMvc.perform(post("/requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", itemId,
                                "message", "Hi Alice, I lost this watch yesterday!"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ownerUsername").value("alice"))
                .andExpect(jsonPath("$.data.requesterUsername").value("bob"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        String conversationId = objectMapper.readTree(reqResp).path("data").path("conversationId").asText();

        // Alice replies in the conversation
        mockMvc.perform(post("/conversations/{id}/messages", conversationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("text", "Sure, can you confirm the strap color?"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.senderUsername").value("alice"));

        // Both Alice and Bob see the conversation and 2 messages
        mockMvc.perform(get("/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));

        mockMvc.perform(get("/conversations/{id}/messages", conversationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages", hasSize(2)));

        // Non-participant Charlie is forbidden
        mockMvc.perform(get("/conversations/{id}/messages", conversationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + charlieToken))
                .andExpect(status().isForbidden());

        // Alice marks request ACCEPTED
        mockMvc.perform(patch("/conversations/{id}/status", conversationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "ACCEPTED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));
    }
}
