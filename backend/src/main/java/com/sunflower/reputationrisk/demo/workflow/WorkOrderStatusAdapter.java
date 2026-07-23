package com.sunflower.reputationrisk.demo.workflow;

import java.util.List;
import java.util.Set;

/**
 * Compatibility plan A boundary for Demo workflow persistence.
 *
 * <p>The domain/API contract always uses the eight canonical statuses. Until the
 * database migration is approved, writes keep the legacy {@code CREATED} and
 * {@code PROCESSING} values for {@code ASSIGNED} and {@code IN_PROGRESS}; reads
 * and filters accept both legacy and canonical persisted values. After migration,
 * new writes should persist canonical values, then the legacy read compatibility
 * can be removed in a dedicated change.</p>
 */
public final class WorkOrderStatusAdapter {
    private static final Set<String> API_CODES = Set.of(
            "DRAFT", "ASSIGNED", "ACCEPTED", "IN_PROGRESS",
            "COMPLETED", "REJECTED", "REROUTED", "CANCELLED");
    private WorkOrderStatusAdapter() {
    }

    public static String toDomainStatus(String persistedStatus) {
        if (persistedStatus == null) {
            return null;
        }
        return switch (requiredStatus(persistedStatus, "persistedStatus")) {
            case "CREATED", "ASSIGNED" -> "ASSIGNED";
            case "PROCESSING", "IN_PROGRESS" -> "IN_PROGRESS";
            case "DRAFT", "ACCEPTED", "COMPLETED", "REJECTED", "REROUTED", "CANCELLED" -> persistedStatus;
            default -> throw new IllegalArgumentException("未知工单状态：" + persistedStatus);
        };
    }

    public static String toPersistedStatus(String domainStatus) {
        if (domainStatus == null) {
            return null;
        }
        return switch (requiredDomainStatus(domainStatus)) {
            case "ASSIGNED" -> "CREATED";
            case "IN_PROGRESS" -> "PROCESSING";
            default -> domainStatus;
        };
    }

    public static List<String> toPersistedFilterStatuses(String domainStatus) {
        if (domainStatus == null) {
            return List.of();
        }
        return switch (requiredDomainStatus(domainStatus)) {
            case "ASSIGNED" -> List.of("CREATED", "ASSIGNED");
            case "IN_PROGRESS" -> List.of("PROCESSING", "IN_PROGRESS");
            default -> List.of(domainStatus);
        };
    }

    /** @deprecated Use {@link #toDomainStatus(String)}. */
    @Deprecated(forRemoval = false)
    public static String toApi(String persistedStatus) {
        return toDomainStatus(persistedStatus);
    }

    /** @deprecated Use {@link #toPersistedStatus(String)}. */
    @Deprecated(forRemoval = false)
    public static String toPersistence(String domainStatus) {
        return toPersistedStatus(domainStatus);
    }

    private static String requiredDomainStatus(String domainStatus) {
        String status = requiredStatus(domainStatus, "domainStatus");
        if (!API_CODES.contains(status)) {
            throw new IllegalArgumentException("domainStatus 必须使用规范工单状态：" + domainStatus);
        }
        return status;
    }

    private static String requiredStatus(String status, String field) {
        if (status.isEmpty()) {
            throw new IllegalArgumentException(field + " 不能为空");
        }
        if (!status.equals(status.trim())) {
            throw new IllegalArgumentException(field + " 不能包含前后空格：" + status);
        }
        return status;
    }
}
