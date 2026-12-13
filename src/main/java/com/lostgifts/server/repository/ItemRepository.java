package com.lostgifts.server.repository;

import com.lostgifts.server.model.GiftItem;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for uploaded lost and found items.
 */
public interface ItemRepository {

    List<GiftItem> findAllOrderByCreatedAtDesc();

    List<GiftItem> findPageOrderByCreatedAtDesc(int offset, int limit);

    List<GiftItem> findByUploadedByOrderByCreatedAtDesc(String username);

    Optional<GiftItem> findByItemId(Long itemId);

    Optional<Long> findMaxItemId();

    GiftItem save(GiftItem item);

    GiftItem update(GiftItem item);

    void delete(GiftItem item);

    void updateUploadedBy(String oldUsername, String newUsername);
}
