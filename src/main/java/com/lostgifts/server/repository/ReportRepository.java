package com.lostgifts.server.repository;

import com.lostgifts.server.model.ItemReport;

import java.util.List;

/**
 * Persistence contract for reported posts.
 */
public interface ReportRepository {

    ItemReport save(ItemReport report);

    List<ItemReport> findByItemId(Long itemId);
}
