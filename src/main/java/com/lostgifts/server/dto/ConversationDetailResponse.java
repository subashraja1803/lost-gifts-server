package com.lostgifts.server.dto;

import com.lostgifts.server.model.ItemMessage;
import com.lostgifts.server.model.ItemRequest;

import java.util.List;

public record ConversationDetailResponse(
        ItemRequest conversation,
        List<ItemMessage> messages
) {
}
