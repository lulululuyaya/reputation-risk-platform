package com.sunflower.reputationrisk.demo.workflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkOrderStatusAdapterTest {
    @Test
    void mapsLegacyAndCanonicalPersistenceValuesToTheCanonicalContract() {
        assertThat(WorkOrderStatusAdapter.toDomainStatus("CREATED")).isEqualTo("ASSIGNED");
        assertThat(WorkOrderStatusAdapter.toDomainStatus("ASSIGNED")).isEqualTo("ASSIGNED");
        assertThat(WorkOrderStatusAdapter.toDomainStatus("PROCESSING")).isEqualTo("IN_PROGRESS");
        assertThat(WorkOrderStatusAdapter.toDomainStatus("IN_PROGRESS")).isEqualTo("IN_PROGRESS");
    }

    @Test
    void mapsCanonicalWritesAndFiltersToPersistenceCompatibilityValues() {
        assertThat(WorkOrderStatusAdapter.toPersistedStatus("ASSIGNED")).isEqualTo("CREATED");
        assertThat(WorkOrderStatusAdapter.toPersistedStatus("IN_PROGRESS")).isEqualTo("PROCESSING");
        assertThat(WorkOrderStatusAdapter.toPersistedFilterStatuses("ASSIGNED")).containsExactly("CREATED", "ASSIGNED");
        assertThat(WorkOrderStatusAdapter.toPersistedFilterStatuses("IN_PROGRESS")).containsExactly("PROCESSING", "IN_PROGRESS");
        assertThat(WorkOrderStatusAdapter.toPersistedFilterStatuses("COMPLETED")).containsExactly("COMPLETED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"DRAFT", "ACCEPTED", "COMPLETED", "REJECTED", "REROUTED", "CANCELLED"})
    void keepsTheOtherSixCanonicalStatusesUnchanged(String status) {
        assertThat(WorkOrderStatusAdapter.toDomainStatus(status)).isEqualTo(status);
        assertThat(WorkOrderStatusAdapter.toPersistedStatus(status)).isEqualTo(status);
        assertThat(WorkOrderStatusAdapter.toPersistedFilterStatuses(status)).containsExactly(status);
    }

    @Test
    void handlesNullAndRejectsBlankMalformedAndUnknownStatuses() {
        assertThat(WorkOrderStatusAdapter.toDomainStatus(null)).isNull();
        assertThat(WorkOrderStatusAdapter.toPersistedStatus(null)).isNull();
        assertThat(WorkOrderStatusAdapter.toPersistedFilterStatuses(null)).isEqualTo(List.of());

        assertThatThrownBy(() -> WorkOrderStatusAdapter.toDomainStatus(""))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("不能为空");
        assertThatThrownBy(() -> WorkOrderStatusAdapter.toPersistedStatus(" ASSIGNED "))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("前后空格");
        assertThatThrownBy(() -> WorkOrderStatusAdapter.toPersistedFilterStatuses("assigned"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("规范工单状态");
        assertThatThrownBy(() -> WorkOrderStatusAdapter.toPersistedStatus("CREATED"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("规范工单状态");
        assertThatThrownBy(() -> WorkOrderStatusAdapter.toDomainStatus("UNKNOWN"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("未知工单状态");
    }
}
