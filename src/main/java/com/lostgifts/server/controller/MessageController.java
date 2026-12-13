package com.lostgifts.server.controller;

import com.lostgifts.server.constants.ResponseCodes;
import com.lostgifts.server.dto.ApiResponse;
import com.lostgifts.server.dto.ConversationDetailResponse;
import com.lostgifts.server.dto.CreateItemRequestPayload;
import com.lostgifts.server.dto.SendMessageRequest;
import com.lostgifts.server.dto.UpdateRequestStatusRequest;
import com.lostgifts.server.model.ItemMessage;
import com.lostgifts.server.model.ItemRequest;
import com.lostgifts.server.service.MessageService;
import com.lostgifts.server.service.SessionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

/**
 * Exposes authenticated endpoints for item claim requests and user-to-user messaging.
 */
@RestController
public class MessageController {

    private final MessageService messageService;
    private final SessionService sessionService;

    public MessageController(MessageService messageService, SessionService sessionService) {
        this.messageService = messageService;
        this.sessionService = sessionService;
    }

    @PostMapping("/requests")
    public ResponseEntity<ApiResponse<ItemRequest>> createRequest(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody CreateItemRequestPayload payload
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        try {
            ItemRequest conversation = messageService.createOrAppendRequest(
                    payload.itemId(),
                    usernameOpt.get(),
                    payload.message()
            );
            return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Request sent", conversation));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.notOk(ex.getMessage()));
        }
    }

    @GetMapping("/conversations")
    public ResponseEntity<ApiResponse<List<ItemRequest>>> listConversations(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        List<ItemRequest> conversations = messageService.listConversationsForUser(usernameOpt.get());
        return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Conversations fetched", conversations));
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<ApiResponse<ConversationDetailResponse>> getConversationMessages(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @PathVariable String conversationId
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        try {
            ConversationDetailResponse detail = messageService.getConversationDetail(conversationId, usernameOpt.get());
            return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Messages fetched", detail));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.notOk(ex.getMessage()));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.notOk(ex.getMessage()));
        }
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<ApiResponse<ItemMessage>> sendMessage(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @PathVariable String conversationId,
            @Valid @RequestBody SendMessageRequest payload
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        try {
            ItemMessage saved = messageService.sendMessage(conversationId, usernameOpt.get(), payload.text());
            return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Message sent", saved));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.notOk(ex.getMessage()));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.notOk(ex.getMessage()));
        }
    }

    @PatchMapping("/conversations/{conversationId}/status")
    public ResponseEntity<ApiResponse<ItemRequest>> updateStatus(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @PathVariable String conversationId,
            @Valid @RequestBody UpdateRequestStatusRequest payload
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        try {
            ItemRequest updated = messageService.updateStatus(conversationId, usernameOpt.get(), payload.status());
            return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Status updated", updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.notOk(ex.getMessage()));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.notOk(ex.getMessage()));
        }
    }

    private Optional<String> validateSession(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return Optional.empty();
        }
        String token = authHeader.substring("Bearer ".length()).trim();
        return sessionService.validateAndTouch(token);
    }

    private static <T> ResponseEntity<ApiResponse<T>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.notOk("Session expired or invalid"));
    }
}
