package com.lostgifts.server.model;

import java.util.List;

/**
 * Firestore document model for uploaded lost/found items in {@code lostGiftsItems}.
 * Index 0 of {@code photos} is always the primary display photo.
 */
public class GiftItem {

    private String id;
    private Long itemId;
    private String title;
    private String description;
    private String itemType;
    private String category;
    private String address;
    private String location;
    private List<String> photos;
    private String uploadedBy;
    private String contactEmail;
    private Long createdAt;

    public GiftItem() {
    }

    public GiftItem(
            Long itemId,
            String title,
            String description,
            String itemType,
            String category,
            String address,
            String location,
            List<String> photos,
            String uploadedBy,
            String contactEmail,
            Long createdAt
    ) {
        this.itemId = itemId;
        this.title = title;
        this.description = description;
        this.itemType = itemType;
        this.category = category;
        this.address = address;
        this.location = location;
        this.photos = photos;
        this.uploadedBy = uploadedBy;
        this.contactEmail = contactEmail;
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getItemType() {
        return itemType;
    }

    public void setItemType(String itemType) {
        this.itemType = itemType;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public List<String> getPhotos() {
        return photos;
    }

    public void setPhotos(List<String> photos) {
        this.photos = photos;
    }

    public String getUploadedBy() {
        return uploadedBy;
    }

    public void setUploadedBy(String uploadedBy) {
        this.uploadedBy = uploadedBy;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public Long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Long createdAt) {
        this.createdAt = createdAt;
    }
}
