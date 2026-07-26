package com.sunflower.reputationrisk.event.trend;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Profile({"local","mock-local"})
public class EventHourlyAggregationService {
    private final TrendPredictionRepository repository;
    public EventHourlyAggregationService(TrendPredictionRepository repository){this.repository=repository;}

    @Transactional
    public int aggregate(String eventCode, LocalDateTime cutoff) {
        TrendPredictionRepository.EventRef event=requireEvent(eventCode);
        TrendPredictionRepository.TimeRange range=repository.snapshotRange(event.id(),cutoff);
        if(range==null||range.start()==null||range.end()==null)return 0;
        LocalDateTime start=range.start().truncatedTo(ChronoUnit.HOURS); LocalDateTime end=range.end().truncatedTo(ChronoUnit.HOURS);
        List<TrendPredictionRepository.ContentSnapshot> rows=repository.contentSnapshots(event.id(),cutoff);
        Map<Long,List<TrendPredictionRepository.ContentSnapshot>> byContent=new LinkedHashMap<>();
        rows.forEach(row->byContent.computeIfAbsent(row.contentId(),key->new ArrayList<>()).add(row));
        int count=0;
        for(LocalDateTime bucket=start;!bucket.isAfter(end);bucket=bucket.plusHours(1)){
            LocalDateTime bucketEnd=bucket.plusHours(1).minusNanos(1);long likes=0,comments=0,shares=0,views=0;int contentCount=0,newContent=0,negative=0,media=0,kol=0;boolean simulated=false;String version=event.dataVersion();Set<Long> platforms=new LinkedHashSet<>();
            for(List<TrendPredictionRepository.ContentSnapshot> contentRows:byContent.values()){
                TrendPredictionRepository.ContentSnapshot metadata=contentRows.getFirst();
                if(metadata.publishedAt()!=null&&metadata.publishedAt().isAfter(bucketEnd))continue;
                TrendPredictionRepository.ContentSnapshot latest=null;
                for(TrendPredictionRepository.ContentSnapshot row:contentRows)if(row.snapshotAt()!=null&&!row.snapshotAt().isAfter(bucketEnd))latest=row;
                if(latest==null)continue;
                contentCount++;platforms.add(latest.platformId());likes+=n(latest.likeCount());comments+=n(latest.commentCount());shares+=n(latest.shareCount());views+=n(latest.viewCount());
                if(latest.publishedAt()!=null&&!latest.publishedAt().isBefore(bucket)&&latest.publishedAt().isBefore(bucket.plusHours(1)))newContent++;
                if("NEGATIVE".equals(latest.sentiment()))negative++;
                if(latest.mediaReport()||isMediaPublisher(latest.publisherType()))media++;
                if(isKeyOpinionPublisher(latest.publisherType())||latest.followerCount()>=100_000)kol++;
                simulated|=latest.opinionSimulated()||latest.snapshotSimulated();if(latest.snapshotVersion()!=null)version=latest.snapshotVersion();
            }
            int eligible=(int)byContent.values().stream().map(List::getFirst).filter(row->row.publishedAt()==null||!row.publishedAt().isAfter(bucketEnd)).count();
            double completeness=eligible==0?0:(double)contentCount/eligible;double negativeRatio=contentCount==0?0:(double)negative/contentCount;
            HourlyMetricPoint point=new HourlyMetricPoint(bucket,likes,comments,shares,views,contentCount,newContent,platforms.size(),negativeRatio,media,kol,platforms.size()>1,completeness,simulated,version);
            repository.upsertHourly(event.id(),point,negative);count++;
        }
        return count;
    }
    private TrendPredictionRepository.EventRef requireEvent(String code){TrendPredictionRepository.EventRef event=repository.event(code);if(event==null)throw new IllegalArgumentException("事件不存在："+code);return event;}
    private long n(Long value){return value==null?0:value;}
    private boolean isMediaPublisher(String publisherType){return "MEDIA_ORGANIZATION".equals(publisherType)||"JOURNALIST".equals(publisherType);}
    private boolean isKeyOpinionPublisher(String publisherType){return "INDUSTRY_EXPERT".equals(publisherType)||"SELF_MEDIA_AUTHOR".equals(publisherType);}
}
