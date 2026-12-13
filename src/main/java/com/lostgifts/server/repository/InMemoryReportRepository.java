package com.lostgifts.server.repository;

import com.lostgifts.server.model.ItemReport;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-memory {@link ReportRepository} used when Firestore is disabled.
 */
public class InMemoryReportRepository implements ReportRepository {

    private final List<ItemReport> reports = new CopyOnWriteArrayList<>();

    @Override
    public ItemReport save(ItemReport report) {
        if (report.getId() == null) {
            report.setId(UUID.randomUUID().toString());
        }
        reports.add(report);
        return report;
    }

    @Override
    public List<ItemReport> findByItemId(Long itemId) {
        return reports.stream()
                .filter(report -> Objects.equals(report.getItemId(), itemId))
                .toList();
    }
}
