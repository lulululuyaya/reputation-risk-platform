package com.sunflower.reputationrisk.event.risk;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.event.risk.assembly.EventRiskInputAssembler;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput.*;
import com.sunflower.reputationrisk.event.risk.scoring.EventRiskScoringEngine;
import com.sunflower.reputationrisk.infrastructure.persistence.EventRiskAssessmentRepository;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;import java.time.LocalDateTime;import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;import static org.mockito.ArgumentMatchers.*;import static org.mockito.Mockito.*;

class EventRiskAssessmentServiceTest {
    private final EventRiskInputAssembler assembler=mock(EventRiskInputAssembler.class);private final EventRiskAssessmentRepository repository=mock(EventRiskAssessmentRepository.class);private final LocalDateTime time=LocalDateTime.of(2026,7,22,12,0);
    private final EventRiskAssessmentService service=new EventRiskAssessmentService(assembler,new EventRiskScoringEngine(),repository,new ObjectMapper().findAndRegisterModules());
    @Test void dryRunScoresButNeverWrites(){when(assembler.assemble(47,time)).thenReturn(EventRiskInputAssembler.Assembly.ready(input(47)));var execution=service.assessEvent(47,time,true);assertThat(execution.status()).isEqualTo(EventRiskAssessmentService.Status.DRY_RUN);verifyNoInteractions(repository);}
    @Test void appendsOnceAndReportsExistingWithoutReplacingHistory(){when(assembler.assemble(47,time)).thenReturn(EventRiskInputAssembler.Assembly.ready(input(47)));EventRiskAssessment row=new EventRiskAssessment();row.setId(501L);row.setAssessmentVersion(1);when(repository.insertIfAbsent(any())).thenReturn(new EventRiskAssessmentRepository.AppendResult(row,true),new EventRiskAssessmentRepository.AppendResult(row,false));assertThat(service.assessEvent(47,time,false).status()).isEqualTo(EventRiskAssessmentService.Status.CREATED);assertThat(service.assessEvent(47,time,false).status()).isEqualTo(EventRiskAssessmentService.Status.ALREADY_EXISTS);verify(repository,times(2)).insertIfAbsent(any());}
    @Test void reportsSkippedAndContinuesBatchAfterPerEventFailure(){when(assembler.eligibleEventIds(10)).thenReturn(List.of(1L,2L,3L));when(assembler.assemble(1,time)).thenReturn(EventRiskInputAssembler.Assembly.notFound(1));when(assembler.assemble(2,time)).thenThrow(new IllegalStateException("database read failure"));when(assembler.assemble(3,time)).thenReturn(EventRiskInputAssembler.Assembly.ready(input(3)));var report=service.assessAllEligibleEvents(time,true,10);assertThat(report.statusCounts()).containsEntry(EventRiskAssessmentService.Status.SKIPPED,1L).containsEntry(EventRiskAssessmentService.Status.FAILED,1L).containsEntry(EventRiskAssessmentService.Status.DRY_RUN,1L);}
    private EventRiskAssessmentInput input(long eventId){PrimaryContentMember member=new PrimaryContentMember(5000+eventId,1060,"WEIBO",time.minusHours(2),time.minusHours(2),new PublisherInput(7,100L,"GENERAL_USER",false,time.minusHours(2)));return new EventRiskAssessmentInput(eventId,time,"event-risk-baseline-v1","event-risk-rule-v1","rule-event-cluster-v1","fp",List.of(member),List.of(new ContentAnalysisCandidate(9,1060,"llm-analysis-v1","SUCCESS",time.minusHours(1),new BigDecimal("60"),"HIGH",new BigDecimal("0.8"),Set.of("DATA_SECURITY"),"NEGATIVE",true,false,"a")),List.of(new MetricSnapshotInput(1,1060,time.minusHours(2),10,0,0,0,0),new MetricSnapshotInput(2,1060,time.minusHours(1),20,0,0,0,0)),List.of(),true);}
}
