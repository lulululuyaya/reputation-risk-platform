package com.sunflower.reputationrisk.event.risk;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.event.risk.assembly.EventRiskInputAssembler;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentResult;
import com.sunflower.reputationrisk.event.risk.scoring.EventRiskScoringEngine;
import com.sunflower.reputationrisk.infrastructure.persistence.EventRiskAssessmentRepository;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventRiskAssessment;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/** B3 orchestration only: assemble, score, append or report. It never mutates M3 event summaries. */
@Service
@Profile({"local", "mock-local"})
public class EventRiskAssessmentService {
    private final EventRiskInputAssembler assembler; private final EventRiskScoringEngine engine; private final EventRiskAssessmentRepository repository; private final ObjectMapper json;
    public EventRiskAssessmentService(EventRiskInputAssembler assembler, EventRiskScoringEngine engine, EventRiskAssessmentRepository repository, ObjectMapper json) { this.assembler=assembler;this.engine=engine;this.repository=repository;this.json=json; }
    public EventAssessmentExecution assessEvent(long eventId, LocalDateTime assessmentTime, boolean dryRun) {
        try {
            EventRiskInputAssembler.Assembly assembly=assembler.assemble(eventId,assessmentTime);
            if(assembly.status()!=EventRiskInputAssembler.Status.READY)return EventAssessmentExecution.skipped(eventId,assembly.reason());
            EventRiskAssessmentResult result=engine.assess(assembly.input());
            if(dryRun)return EventAssessmentExecution.dryRun(result);
            EventRiskAssessmentRepository.AppendResult append=repository.insertIfAbsent(entity(result));
            return append.inserted()?EventAssessmentExecution.created(result,append.assessment().getId(),append.assessment().getAssessmentVersion()):EventAssessmentExecution.alreadyExists(result,append.assessment().getId(),append.assessment().getAssessmentVersion());
        } catch(RuntimeException exception) { return EventAssessmentExecution.failed(eventId,stableReason(exception)); }
    }
    public BatchAssessmentExecution assessAllEligibleEvents(LocalDateTime assessmentTime, boolean dryRun, int batchSize) {
        List<EventAssessmentExecution> events=new ArrayList<>();for(Long eventId:assembler.eligibleEventIds(batchSize))events.add(assessEvent(eventId,assessmentTime,dryRun));return BatchAssessmentExecution.of(assessmentTime,events);
    }
    private EventRiskAssessment entity(EventRiskAssessmentResult result) {
        try { EventRiskAssessment value=new EventRiskAssessment();value.setEventId(result.eventId());value.setAssessmentKey(result.assessmentKey());value.setRuleVersion(result.ruleVersion());value.setAssessmentTime(result.assessmentTime());value.setInputFingerprint(result.inputFingerprint());value.setAssessmentStatus(result.status().name());value.setCurrentRiskScore(scale(result.currentRisk().score(),2));value.setCurrentRiskLevel(code(result.currentRisk().level()));value.setPotentialRiskScore(scale(result.potentialRisk().score(),2));value.setPotentialRiskLevel(code(result.potentialRisk().level()));value.setTrendDirection(result.trend().direction().name());value.setEscalationProbability(scale(result.potentialRisk().escalationProbability(),4));value.setConfidence(scale(result.confidence(),4));value.setDataCompleteness(scale(result.completeness().overall(),4));value.setAnalysisSourceCode(result.analysisSource().name());value.setFeatureSnapshot(json.writeValueAsString(result.featureSnapshot()));value.setFactorContributions(json.writeValueAsString(result.factorContributions()));value.setEvidence(json.writeValueAsString(result.evidence()));return value; }
        catch(Exception exception){throw new IllegalStateException("RISK_RESULT_JSON_SERIALIZATION_FAILED",exception);}
    }
    private BigDecimal scale(BigDecimal value,int scale){return value==null?null:value.setScale(scale,java.math.RoundingMode.HALF_UP);} private String code(Enum<?> value){return value==null?null:value.name();}
    private String stableReason(RuntimeException exception){String message=exception.getMessage();String reason=exception.getClass().getSimpleName()+(message==null||message.isBlank()?"":":"+message);return reason.substring(0,Math.min(512,reason.length()));}
    public record EventAssessmentExecution(long eventId, Status status, Long assessmentId, Integer assessmentVersion, String inputFingerprint, String currentRiskLevel, String potentialRiskLevel, String trendDirection, BigDecimal completeness, BigDecimal confidence, String reason) {
        static EventAssessmentExecution created(EventRiskAssessmentResult result,Long id,Integer version){return from(result,Status.CREATED,id,version,null);} static EventAssessmentExecution alreadyExists(EventRiskAssessmentResult result,Long id,Integer version){return from(result,Status.ALREADY_EXISTS,id,version,null);} static EventAssessmentExecution dryRun(EventRiskAssessmentResult result){return from(result,Status.DRY_RUN,null,null,null);} static EventAssessmentExecution skipped(long eventId,String reason){return new EventAssessmentExecution(eventId,Status.SKIPPED,null,null,null,null,null,null,null,null,reason);}static EventAssessmentExecution failed(long eventId,String reason){return new EventAssessmentExecution(eventId,Status.FAILED,null,null,null,null,null,null,null,null,reason);}private static EventAssessmentExecution from(EventRiskAssessmentResult r,Status s,Long id,Integer version,String reason){return new EventAssessmentExecution(r.eventId(),s,id,version,r.inputFingerprint(),r.currentRisk().level()==null?null:r.currentRisk().level().name(),r.potentialRisk().level()==null?null:r.potentialRisk().level().name(),r.trend().direction().name(),r.completeness().overall(),r.confidence(),reason);}}
    public enum Status { CREATED, ALREADY_EXISTS, DRY_RUN, SKIPPED, FAILED }
    public record BatchAssessmentExecution(LocalDateTime assessmentTime,List<EventAssessmentExecution> events,Map<Status,Long> statusCounts,Map<String,Long> currentRiskLevels,Map<String,Long> potentialRiskLevels,Map<String,Long> trends,BigDecimal averageCompleteness,BigDecimal averageConfidence){static BatchAssessmentExecution of(LocalDateTime time,List<EventAssessmentExecution> events){Map<Status,Long> statuses=new EnumMap<>(Status.class);for(Status s:Status.values())statuses.put(s,events.stream().filter(e->e.status()==s).count());return new BatchAssessmentExecution(time,List.copyOf(events),Map.copyOf(statuses),distribution(events,EventAssessmentExecution::currentRiskLevel),distribution(events,EventAssessmentExecution::potentialRiskLevel),distribution(events,EventAssessmentExecution::trendDirection),average(events,EventAssessmentExecution::completeness),average(events,EventAssessmentExecution::confidence));}private static Map<String,Long> distribution(List<EventAssessmentExecution> values,java.util.function.Function<EventAssessmentExecution,String> mapper){Map<String,Long> result=new TreeMap<>();values.stream().map(mapper).filter(Objects::nonNull).forEach(value->result.merge(value,1L,Long::sum));return Map.copyOf(result);}private static BigDecimal average(List<EventAssessmentExecution> values,java.util.function.Function<EventAssessmentExecution,BigDecimal> mapper){List<BigDecimal> numbers=values.stream().map(mapper).filter(Objects::nonNull).toList();return numbers.isEmpty()?null:numbers.stream().reduce(BigDecimal.ZERO,BigDecimal::add).divide(BigDecimal.valueOf(numbers.size()),4,java.math.RoundingMode.HALF_UP);}}
}
