package com.lostgifts.server.repository;

import com.lostgifts.server.model.ItemMessage;
import com.lostgifts.server.model.ItemRequest;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for item claim/request conversations and messages.
 */
public interface MessageRepository {

    Optional<ItemRequest> findRequestByConversationId(String conversationId);

    List<ItemRequest> findRequestsForUser(String username);

    ItemRequest saveRequest(ItemRequest request);

    ItemRequest updateRequest(ItemRequest request);

    List<ItemMessage> findMessagesByConversationId(String conversationId);

    ItemMessage saveMessage(ItemMessage message);

    void renameParticipant(String oldUsername, String newUsername);
}
