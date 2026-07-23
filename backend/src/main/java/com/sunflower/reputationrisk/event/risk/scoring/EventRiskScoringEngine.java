package com.sunflower.reputationrisk.event.risk.scoring;

import com.sunflower.reputationrisk.event.risk.feature.AnalysisSelector;
import com.sunflower.reputationrisk.event.risk.feature.MetricTrendCalculator;
import com.sunflower.reputationrisk.event.risk.fingerprint.RiskInputFingerprintCalculator;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentInput.*;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentResult;
import com.sunflower.reputationrisk.event.risk.model.EventRiskAssessmentResult.*;
import com.sunflower.reputationrisk.event.risk.model.RiskAssessmentTypes.*;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

/** Pure deterministic M4-B2 engine. It has no persistence, Spring, clock, or network dependency. */
public final class EventRiskScoringEngine {
    private static final BigDecimal ZERO = BigDecimal.ZERO, ONE = BigDecimal.ONE, HUNDRED = new BigDecimal("100");
    private final EventRiskScoringPolicy policy; private final AnalysisSelector selector; private final MetricTrendCalculator trendCalculator;
    private final RiskLevelResolver levels; private final RiskInputFingerprintCalculator fingerprints;
    public EventRiskScoringEngine() { this(EventRiskScoringPolicy.eventRiskRuleV1(), new AnalysisSelector(), new MetricTrendCalculator(), new RiskLevelResolver(), new RiskInputFingerprintCalculator(EventRiskScoringPolicy.eventRiskRuleV1())); }
    public EventRiskScoringEngine(EventRiskScoringPolicy policy) { this(policy, new AnalysisSelector(), new MetricTrendCalculator(), new RiskLevelResolver(), new RiskInputFingerprintCalculator(policy)); }
    public EventRiskScoringEngine(EventRiskScoringPolicy policy, AnalysisSelector selector, MetricTrendCalculator trendCalculator, RiskLevelResolver levels, RiskInputFingerprintCalculator fingerprints) {
        this.policy=policy; this.selector=selector; this.trendCalculator=trendCalculator; this.levels=levels; this.fingerprints=fingerprints;
    }
    public EventRiskAssessmentResult assess(EventRiskAssessmentInput input) {
        List<PrimaryContentMember> members = input.primaryMembers().stream().filter(value -> !value.publishedAt().isAfter(input.assessmentTime()) && !value.recordedAt().isAfter(input.assessmentTime()))
                .sorted(Comparator.comparingLong(PrimaryContentMember::contentId).thenComparingLong(PrimaryContentMember::relationId)).toList();
        Set<Long> memberIds = members.stream().map(PrimaryContentMember::contentId).collect(Collectors.toCollection(TreeSet::new));
        Map<Long, AnalysisSelector.SelectedAnalysis> analyses = selector.select(memberIds, input.analysisCandidates(), input.assessmentTime());
        MetricTrendCalculator.MetricTrend metricTrend = trendCalculator.calculate(memberIds, input.metricSnapshots(), input.assessmentTime(), policy);
        List<Factor> current = currentFactors(input, members, analyses, metricTrend);
        List<Factor> potential = potentialFactors(input, members, analyses, metricTrend);
        DimensionScore currentScore = score(current); DimensionScore potentialScore = score(potential);
        Completeness completeness = completeness(members, analyses, input, currentScore.availableWeight(), potentialScore.availableWeight());
        AnalysisSource source = source(analyses.values());
        BigDecimal confidence = confidence(completeness, analyses.values(), metricTrend);
        Trend trend = toTrend(metricTrend);
        BigDecimal probability = probability(potentialScore.score(), potential, metricTrend);
        List<RiskFactorContribution> contributions = contributions(current, currentScore.availableWeight(), potential, potentialScore.availableWeight());
        List<RiskEvidence> evidence = evidence(input, members, analyses, metricTrend);
        Map<String,Object> snapshot = snapshot(members, analyses, metricTrend, current, potential, completeness);
        AssessmentStatus status = completeness.overall().compareTo(policy.completenessCap()) >= 0 ? AssessmentStatus.SUCCESS : AssessmentStatus.PARTIAL;
        List<String> degradation = degradation(current, potential, metricTrend, source, semanticDisposition(analyses));
        return new EventRiskAssessmentResult(input.eventId(), input.assessmentTime(), input.assessmentKey(), input.ruleVersion(), fingerprints.calculate(input), status,
                new RiskScore(currentScore.score(), levels.resolve(currentScore.score()), currentScore.availableWeight(), null),
                new RiskScore(potentialScore.score(), levels.resolve(potentialScore.score()), potentialScore.availableWeight(), probability), trend,
                confidence, completeness, source, contributions, evidence, snapshot, degradation);
    }

