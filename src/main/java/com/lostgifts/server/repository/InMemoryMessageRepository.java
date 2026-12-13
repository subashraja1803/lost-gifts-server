package com.lostgifts.server.repository;

import com.lostgifts.server.model.ItemMessage;
import com.lostgifts.server.model.ItemRequest;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-memory {@link MessageRepository} used when Firestore is disabled.
 */
public class InMemoryMessageRepository implements MessageRepository {

    private final Map<String, ItemRequest> requestsByConversation = new ConcurrentHashMap<>();
    private final List<ItemMessage> messages = new CopyOnWriteArrayList<>();

    @Override
    public Optional<ItemRequest> findRequestByConversationId(String conversationId) {
        return Optional.ofNullable(requestsByConversation.get(conversationId));
    }

    @Override
    public List<ItemRequest> findRequestsForUser(String username) {
        return requestsByConversation.values().stream()
                .filter(req -> username.equals(req.getOwnerUsername())
                        || username.equals(req.getRequesterUsername()))
                .sorted(Comparator.comparing(
                        ItemRequest::getUpdatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .toList();
    }

    @Override
    public ItemRequest saveRequest(ItemRequest request) {
        if (request.getId() == null) {
            request.setId(UUID.randomUUID().toString());
        }
        requestsByConversation.put(request.getConversationId(), request);
        return request;
    }

    @Override
    public ItemRequest updateRequest(ItemRequest request) {
        requestsByConversation.put(request.getConversationId(), request);
        return request;
    }

    @Override
    public List<ItemMessage> findMessagesByConversationId(String conversationId) {
        return messages.stream()
                .filter(msg -> conversationId.equals(msg.getConversationId()))
                .sorted(Comparator.comparing(
                        ItemMessage::getCreatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())
                ))
                .toList();
    }

    @Override
    public ItemMessage saveMessage(ItemMessage message) {
        if (message.getId() == null) {
            message.setId(UUID.randomUUID().toString());
        }
        messages.add(message);
        return message;
    }

    @Override
    public void renameParticipant(String oldUsername, String newUsername) {
        for (ItemRequest req : requestsByConversation.values()) {
            if (oldUsername.equals(req.getOwnerUsername())) {
                req.setOwnerUsername(newUsername);
            }
            if (oldUsername.equals(req.getRequesterUsername())) {
                req.setRequesterUsername(newUsername);
            }
        }
        for (ItemMessage msg : messages) {
            if (oldUsername.equals(msg.getSenderUsername())) {
                msg.setSenderUsername(newUsername);
            }
        }
    }
}
