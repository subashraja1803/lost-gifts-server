package com.lostgifts.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateItemRequest(
        @NotBlank(message = "title is required")
        @Size(max = 100, message = "title must be at most 100 characters")
        String title,

        @Size(max = 1000, message = "description must be at most 1000 characters")
        String description,

        @NotBlank(message = "itemType is required")
        @Pattern(regexp = "^(?i)(LOST|FOUND)$", message = "itemType must be LOST or FOUND")
        String itemType,

        @Size(max = 50, message = "category must be at most 50 characters")
        String category,

        @NotBlank(message = "address is required")
        @Size(max = 250, message = "address must be at most 250 characters")
        String address,

        @NotBlank(message = "location is required")
        @Size(max = 120, message = "location must be at most 120 characters")
        String location,

        @NotEmpty(message = "At least one photo is required")
        @Size(max = 6, message = "At most 6 photos are allowed")
        List<@NotBlank(message = "Photo entry must not be blank") String> photos,

        Integer primaryIndex,

        @Size(max = 120, message = "contactEmail must be at most 120 characters")
        String contactEmail
) {
}
