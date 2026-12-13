package com.lostgifts.server.service;

import com.lostgifts.server.dto.CreateItemRequest;
import com.lostgifts.server.dto.PagedItemsResponse;
import com.lostgifts.server.dto.ReportItemRequest;
import com.lostgifts.server.model.GiftItem;
import com.lostgifts.server.model.ItemReport;
import com.lostgifts.server.model.User;
import com.lostgifts.server.repository.ItemRepository;
import com.lostgifts.server.repository.ReportRepository;
import com.lostgifts.server.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Business logic for uploading and filtering lost & found items.
 */
@Service
public class ItemService {

    private final ItemRepository itemRepository;
    private final UserRepository userRepository;
    private final ReportRepository reportRepository;
    private final ReentrantLock itemCreationLock = new ReentrantLock();

    public ItemService(
            ItemRepository itemRepository,
            UserRepository userRepository,
            ReportRepository reportRepository
    ) {
        this.itemRepository = itemRepository;
        this.userRepository = userRepository;
        this.reportRepository = reportRepository;
    }

    public GiftItem createItem(CreateItemRequest request, String username) {
        List<String> orderedPhotos = reorderPrimaryFirst(request.photos(), request.primaryIndex());
        String normalizedType = request.itemType().trim().toUpperCase(Locale.ROOT);
        String category = StringUtils.hasText(request.category()) ? request.category().trim() : "Other";
        String contactEmail = StringUtils.hasText(request.contactEmail())
                ? request.contactEmail().trim()
                : userRepository.findByUsername(username).map(User::getEmail).orElse("");

        itemCreationLock.lock();
        try {
            long nextItemId = itemRepository.findMaxItemId()
                    .map(id -> Math.max(0L, id) + 1L)
                    .orElse(1L);

            GiftItem item = new GiftItem(
                    nextItemId,
                    request.title().trim(),
                    request.description() != null ? request.description().trim() : "",
                    normalizedType,
                    category,
                    request.address().trim(),
                    request.location().trim(),
                    orderedPhotos,
                    username,
                    contactEmail,
                    System.currentTimeMillis()
            );
            return itemRepository.save(item);
        } finally {
            itemCreationLock.unlock();
        }
    }

