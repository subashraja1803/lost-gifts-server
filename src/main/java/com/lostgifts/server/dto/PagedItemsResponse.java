package com.lostgifts.server.dto;

import com.lostgifts.server.model.GiftItem;

import java.util.List;

public record PagedItemsResponse(
        List<GiftItem> items,
        int page,
        int size,
        boolean hasMore
) {
}