    private List<Factor> currentFactors(EventRiskAssessmentInput input, List<PrimaryContentMember> members, Map<Long, AnalysisSelector.SelectedAnalysis> analyses, MetricTrendCalculator.MetricTrend trend) {
        List<Factor> result = new ArrayList<>();
        SemanticDisposition disposition = semanticDisposition(analyses);
        result.add(new Factor("CONTENT_SENSITIVITY", FactorDimension.CURRENT, weight(policy.currentWeights(), "CONTENT_SENSITIVITY"), contentSensitivity(analyses), "selected content_analysis", disposition.reason()));
        result.add(new Factor("CURRENT_HEAT", FactorDimension.CURRENT, weight(policy.currentWeights(), "CURRENT_HEAT"), riskGated(currentHeat(members, input), disposition), "latest metric_snapshot before assessmentTime", disposition.reason()));
        result.add(new Factor("IMPACT_SCOPE", FactorDimension.CURRENT, weight(policy.currentWeights(), "IMPACT_SCOPE"), riskGated(impactScope(members, input), disposition), "PRIMARY_CONTENT/platform/propagation", disposition.reason()));
        result.add(new Factor("PUBLISHER_INFLUENCE", FactorDimension.CURRENT, weight(policy.currentWeights(), "PUBLISHER_INFLUENCE"), riskGated(publisherInfluence(members, input.assessmentTime()), disposition), "publisher_account", disposition.reason()));
        result.add(new Factor("EVIDENCE_RELIABILITY", FactorDimension.CURRENT, weight(policy.currentWeights(), "EVIDENCE_RELIABILITY"), null, "unavailable", "SEMANTIC_EVIDENCE_RELIABILITY_NOT_PERSISTED"));
        return result;
    }
    private List<Factor> potentialFactors(EventRiskAssessmentInput input, List<PrimaryContentMember> members, Map<Long, AnalysisSelector.SelectedAnalysis> analyses, MetricTrendCalculator.MetricTrend trend) {
        List<Factor> result = new ArrayList<>();
        SemanticDisposition disposition = semanticDisposition(analyses);
        BigDecimal growth = trend.growthPerHour() == null ? null : clamp(trend.growthPerHour().divide(new BigDecimal("2"), 8, RoundingMode.HALF_UP).multiply(HUNDRED));
        result.add(new Factor("ENGAGEMENT_GROWTH", FactorDimension.POTENTIAL, weight(policy.potentialWeights(), "ENGAGEMENT_GROWTH"), riskGated(growth, disposition), "event metric_snapshot growth per hour", disposition.reason() == null ? trend.insufficientDataReason() : disposition.reason()));
        result.add(new Factor("CROSS_PLATFORM_SPREAD", FactorDimension.POTENTIAL, weight(policy.potentialWeights(), "CROSS_PLATFORM_SPREAD"), riskGated(crossPlatform(members, input), disposition), "PRIMARY_CONTENT platforms and observable propagation", disposition.reason()));
        result.add(new Factor("MEDIA_KOL_INVOLVEMENT", FactorDimension.POTENTIAL, weight(policy.potentialWeights(), "MEDIA_KOL_INVOLVEMENT"), riskGated(mediaKol(members, analyses, input.assessmentTime()), disposition), "publisher_account and selected content_analysis", disposition.reason()));
        result.add(new Factor("HISTORICAL_SIMILARITY", FactorDimension.POTENTIAL, weight(policy.potentialWeights(), "HISTORICAL_SIMILARITY"), null, "unavailable", "NO_CASE_LIBRARY_OR_SIMILARITY_INDEX"));
        result.add(new Factor("SENTIMENT_ESCALATION", FactorDimension.POTENTIAL, weight(policy.potentialWeights(), "SENTIMENT_ESCALATION"), riskGated(sentimentEscalation(members, analyses), disposition), "selected content_analysis sentiment by publication window", disposition.reason()));
        return result;
    }
    private BigDecimal contentSensitivity(Map<Long, AnalysisSelector.SelectedAnalysis> selected) {
        BigDecimal numerator=ZERO, denominator=ZERO; Set<String> riskTypes = new TreeSet<>();
        for (AnalysisSelector.SelectedAnalysis item : selected.values()) {
            ContentAnalysisCandidate value=item.value(); BigDecimal base = value.currentRiskScore()==null ? levelScore(value.currentRiskLevel()) : clamp(value.currentRiskScore());
            BigDecimal confidence = unit(value.confidence()); if (base == null || confidence == null) continue;
            numerator=numerator.add(base.multiply(confidence)); denominator=denominator.add(confidence); value.riskTypeCodes().stream().filter(code -> code != null && !code.isBlank()).forEach(riskTypes::add);
        }
        return denominator.signum()==0 ? null : clamp(numerator.divide(denominator,8,RoundingMode.HALF_UP).add(BigDecimal.valueOf(Math.min(15, riskTypes.size()*5L))));
    }
    /**
     * Reach is not itself a reputational incident. A risk signal must represent a material
     * share of the event's selected analyses before reach can amplify it. Rule fallbacks count
     * less than successful LLM analyses, preventing one noisy fallback from reclassifying an
     * otherwise positive or irrelevant event.
     */
    private SemanticDisposition semanticDisposition(Map<Long, AnalysisSelector.SelectedAnalysis> selected) {
        if (selected.isEmpty()) return new SemanticDisposition(false, "NO_VALID_CONTENT_ANALYSIS");
        BigDecimal signalWeight = ZERO, observedWeight = ZERO;
        for (AnalysisSelector.SelectedAnalysis analysis : selected.values()) {
            BigDecimal weight = analysis.source() == AnalysisSource.LLM_SUCCESS ? ONE : new BigDecimal("0.60");
            observedWeight = observedWeight.add(weight);
            ContentAnalysisCandidate value = analysis.value();
            if ("NEGATIVE".equals(value.sentimentCode()) || value.riskTypeCodes().stream().anyMatch(code -> code != null && !code.isBlank())) signalWeight = signalWeight.add(weight);
        }
        boolean riskEligible = observedWeight.signum() > 0 && signalWeight.divide(observedWeight, 8, RoundingMode.HALF_UP).compareTo(policy.riskSignalCoverageThreshold()) >= 0;
        return riskEligible ? new SemanticDisposition(true, null) : new SemanticDisposition(false, "NON_DISPOSAL_POSITIVE_OR_IRRELEVANT_CONTENT");
    }
    private BigDecimal riskGated(BigDecimal rawScore, SemanticDisposition disposition) {
        if (rawScore == null) return null;
        return disposition.riskEligible() ? rawScore : ZERO;
    }
    private BigDecimal currentHeat(List<PrimaryContentMember> members, EventRiskAssessmentInput input) {
        Set<Long> ids=members.stream().map(PrimaryContentMember::contentId).collect(Collectors.toSet()); long engagement=0; boolean found=false;
        for (Long id:ids) { MetricSnapshotInput latest=input.metricSnapshots().stream().filter(value -> value.contentId()==id && !value.snapshotAt().isAfter(input.assessmentTime()) && value.engagement()>=0).max(Comparator.comparing(MetricSnapshotInput::snapshotAt).thenComparingLong(MetricSnapshotInput::snapshotId)).orElse(null); if(latest!=null){engagement+=latest.engagement();found=true;} }
        return !found ? null : BigDecimal.valueOf(100d*Math.log1p(engagement)/Math.log(1001d)).min(HUNDRED);
    }
    private BigDecimal impactScope(List<PrimaryContentMember> members, EventRiskAssessmentInput input) {
        if(members.isEmpty()) return null; List<WeightedValue> values=new ArrayList<>();
        values.add(new WeightedValue(BigDecimal.valueOf(Math.min(members.size()/5d,1d)*100d),new BigDecimal("0.40")));
        values.add(new WeightedValue(BigDecimal.valueOf(Math.min(members.stream().map(PrimaryContentMember::platformCode).distinct().count()/3d,1d)*100d),new BigDecimal("0.30")));
        if(input.propagationSourceObserved()){ Set<Long> ids=members.stream().map(PrimaryContentMember::contentId).collect(Collectors.toSet()); long edges=input.propagationRelations().stream().filter(value -> !value.relatedAt().isAfter(input.assessmentTime()) && (ids.contains(value.sourceContentId())||ids.contains(value.targetContentId()))).map(PropagationRelationInput::relationId).distinct().count(); values.add(new WeightedValue(BigDecimal.valueOf(Math.min(edges/10d,1d)*100d),new BigDecimal("0.30"))); }
        return weighted(values);
    }
    private BigDecimal publisherInfluence(List<PrimaryContentMember> members, LocalDateTime time) {
        List<BigDecimal> values=new ArrayList<>();
        for(PrimaryContentMember member:members) { PublisherInput publisher=member.publisher(); if(publisher==null||publisher.recordedAt().isAfter(time))continue; List<WeightedValue> parts=new ArrayList<>(); if(publisher.followerCount()!=null&&publisher.followerCount()>=0) parts.add(new WeightedValue(BigDecimal.valueOf(100d*Math.min(1d,Math.log1p(publisher.followerCount())/Math.log1p(1_000_000d))),new BigDecimal("0.70"))); if(publisher.publisherTypeCode()!=null&&!publisher.publisherTypeCode().isBlank()) parts.add(new WeightedValue(typeScore(publisher.publisherTypeCode(),publisher.verified()),new BigDecimal("0.30"))); BigDecimal value=weighted(parts);if(value!=null)values.add(value); }
        return average(values);
    }
    private BigDecimal crossPlatform(List<PrimaryContentMember> members, EventRiskAssessmentInput input) {
        if(members.isEmpty())return null; Map<Long,String> platforms=members.stream().collect(Collectors.toMap(PrimaryContentMember::contentId,PrimaryContentMember::platformCode,(a,b)->a,TreeMap::new)); boolean cross=input.propagationSourceObserved()&&input.propagationRelations().stream().anyMatch(value -> !value.relatedAt().isAfter(input.assessmentTime())&&platforms.containsKey(value.sourceContentId())&&platforms.containsKey(value.targetContentId())&&!platforms.get(value.sourceContentId()).equals(platforms.get(value.targetContentId()))); return BigDecimal.valueOf(Math.min(100d,50d*(platforms.values().stream().distinct().count()-1)+(cross?50d:0d)));
    }
    private BigDecimal mediaKol(List<PrimaryContentMember> members, Map<Long, AnalysisSelector.SelectedAnalysis> selected, LocalDateTime time) {
        if(members.isEmpty())return null; int involved=0; BigDecimal max=null; boolean observable=false;
        for(PrimaryContentMember member:members){boolean hit=false; PublisherInput publisher=member.publisher();if(publisher!=null&&!publisher.recordedAt().isAfter(time)){observable=true;BigDecimal score=typeScore(publisher.publisherTypeCode(),publisher.verified());if(isMediaType(publisher.publisherTypeCode())||publisher.verified()){hit=true;max=max==null?score:max.max(score);}}AnalysisSelector.SelectedAnalysis analysis=selected.get(member.contentId());if(analysis!=null&&Boolean.TRUE.equals(analysis.value().mediaInvolved())){observable=true;hit=true;max=max==null?HUNDRED:max.max(HUNDRED);}if(hit)involved++;}
        return !observable?null:BigDecimal.valueOf(Math.max(100d*involved/members.size(),max==null?0d:max.doubleValue()));
    }
    private BigDecimal sentimentEscalation(List<PrimaryContentMember> members, Map<Long, AnalysisSelector.SelectedAnalysis> selected) {
        List<PrimaryContentMember> with=members.stream().filter(member->selected.containsKey(member.contentId())).sorted(Comparator.comparing(PrimaryContentMember::publishedAt).thenComparingLong(PrimaryContentMember::contentId)).toList();if(with.size()<2)return null; LocalDateTime split=with.get(with.size()/2).publishedAt(); List<AnalysisSelector.SelectedAnalysis> early=with.stream().filter(member->member.publishedAt().isBefore(split)).map(member->selected.get(member.contentId())).toList();List<AnalysisSelector.SelectedAnalysis> late=with.stream().filter(member->!member.publishedAt().isBefore(split)).map(member->selected.get(member.contentId())).toList();if(early.isEmpty()||late.isEmpty())return null;return clamp(BigDecimal.valueOf((negativeRate(late)-negativeRate(early))*100d).max(ZERO));
    }
    private double negativeRate(List<AnalysisSelector.SelectedAnalysis> values){return values.stream().filter(value->"NEGATIVE".equals(value.value().sentimentCode())).count()/(double)values.size();}
    private DimensionScore score(List<Factor> factors){List<WeightedValue> available=factors.stream().filter(value->value.score()!=null).map(value->new WeightedValue(value.score(),value.weight())).toList();BigDecimal weight=available.stream().map(WeightedValue::weight).reduce(ZERO,BigDecimal::add);return new DimensionScore(weight.signum()==0?null:weighted(available),weight);}
    private Completeness completeness(List<PrimaryContentMember> members, Map<Long,AnalysisSelector.SelectedAnalysis> selected, EventRiskAssessmentInput input, BigDecimal current, BigDecimal potential){if(members.isEmpty())return new Completeness(ZERO,ZERO,ZERO,ZERO,input.propagationSourceObserved()?ONE:ZERO,ZERO);Set<Long> ids=members.stream().map(PrimaryContentMember::contentId).collect(Collectors.toSet());BigDecimal analyses=ratio(selected.size(),members.size());BigDecimal metrics=ratio(input.metricSnapshots().stream().filter(value->ids.contains(value.contentId())&&!value.snapshotAt().isAfter(input.assessmentTime())&&value.engagement()>=0).map(MetricSnapshotInput::contentId).distinct().count(),members.size());BigDecimal publishers=ratio(members.stream().filter(value->value.publisher()!=null&&!value.publisher().recordedAt().isAfter(input.assessmentTime())).count(),members.size());BigDecimal propagation=input.propagationSourceObserved()?ONE:ZERO;BigDecimal overall=current.add(potential).divide(new BigDecimal("2"),8,RoundingMode.HALF_UP).min(policy.completenessCap());return new Completeness(overall,analyses,metrics,publishers,propagation,ZERO);}
    private BigDecimal confidence(Completeness complete, Collection<AnalysisSelector.SelectedAnalysis> selected, MetricTrendCalculator.MetricTrend trend){List<BigDecimal> values=selected.stream().map(value->{BigDecimal c=unit(value.value().confidence());return c==null?null:(value.source()==AnalysisSource.RULE_FALLBACK?c.multiply(new BigDecimal("0.70")):c);}).filter(Objects::nonNull).toList();BigDecimal reliability=average(values);if(reliability==null)reliability=ZERO;BigDecimal confidence=complete.overall().multiply(new BigDecimal("0.65")).add(reliability.multiply(new BigDecimal("0.35")));if(trend.points().size()<2)confidence=confidence.multiply(new BigDecimal("0.80"));if(trend.counterResetDetected())confidence=confidence.multiply(new BigDecimal("0.80"));return unit(confidence);}
    private BigDecimal probability(BigDecimal potentialScore,List<Factor> potential,MetricTrendCalculator.MetricTrend trend){List<WeightedValue> terms=new ArrayList<>();if(potentialScore!=null)terms.add(new WeightedValue(potentialScore.divide(HUNDRED,8,RoundingMode.HALF_UP),new BigDecimal("0.60")));Factor growth=potential.stream().filter(value->value.code().equals("ENGAGEMENT_GROWTH")).findFirst().orElseThrow();if(growth.score()!=null)terms.add(new WeightedValue(growth.score().divide(HUNDRED,8,RoundingMode.HALF_UP),new BigDecimal("0.25")));if(trend.acceleration()!=null)terms.add(new WeightedValue(unit(trend.acceleration().max(ZERO)),new BigDecimal("0.15")));return terms.isEmpty()?null:unit(weighted(terms));}
    private Trend toTrend(MetricTrendCalculator.MetricTrend source){LocalDateTime from=source.points().isEmpty()?null:source.points().getFirst().at(),to=source.points().isEmpty()?null:source.points().getLast().at();BigDecimal hours=from==null?null:BigDecimal.valueOf(Duration.between(from,to).toSeconds()).divide(new BigDecimal("3600"),4,RoundingMode.HALF_UP);return new Trend(source.direction(),from,to,source.points().size(),hours,source.growthRate(),source.growthPerHour(),source.acceleration(),source.insufficientDataReason(),source.counterResetDetected());}
    private List<RiskFactorContribution> contributions(List<Factor> current,BigDecimal currentWeight,List<Factor> potential,BigDecimal potentialWeight){List<RiskFactorContribution> result=new ArrayList<>();addContributions(result,current,currentWeight);addContributions(result,potential,potentialWeight);return List.copyOf(result);}
    private void addContributions(List<RiskFactorContribution> output,List<Factor> factors,BigDecimal available){for(Factor factor:factors){BigDecimal normalized=factor.score()==null||available.signum()==0?null:factor.weight().divide(available,8,RoundingMode.HALF_UP);BigDecimal weighted=normalized==null?null:factor.score().multiply(normalized).setScale(4,RoundingMode.HALF_UP);output.add(new RiskFactorContribution(factor.code(),factor.dimension(),factor.weight(),factor.score()!=null,normalized,factor.score(),weighted,factor.source(),factor.reason()));}}
    private List<RiskEvidence> evidence(EventRiskAssessmentInput input,List<PrimaryContentMember> members,Map<Long,AnalysisSelector.SelectedAnalysis> selected,MetricTrendCalculator.MetricTrend trend){List<RiskEvidence> out=new ArrayList<>();for(PrimaryContentMember member:members){out.add(new RiskEvidence(EvidenceType.EVENT_MEMBER,"event_content_relation",String.valueOf(member.relationId()),member.recordedAt(),List.of("IMPACT_SCOPE","CROSS_PLATFORM_SPREAD"),"PRIMARY_CONTENT member"));if(member.publisher()!=null&&!member.publisher().recordedAt().isAfter(input.assessmentTime()))out.add(new RiskEvidence(EvidenceType.PUBLISHER_ACCOUNT,"publisher_account",String.valueOf(member.publisher().publisherId()),member.publisher().recordedAt(),List.of("PUBLISHER_INFLUENCE","MEDIA_KOL_INVOLVEMENT"),"member publisher metadata"));AnalysisSelector.SelectedAnalysis analysis=selected.get(member.contentId());if(analysis!=null)out.add(new RiskEvidence(EvidenceType.CONTENT_ANALYSIS,"content_analysis",String.valueOf(analysis.value().analysisId()),analysis.value().analyzedAt(),List.of("CONTENT_SENSITIVITY","SENTIMENT_ESCALATION"),"selected "+analysis.source()+" analysis"));}for(MetricSnapshotInput metric:input.metricSnapshots())if(!metric.snapshotAt().isAfter(input.assessmentTime())&&members.stream().anyMatch(member->member.contentId()==metric.contentId()))out.add(new RiskEvidence(EvidenceType.METRIC_SNAPSHOT,"metric_snapshot",String.valueOf(metric.snapshotId()),metric.snapshotAt(),List.of("CURRENT_HEAT","ENGAGEMENT_GROWTH"),"event metric input"));for(PropagationRelationInput edge:input.propagationRelations())if(!edge.relatedAt().isAfter(input.assessmentTime()))out.add(new RiskEvidence(EvidenceType.PROPAGATION_RELATION,"content_propagation_relation",String.valueOf(edge.relationId()),edge.relatedAt(),List.of("IMPACT_SCOPE","CROSS_PLATFORM_SPREAD"),"observable propagation relation"));out.sort(Comparator.comparing((RiskEvidence value)->value.evidenceType().name()).thenComparing(RiskEvidence::referenceId));return List.copyOf(out);}
    private Map<String,Object> snapshot(List<PrimaryContentMember> members,Map<Long,AnalysisSelector.SelectedAnalysis> selected,MetricTrendCalculator.MetricTrend trend,List<Factor> current,List<Factor> potential,Completeness completeness){Map<String,Object> map=new TreeMap<>();map.put("primaryContentIds",members.stream().map(PrimaryContentMember::contentId).toList());map.put("selectedAnalysisIds",selected.entrySet().stream().map(value->Map.of("contentId",value.getKey(),"analysisId",value.getValue().value().analysisId(),"source",value.getValue().source().name())).toList());map.put("metricTimePoints",trend.points().stream().map(value->Map.of("at",value.at().toString(),"engagement",value.value())).toList());map.put("counterResetDetected",trend.counterResetDetected());map.put("currentFactors",factorSnapshot(current));map.put("potentialFactors",factorSnapshot(potential));map.put("completeness",Map.of("contentAnalysis",completeness.contentAnalysis(),"metrics",completeness.metrics(),"publisher",completeness.publisherInfluence(),"propagation",completeness.propagation(),"historicalSimilarity",completeness.historicalSimilarity()));return Map.copyOf(map);}
    private List<Map<String,Object>> factorSnapshot(List<Factor> factors){return factors.stream().map(value->{Map<String,Object> map=new TreeMap<>();map.put("available",value.score()!=null);map.put("code",value.code());map.put("reason",value.reason());map.put("score",value.score());map.put("weight",value.weight());return map;}).toList();}
    private List<String> degradation(List<Factor> current,List<Factor> potential,MetricTrendCalculator.MetricTrend trend,AnalysisSource source,SemanticDisposition disposition){List<String> values=new ArrayList<>();if(source==AnalysisSource.RULE_FALLBACK||source==AnalysisSource.MIXED||source==AnalysisSource.UNAVAILABLE)values.add("ANALYSIS_SOURCE_"+source);if(!disposition.riskEligible())values.add(disposition.reason());current.stream().filter(value->value.score()==null).forEach(value->values.add(value.code()+":"+value.reason()));potential.stream().filter(value->value.score()==null).forEach(value->values.add(value.code()+":"+value.reason()));if(trend.insufficientDataReason()!=null)values.add("TREND:"+trend.insufficientDataReason());return List.copyOf(values);}
    private AnalysisSource source(Collection<AnalysisSelector.SelectedAnalysis> selected){if(selected.isEmpty())return AnalysisSource.UNAVAILABLE;boolean llm=selected.stream().anyMatch(value->value.source()==AnalysisSource.LLM_SUCCESS),rule=selected.stream().anyMatch(value->value.source()==AnalysisSource.RULE_FALLBACK);return llm&&rule?AnalysisSource.MIXED:llm?AnalysisSource.LLM_SUCCESS:AnalysisSource.RULE_FALLBACK;}
    private BigDecimal levelScore(String level){if(level==null)return null;return switch(level){case "LOW"->new BigDecimal("25");case "MEDIUM"->new BigDecimal("50");case "HIGH"->new BigDecimal("75");case "CRITICAL"->HUNDRED;default->null;};}
    private BigDecimal typeScore(String type,boolean verified){if(type==null||type.isBlank())return null;if(Set.of("KOL","JOURNALIST","MEDIA_ORGANIZATION").contains(type))return HUNDRED;if(Set.of("VERIFIED_INDIVIDUAL","INDUSTRY_EXPERT","LEGAL_PROFESSIONAL").contains(type)||verified)return new BigDecimal("75");return new BigDecimal("35");}
    private boolean isMediaType(String type){return Set.of("KOL","JOURNALIST","MEDIA_ORGANIZATION").contains(type);}
    private BigDecimal weighted(List<WeightedValue> values){if(values.isEmpty())return null;BigDecimal weight=values.stream().map(WeightedValue::weight).reduce(ZERO,BigDecimal::add);return weight.signum()==0?null:clamp(values.stream().map(value->value.score().multiply(value.weight())).reduce(ZERO,BigDecimal::add).divide(weight,8,RoundingMode.HALF_UP));}
    private BigDecimal average(List<BigDecimal> values){return values.isEmpty()?null:values.stream().reduce(ZERO,BigDecimal::add).divide(BigDecimal.valueOf(values.size()),8,RoundingMode.HALF_UP);}
    private BigDecimal ratio(long numerator,long denominator){return denominator==0?ZERO:BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator),8,RoundingMode.HALF_UP);}
    private BigDecimal unit(BigDecimal value){return value==null?null:value.max(ZERO).min(ONE).setScale(4,RoundingMode.HALF_UP);}
    private BigDecimal clamp(BigDecimal value){return value==null?null:value.max(ZERO).min(HUNDRED).setScale(4,RoundingMode.HALF_UP);}
    private BigDecimal weight(Map<String,BigDecimal> values,String key){return values.get(key);}
    private record Factor(String code,FactorDimension dimension,BigDecimal weight,BigDecimal score,String source,String reason) { }
    private record WeightedValue(BigDecimal score,BigDecimal weight) { }
    private record DimensionScore(BigDecimal score,BigDecimal availableWeight) { }
    private record SemanticDisposition(boolean riskEligible,String reason) { }
}