    public PagedItemsResponse listItemsPage(
            int page,
            int size,
            String search,
            String itemType,
            String location,
            String category
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        String searchLower = normalizeLower(search);
        String typeUpper = normalizeUpper(itemType);
        String locationLower = normalizeLower(location);
        String categoryLower = normalizeLower(category);

        boolean hasFilters = searchLower != null
                || (typeUpper != null && !"ALL".equals(typeUpper))
                || locationLower != null
                || (categoryLower != null && !"all".equals(categoryLower));

        if (!hasFilters) {
            List<GiftItem> fetched = itemRepository.findPageOrderByCreatedAtDesc(safePage * safeSize, safeSize + 1);
            boolean hasMore = fetched.size() > safeSize;
            List<GiftItem> pageItems = hasMore ? fetched.subList(0, safeSize) : fetched;
            return new PagedItemsResponse(pageItems, safePage, safeSize, hasMore);
        }

        List<GiftItem> filtered = itemRepository.findAllOrderByCreatedAtDesc().stream()
                .filter(item -> matchesType(item, typeUpper))
                .filter(item -> matchesCategory(item, categoryLower))
                .filter(item -> matchesLocation(item, locationLower))
                .filter(item -> matchesSearch(item, searchLower))
                .toList();

        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());
        boolean hasMore = toIndex < filtered.size();
        return new PagedItemsResponse(filtered.subList(fromIndex, toIndex), safePage, safeSize, hasMore);
    }

    public List<GiftItem> listMyItems(String username) {
        return itemRepository.findByUploadedByOrderByCreatedAtDesc(username);
    }

    public GiftItem updateItem(Long itemId, CreateItemRequest request, String username) {
        GiftItem existing = itemRepository.findByItemId(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Item not found"));
        if (!username.equals(existing.getUploadedBy())) {
            throw new SecurityException("You can only edit your own posts");
        }

        existing.setTitle(request.title().trim());
        existing.setDescription(request.description() != null ? request.description().trim() : "");
        existing.setItemType(request.itemType().trim().toUpperCase(Locale.ROOT));
        existing.setCategory(StringUtils.hasText(request.category()) ? request.category().trim() : "Other");
        existing.setAddress(request.address().trim());
        existing.setLocation(request.location().trim());
        existing.setPhotos(reorderPrimaryFirst(request.photos(), request.primaryIndex()));
        return itemRepository.update(existing);
    }

    public void deleteItem(Long itemId, String username) {
        GiftItem existing = itemRepository.findByItemId(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Item not found"));
        if (!username.equals(existing.getUploadedBy())) {
            throw new SecurityException("You can only delete your own posts");
        }
        itemRepository.delete(existing);
    }

    public ItemReport reportItem(Long itemId, ReportItemRequest request, String reporterUsername) {
        GiftItem existing = itemRepository.findByItemId(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Item not found"));
        if (reporterUsername.equals(existing.getUploadedBy())) {
            throw new IllegalStateException("You cannot report your own post");
        }
        boolean alreadyReported = reportRepository.findByItemId(itemId).stream()
                .anyMatch(r -> reporterUsername.equals(r.getReportedBy()));
        if (alreadyReported) {
            throw new IllegalStateException("You have already reported this post");
        }
        ItemReport report = new ItemReport(
                existing.getItemId(),
                existing.getTitle(),
                existing.getUploadedBy(),
                reporterUsername,
                request.reason().trim(),
                request.details() != null ? request.details().trim() : "",
                System.currentTimeMillis()
        );
        return reportRepository.save(report);
    }

    private List<String> reorderPrimaryFirst(List<String> photos, Integer primaryIndex) {
        List<String> ordered = new ArrayList<>(photos);
        if (primaryIndex != null && primaryIndex > 0 && primaryIndex < ordered.size()) {
            String primary = ordered.remove(primaryIndex.intValue());
            ordered.add(0, primary);
        }
        return ordered;
    }

    private boolean matchesType(GiftItem item, String typeUpper) {
        if (typeUpper == null || "ALL".equals(typeUpper)) {
            return true;
        }
        return typeUpper.equalsIgnoreCase(item.getItemType());
    }

    private boolean matchesCategory(GiftItem item, String categoryLower) {
        if (categoryLower == null || "all".equals(categoryLower)) {
            return true;
        }
        return item.getCategory() != null && item.getCategory().toLowerCase(Locale.ROOT).equals(categoryLower);
    }

    private boolean matchesLocation(GiftItem item, String locationLower) {
        if (locationLower == null) {
            return true;
        }
        return containsIgnoreCase(item.getLocation(), locationLower)
                || containsIgnoreCase(item.getAddress(), locationLower);
    }

    private boolean matchesSearch(GiftItem item, String searchLower) {
        if (searchLower == null) {
            return true;
        }
        return containsIgnoreCase(item.getTitle(), searchLower)
                || containsIgnoreCase(item.getDescription(), searchLower)
                || containsIgnoreCase(item.getAddress(), searchLower)
                || containsIgnoreCase(item.getLocation(), searchLower)
                || containsIgnoreCase(item.getCategory(), searchLower)
                || containsIgnoreCase(item.getUploadedBy(), searchLower);
    }

    private static boolean containsIgnoreCase(String value, String needleLower) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needleLower);
    }

    private static String normalizeLower(String val) {
        return StringUtils.hasText(val) ? val.trim().toLowerCase(Locale.ROOT) : null;
    }

    private static String normalizeUpper(String val) {
        return StringUtils.hasText(val) ? val.trim().toUpperCase(Locale.ROOT) : null;
    }
}
