package com.lostgifts.server.model;

/**
 * Firestore document model for a chat message within a conversation in {@code itemMessages}.
 */
public class ItemMessage {

    private String id;
    private String conversationId;
    private String senderUsername;
    private String text;
    private Long createdAt;

    public ItemMessage() {
    }

    public ItemMessage(String conversationId, String senderUsername, String text, Long createdAt) {
        this.conversationId = conversationId;
        this.senderUsername = senderUsername;
        this.text = text;
        this.createdAt = createdAt;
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

    public String getSenderUsername() {
        return senderUsername;
    }

    public void setSenderUsername(String senderUsername) {
        this.senderUsername = senderUsername;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public Long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Long createdAt) {
        this.createdAt = createdAt;
    }
}
