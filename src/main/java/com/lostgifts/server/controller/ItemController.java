package com.lostgifts.server.controller;

import com.lostgifts.server.constants.ResponseCodes;
import com.lostgifts.server.dto.ApiResponse;
import com.lostgifts.server.dto.CreateItemRequest;
import com.lostgifts.server.dto.PagedItemsResponse;
import com.lostgifts.server.dto.ReportItemRequest;
import com.lostgifts.server.model.GiftItem;
import com.lostgifts.server.model.ItemReport;
import com.lostgifts.server.service.ItemService;
import com.lostgifts.server.service.SessionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

/**
 * Exposes authenticated endpoints for uploading and browsing/filtering lost & found items.
 */
@RestController
public class ItemController {

    private final ItemService itemService;
    private final SessionService sessionService;

    public ItemController(ItemService itemService, SessionService sessionService) {
        this.itemService = itemService;
        this.sessionService = sessionService;
    }

    @GetMapping("/items")
    public ResponseEntity<ApiResponse<PagedItemsResponse>> listItems(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String itemType,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String category
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        PagedItemsResponse response = itemService.listItemsPage(page, size, search, itemType, location, category);
        return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Items fetched successfully", response));
    }

    @PostMapping("/items")
    public ResponseEntity<ApiResponse<GiftItem>> createItem(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody CreateItemRequest request
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        GiftItem created = itemService.createItem(request, usernameOpt.get());
        return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Item uploaded successfully", created));
    }

    @GetMapping("/items/mine")
    public ResponseEntity<ApiResponse<List<GiftItem>>> listMyItems(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        List<GiftItem> items = itemService.listMyItems(usernameOpt.get());
        return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "User posts fetched successfully", items));
    }

    @PutMapping("/items/{itemId}")
    public ResponseEntity<ApiResponse<GiftItem>> updateItem(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @PathVariable Long itemId,
            @Valid @RequestBody CreateItemRequest request
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        try {
            GiftItem updated = itemService.updateItem(itemId, request, usernameOpt.get());
            return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Post updated successfully", updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.notOk(ex.getMessage()));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.notOk(ex.getMessage()));
        }
    }

    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<ApiResponse<Void>> deleteItem(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @PathVariable Long itemId
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        try {
            itemService.deleteItem(itemId, usernameOpt.get());
            return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Post deleted successfully"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.notOk(ex.getMessage()));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.notOk(ex.getMessage()));
        }
    }

    @PostMapping("/items/{itemId}/report")
    public ResponseEntity<ApiResponse<ItemReport>> reportItem(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @PathVariable Long itemId,
            @Valid @RequestBody ReportItemRequest request
    ) {
        Optional<String> usernameOpt = validateSession(authHeader);
        if (usernameOpt.isEmpty()) {
            return unauthorized();
        }
        try {
            ItemReport report = itemService.reportItem(itemId, request, usernameOpt.get());
            return ResponseEntity.ok(ApiResponse.ok(ResponseCodes.SUCCESS, "Post reported successfully", report));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.notOk(ex.getMessage()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.notOk(ex.getMessage()));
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
