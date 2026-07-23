package com.sunflower.reputationrisk.event.trend;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Profile({"local","mock-local"})
public class TrendPredictionService {
    private final TrendPredictionRepository repository; private final EventHourlyAggregationService aggregation;
    private final TrendPredictionEngine engine; private final TrendPredictionProperties properties; private final ObjectMapper json;
    public TrendPredictionService(TrendPredictionRepository repository,EventHourlyAggregationService aggregation,TrendPredictionEngine engine,TrendPredictionProperties properties,ObjectMapper json){this.repository=repository;this.aggregation=aggregation;this.engine=engine;this.properties=properties;this.json=json;}

    public Map<String,Object> timeline(String eventCode,String fromValue,String toValue,String granularity){
        if(granularity!=null&&!granularity.isBlank()&&!"HOUR".equals(granularity))throw new IllegalArgumentException("granularity 首版仅支持 HOUR");
        TrendPredictionRepository.EventRef event=requireEvent(eventCode);TrendPredictionRepository.TimeRange available=repository.snapshotRange(event.id(),LocalDateTime.now(ZoneOffset.UTC));
        LocalDateTime to=toValue==null?(available==null||available.end()==null?LocalDateTime.now(ZoneOffset.UTC):available.end()):parse(toValue);
        LocalDateTime from=fromValue==null?to.minusHours(72):parse(fromValue);if(from.isAfter(to))throw new IllegalArgumentException("from 不能晚于 to");
        List<HourlyMetricPoint> points=repository.timeline(event.id(),from,to);TrendPredictionRepository.TimeRange snapshots=repository.snapshotRange(event.id(),to);
        Map<String,Object> response=new LinkedHashMap<>();response.put("eventCode",eventCode);response.put("dataStartTime",points.isEmpty()?null:points.getFirst().time());response.put("dataEndTime",points.isEmpty()?null:points.getLast().time());
        response.put("lastUpdatedAt",points.isEmpty()?(snapshots==null?null:snapshots.end()):points.getLast().time());response.put("dataCompleteness",points.stream().mapToDouble(HourlyMetricPoint::dataCompleteness).average().orElse(0));
        response.put("points",points.stream().map(this::publicPoint).toList());return response;
    }

    public Map<String,Object> latest(String eventCode){TrendPredictionRepository.EventRef event=requireEvent(eventCode);Map<String,Object> row=repository.latestPrediction(event.id());if(row==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"当前事件尚无趋势预测");return publicPrediction(eventCode,row);}

    @Transactional
    public Map<String,Object> recalculate(String eventCode,String operator,boolean automatic){
        TrendPredictionRepository.EventRef event=requireEvent(eventCode);LocalDateTime predictionTime=LocalDateTime.now(ZoneOffset.UTC);
        aggregation.aggregate(eventCode,predictionTime);TrendPredictionRepository.TimeRange range=repository.snapshotRange(event.id(),predictionTime);
        LocalDateTime dataEnd=range==null?null:range.end();LocalDateTime previous=repository.latestPredictionDataEnd(event.id());
        if(automatic&&dataEnd!=null&&dataEnd.equals(previous)){Map<String,Object> existing=repository.latestPrediction(event.id());return existing==null?Map.of():publicPrediction(eventCode,existing);}
        LocalDateTime timelineEnd=dataEnd==null?predictionTime:dataEnd.truncatedTo(java.time.temporal.ChronoUnit.HOURS);
        LocalDateTime timelineStart=timelineEnd.minusHours(Math.max(6,properties.getDefaultWindowHours()*3L));
        List<HourlyMetricPoint> points=repository.timeline(event.id(),timelineStart,timelineEnd);
        TrendPredictionDecision decision=engine.predict(points,event.potentialRiskLevel());
        String id=repository.insertPrediction(event.id(),predictionTime,properties.getDefaultWindowHours(),decision,write(decision.features()),write(decision.reasons()),properties.getRuleVersion());
        if(!automatic)repository.audit(event.id(),operator,id);
        return publicPrediction(eventCode,repository.latestPrediction(event.id()));
    }

    List<String> automaticCandidates(){return repository.automaticCandidates();}
    @Transactional
    int aggregateOnly(String eventCode){return aggregation.aggregate(eventCode,LocalDateTime.now(ZoneOffset.UTC));}
    private Map<String,Object> publicPoint(HourlyMetricPoint point){return Map.ofEntries(Map.entry("time",point.time()),Map.entry("likeCount",point.likeCount()),Map.entry("commentCount",point.commentCount()),Map.entry("shareCount",point.shareCount()),Map.entry("viewCount",point.viewCount()),Map.entry("contentCount",point.contentCount()),Map.entry("newContentCount",point.newContentCount()),Map.entry("platformCount",point.platformCount()),Map.entry("negativeRatio",point.negativeRatio()),Map.entry("mediaCount",point.mediaCount()),Map.entry("kolCount",point.kolCount()));}
    private Map<String,Object> publicPrediction(String eventCode,Map<String,Object> row){Map<String,Object> out=new LinkedHashMap<>();out.put("eventCode",eventCode);out.put("trendDirection",text(row,"trend_direction"));out.put("escalationProbability",number(row,"escalation_probability"));out.put("predictionConfidence",number(row,"prediction_confidence"));out.put("predictionWindowHours",integer(row,"prediction_window_hours"));out.put("predictedReasons",readList(row.get("predicted_reasons_json")));out.put("predictionTime",time(row,"prediction_time"));out.put("dataStartTime",time(row,"data_start_time"));out.put("dataEndTime",time(row,"data_end_time"));out.put("snapshotCount",integer(row,"snapshot_count"));out.put("ruleVersion",text(row,"rule_version"));out.put("dataCompleteness",number(row,"data_completeness"));out.put("insufficientDataReason",text(row,"insufficient_data_reason"));return out;}
    private TrendPredictionRepository.EventRef requireEvent(String code){TrendPredictionRepository.EventRef event=repository.event(code);if(event==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"事件不存在");return event;}
    private LocalDateTime parse(String value){try{return OffsetDateTime.parse(value).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();}catch(Exception ignored){try{return LocalDateTime.parse(value);}catch(Exception ex){throw new IllegalArgumentException("时间参数必须为 ISO-8601 格式",ex);}}}
    private String write(Object value){try{return json.writeValueAsString(value);}catch(JsonProcessingException ex){throw new IllegalStateException("趋势特征序列化失败",ex);}}
    private List<String> readList(Object value){if(value==null)return List.of();try{return json.readValue(String.valueOf(value),new TypeReference<>(){});}catch(JsonProcessingException ex){throw new IllegalStateException("预测原因数据损坏",ex);}}
    private static String text(Map<String,Object> row,String key){Object value=row.get(key);return value==null?null:String.valueOf(value);}
    private static Integer integer(Map<String,Object> row,String key){Object value=row.get(key);return value instanceof Number n?n.intValue():null;}
    private static Double number(Map<String,Object> row,String key){Object value=row.get(key);return value instanceof Number n?n.doubleValue():value instanceof BigDecimal b?b.doubleValue():null;}
    private static LocalDateTime time(Map<String,Object> row,String key){Object value=row.get(key);return value instanceof Timestamp t?t.toLocalDateTime():value instanceof LocalDateTime t?t:null;}
}
