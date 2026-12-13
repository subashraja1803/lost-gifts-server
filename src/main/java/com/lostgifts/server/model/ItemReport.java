package com.lostgifts.server.model;

/**
 * Firestore document model for user reports against uploaded posts in {@code itemReports}.
 */
public class ItemReport {

    private String id;
    private Long itemId;
    private String itemTitle;
    private String ownerUsername;
    private String reportedBy;
    private String reason;
    private String details;
    private Long createdAt;

    public ItemReport() {
    }

    public ItemReport(
            Long itemId,
            String itemTitle,
            String ownerUsername,
            String reportedBy,
            String reason,
            String details,
            Long createdAt
    ) {
        this.itemId = itemId;
        this.itemTitle = itemTitle;
        this.ownerUsername = ownerUsername;
        this.reportedBy = reportedBy;
        this.reason = reason;
        this.details = details;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public void setOwnerUsername(String ownerUsername) {
        this.ownerUsername = ownerUsername;
    }

    public String getReportedBy() {
        return reportedBy;
    }

    public void setReportedBy(String reportedBy) {
        this.reportedBy = reportedBy;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public Long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Long createdAt) {
        this.createdAt = createdAt;
    }
}
