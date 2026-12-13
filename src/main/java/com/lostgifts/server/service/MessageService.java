package com.lostgifts.server.service;

import com.lostgifts.server.dto.ConversationDetailResponse;
import com.lostgifts.server.model.GiftItem;
import com.lostgifts.server.model.ItemMessage;
import com.lostgifts.server.model.ItemRequest;
import com.lostgifts.server.repository.ItemRepository;
import com.lostgifts.server.repository.MessageRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Handles item claim/request threads and chat messages between requester and item uploader.
 */
@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ItemRepository itemRepository;
    private final ReentrantLock conversationLock = new ReentrantLock();

    public MessageService(MessageRepository messageRepository, ItemRepository itemRepository) {
        this.messageRepository = messageRepository;
        this.itemRepository = itemRepository;
    }

    public ItemRequest createOrAppendRequest(Long itemId, String requesterUsername, String initialMessage) {
        GiftItem item = itemRepository.findByItemId(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Item not found"));

        if (requesterUsername.equals(item.getUploadedBy())) {
            throw new IllegalStateException("You cannot request your own uploaded item");
        }

        String conversationId = itemId + "__" + requesterUsername;
        String trimmedMessage = initialMessage.trim();
        long now = System.currentTimeMillis();

        conversationLock.lock();
        try {
            Optional<ItemRequest> existingOpt = messageRepository.findRequestByConversationId(conversationId);
            ItemRequest conversation;
            if (existingOpt.isPresent()) {
                conversation = existingOpt.get();
                conversation.setLastMessage(trimmedMessage);
                conversation.setUpdatedAt(now);
                conversation = messageRepository.updateRequest(conversation);
            } else {
                String primaryPhoto = (item.getPhotos() != null && !item.getPhotos().isEmpty())
                        ? item.getPhotos().get(0)
                        : "";
                conversation = new ItemRequest(
                        conversationId,
                        item.getItemId(),
                        item.getTitle(),
                        item.getItemType(),
                        primaryPhoto,
                        item.getUploadedBy(),
                        requesterUsername,
                        "PENDING",
                        trimmedMessage,
                        now,
                        now
                );
                conversation = messageRepository.saveRequest(conversation);
            }

            messageRepository.saveMessage(new ItemMessage(conversationId, requesterUsername, trimmedMessage, now));
            return conversation;
        } finally {
            conversationLock.unlock();
        }
    }

    public List<ItemRequest> listConversationsForUser(String username) {
        return messageRepository.findRequestsForUser(username);
    }

    public ConversationDetailResponse getConversationDetail(String conversationId, String username) {
        ItemRequest conversation = requireParticipant(conversationId, username);
        List<ItemMessage> messages = messageRepository.findMessagesByConversationId(conversationId);
        return new ConversationDetailResponse(conversation, messages);
    }

    public ItemMessage sendMessage(String conversationId, String senderUsername, String text) {
        ItemRequest conversation = requireParticipant(conversationId, senderUsername);
        String trimmedText = text.trim();
        long now = System.currentTimeMillis();

        ItemMessage saved = messageRepository.saveMessage(
                new ItemMessage(conversationId, senderUsername, trimmedText, now)
        );
        conversation.setLastMessage(trimmedText);
        conversation.setUpdatedAt(now);
        messageRepository.updateRequest(conversation);
        return saved;
    }

    public ItemRequest updateStatus(String conversationId, String actorUsername, String newStatus) {
        ItemRequest conversation = requireParticipant(conversationId, actorUsername);
        if (!actorUsername.equals(conversation.getOwnerUsername())) {
            throw new SecurityException("Only the item uploader can update request status");
        }
        conversation.setStatus(newStatus);
        conversation.setUpdatedAt(System.currentTimeMillis());
        return messageRepository.updateRequest(conversation);
    }

    private ItemRequest requireParticipant(String conversationId, String username) {
        ItemRequest conversation = messageRepository.findRequestByConversationId(conversationId)
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found"));
        if (!username.equals(conversation.getOwnerUsername())
                && !username.equals(conversation.getRequesterUsername())) {
            throw new SecurityException("You are not a participant in this conversation");
        }
        return conversation;
    }
}
