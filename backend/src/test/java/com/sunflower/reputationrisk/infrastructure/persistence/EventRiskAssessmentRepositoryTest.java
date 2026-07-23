package com.sunflower.reputationrisk.infrastructure.persistence;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.EventRiskAssessmentMapper;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EventRiskAssessmentRepositoryTest {
    private final EventRiskAssessmentMapper mapper = mock(EventRiskAssessmentMapper.class);
    private final EventRiskAssessmentRepository repository = new EventRiskAssessmentRepository(mapper, new DistributedIdGenerator(1));

    @Test
    void returnsExistingRowWithoutAllocatingOrOverwritingHistory() {
        EventRiskAssessment existing = assessment(); existing.setId(99L); existing.setAssessmentVersion(2);
        when(mapper.findByInputFingerprint(47L, "event-risk-baseline-v1", existing.getInputFingerprint())).thenReturn(existing);

        EventRiskAssessmentRepository.AppendResult result = repository.insertIfAbsent(assessment());

        assertThat(result.inserted()).isFalse(); assertThat(result.assessment()).isSameAs(existing);
        verify(mapper, never()).lockEvent(anyLong()); verify(mapper, never()).insertIgnore(any());
    }

    @Test
    void serializesNewVersionUnderEventLockAndOnlyInserts() {
        EventRiskAssessment proposed = assessment(); EventRiskAssessment persisted = assessment(); persisted.setId(100L); persisted.setAssessmentVersion(3);
        when(mapper.lockEvent(47L)).thenReturn(47); when(mapper.nextAssessmentVersion(47L, "event-risk-baseline-v1")).thenReturn(3); when(mapper.insertIgnore(any())).thenReturn(1);
        when(mapper.findByInputFingerprint(47L, "event-risk-baseline-v1", proposed.getInputFingerprint())).thenReturn(null, null, persisted);

        EventRiskAssessmentRepository.AppendResult result = repository.insertIfAbsent(proposed);

        assertThat(result.inserted()).isTrue(); assertThat(proposed.getAssessmentVersion()).isEqualTo(3); assertThat(result.assessment().getId()).isEqualTo(100L);
        verify(mapper, times(3)).findByInputFingerprint(47L, "event-risk-baseline-v1", proposed.getInputFingerprint());
        verify(mapper).lockEvent(47L); verify(mapper).nextAssessmentVersion(47L, "event-risk-baseline-v1"); verify(mapper).insertIgnore(proposed); verifyNoMoreInteractions(mapper);
    }

    @Test
    void rejectsInvalidStableHistoryPages() {
        assertThatIllegalArgumentException().isThrownBy(() -> repository.findHistoryByEventIdAndAssessmentKey(47, "event-risk-baseline-v1", 0, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> repository.findHistoryByEventIdAndAssessmentKey(47, "event-risk-baseline-v1", 20, -1));
    }

    private EventRiskAssessment assessment() {
        EventRiskAssessment value = new EventRiskAssessment(); value.setEventId(47L); value.setAssessmentKey("event-risk-baseline-v1"); value.setRuleVersion("event-risk-rule-v1"); value.setAssessmentTime(LocalDateTime.of(2026,7,22,12,0)); value.setInputFingerprint("a".repeat(64)); value.setAssessmentStatus("PARTIAL"); value.setTrendDirection("INSUFFICIENT_DATA"); value.setConfidence(new BigDecimal("0.5000")); value.setDataCompleteness(new BigDecimal("0.5000")); value.setAnalysisSourceCode("UNAVAILABLE"); value.setFeatureSnapshot("{}"); value.setFactorContributions("[]"); value.setEvidence("[]"); return value;
    }
}
