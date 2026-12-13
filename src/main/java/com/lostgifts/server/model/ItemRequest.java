package com.lostgifts.server.model;

/**
 * Firestore document model for an item claim/request conversation in {@code itemRequests}.
 */
public class ItemRequest {

    private String id;
    private String conversationId;
    private Long itemId;
    private String itemTitle;
    private String itemType;
    private String itemPhoto;
    private String ownerUsername;
    private String requesterUsername;
    private String status;
    private String lastMessage;
    private Long createdAt;
    private Long updatedAt;

    public ItemRequest() {
    }

    public ItemRequest(
            String conversationId,
            Long itemId,
            String itemTitle,
            String itemType,
            String itemPhoto,
            String ownerUsername,
            String requesterUsername,
            String status,
            String lastMessage,
            Long createdAt,
            Long updatedAt
    ) {
        this.conversationId = conversationId;
        this.itemId = itemId;
        this.itemTitle = itemTitle;
        this.itemType = itemType;
        this.itemPhoto = itemPhoto;
        this.ownerUsername = ownerUsername;
        this.requesterUsername = requesterUsername;
        this.status = status;
        this.lastMessage = lastMessage;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public String getItemTitle() {
        return itemTitle;
    }

    public void setItemTitle(String itemTitle) {
        this.itemTitle = itemTitle;
    }

    public String getItemType() {
        return itemType;
    }

    public void setItemType(String itemType) {
        this.itemType = itemType;
    }

    public String getItemPhoto() {
        return itemPhoto;
    }

    public void setItemPhoto(String itemPhoto) {
        this.itemPhoto = itemPhoto;
    }

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public void setOwnerUsername(String ownerUsername) {
        this.ownerUsername = ownerUsername;
    }

    public String getRequesterUsername() {
        return requesterUsername;
    }

    public void setRequesterUsername(String requesterUsername) {
        this.requesterUsername = requesterUsername;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getLastMessage() {
        return lastMessage;
    }

    public void setLastMessage(String lastMessage) {
        this.lastMessage = lastMessage;
    }

    public Long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Long createdAt) {
        this.createdAt = createdAt;
    }

    public Long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Long updatedAt) {
        this.updatedAt = updatedAt;
    }
}
