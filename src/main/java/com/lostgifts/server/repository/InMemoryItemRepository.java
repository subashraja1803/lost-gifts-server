package com.lostgifts.server.repository;

import com.lostgifts.server.model.GiftItem;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-memory {@link ItemRepository} used when Firestore is disabled.
 */
public class InMemoryItemRepository implements ItemRepository {

    private final List<GiftItem> items = new CopyOnWriteArrayList<>();

    @Override
    public List<GiftItem> findAllOrderByCreatedAtDesc() {
        return items.stream()
                .sorted(Comparator.comparing(
                        GiftItem::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .toList();
    }

    @Override
    public List<GiftItem> findPageOrderByCreatedAtDesc(int offset, int limit) {
        return findAllOrderByCreatedAtDesc().stream()
                .skip(Math.max(0, offset))
                .limit(Math.max(0, limit))
                .toList();
    }

    @Override
    public List<GiftItem> findByUploadedByOrderByCreatedAtDesc(String username) {
        return findAllOrderByCreatedAtDesc().stream()
                .filter(item -> Objects.equals(username, item.getUploadedBy()))
                .toList();
    }

    @Override
    public Optional<GiftItem> findByItemId(Long itemId) {
        return items.stream()
                .filter(item -> Objects.equals(item.getItemId(), itemId))
                .findFirst();
    }

    @Override
    public Optional<Long> findMaxItemId() {
        return items.stream()
                .map(GiftItem::getItemId)
                .filter(Objects::nonNull)
                .max(Long::compareTo);
    }

    @Override
    public GiftItem save(GiftItem item) {
        if (item.getId() == null) {
            item.setId(String.valueOf(item.getItemId()));
        }
        items.add(item);
        return item;
    }

    @Override
    public GiftItem update(GiftItem item) {
        for (int i = 0; i < items.size(); i++) {
            if (Objects.equals(items.get(i).getItemId(), item.getItemId())) {
                items.set(i, item);
                return item;
            }
        }
        return item;
    }

    @Override
    public void delete(GiftItem item) {
        items.removeIf(existing -> Objects.equals(existing.getItemId(), item.getItemId()));
    }

    @Override
    public void updateUploadedBy(String oldUsername, String newUsername) {
        for (GiftItem item : items) {
            if (Objects.equals(oldUsername, item.getUploadedBy())) {
                item.setUploadedBy(newUsername);
            }
        }
    }
}
