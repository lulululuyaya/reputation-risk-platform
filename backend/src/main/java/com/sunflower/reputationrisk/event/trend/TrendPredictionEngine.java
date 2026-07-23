package com.sunflower.reputationrisk.event.trend;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TrendPredictionEngine {
    private final TrendPredictionProperties properties;
    public TrendPredictionEngine(TrendPredictionProperties properties) { this.properties = properties; }

    public TrendPredictionDecision predict(List<HourlyMetricPoint> input, String potentialRiskLevel) {
        List<HourlyMetricPoint> points = input.stream().sorted(java.util.Comparator.comparing(HourlyMetricPoint::time)).toList();
        if (points.isEmpty()) return insufficient(points, "当前事件还没有互动指标时间点");
        long spanHours = Duration.between(points.getFirst().time(), points.getLast().time()).toHours();
        if (points.size() < properties.getMinimumSnapshotCount()) return insufficient(points, "有效时间点少于" + properties.getMinimumSnapshotCount() + "个");
        if (spanHours < properties.getMinimumSpanHours()) return insufficient(points, "有效时间跨度不足" + properties.getMinimumSpanHours() + "小时");

        List<Double> activity = hourlyActivity(points);
        boolean allStatic = activity.stream().skip(1).allMatch(value -> value <= 0.0001d);
        if (allStatic) return insufficient(points, "所有关联内容只有静态互动指标快照");

        HourlyMetricPoint first = points.getFirst(); HourlyMetricPoint last = points.getLast();
        int previousIndex = Math.max(0, points.size() - 4); HourlyMetricPoint previous3h = points.get(previousIndex);
        long comment1h = delta(points, HourlyMetricPoint::commentCount, 1);
        long comment3h = Math.max(0, last.commentCount() - previous3h.commentCount());
        double comment6hRate = growth(points, HourlyMetricPoint::commentCount, 6);
        double share3hRate = growth(points, HourlyMetricPoint::shareCount, 3);
        int newContent6h = points.subList(Math.max(0, points.size() - 6), points.size()).stream().mapToInt(HourlyMetricPoint::newContentCount).sum();
        double latestActivity = activity.getLast();
        double previousActivity = activity.size() > 1 ? activity.get(activity.size() - 2) : 0;
        double earlierActivity = activity.size() > 2 ? activity.get(activity.size() - 3) : previousActivity;
        double acceleration = latestActivity - previousActivity - (previousActivity - earlierActivity);
        int platformChange = last.platformCount() - first.platformCount();
        boolean firstCrossPlatform = last.crossPlatform() && points.stream().limit(points.size() - 1L).noneMatch(HourlyMetricPoint::crossPlatform);
        int mediaChange = last.mediaCount() - first.mediaCount();
        int kolChange = last.kolCount() - first.kolCount();
        double negativeChange = last.negativeRatio() - first.negativeRatio();
        int consecutiveRises = consecutiveRises(activity);
        double peak = activity.stream().mapToDouble(Double::doubleValue).max().orElse(0);
        double peakDrop = peak <= 0 ? 0 : clamp((peak - latestActivity) / peak);
        boolean rebound = rebound(activity);
        double activityRate = rate(activity.get(Math.max(0, activity.size() - 4)), latestActivity);

        TrendDirection direction;
        if (consecutiveRises >= 2 && activityRate >= properties.getRapidActivityMultiplier() - 1d
                && (last.crossPlatform() || firstCrossPlatform || platformChange > 0 || mediaChange > 0 || kolChange > 0)) direction = TrendDirection.RAPID_RISING;
        else if (rebound) direction = TrendDirection.REBOUNDING;
        else if (declining(activity) && negativeChange <= properties.getStableRateThreshold()) direction = TrendDirection.DECREASING;
        else if (Math.abs(activityRate) <= properties.getStableRateThreshold()) direction = TrendDirection.STABLE;
        else if (activityRate > properties.getStableRateThreshold() || comment3h > 0 || share3hRate > properties.getStableRateThreshold()) direction = TrendDirection.SLOW_RISING;
        else direction = TrendDirection.DECREASING;

        double growthScore = clamp(Math.max(0, activityRate) / 2d + Math.max(0, comment6hRate) / 4d + Math.max(0, share3hRate) / 4d);
        double accelerationScore = clamp(Math.max(0, acceleration) / Math.max(1d, Math.abs(previousActivity)));
        double crossPlatformScore = clamp((last.crossPlatform() ? 0.55d : 0d) + Math.max(0, platformChange) * 0.2d + (firstCrossPlatform ? 0.2d : 0d));
        double mediaKolScore = clamp(Math.max(0, mediaChange) * 0.25d + Math.max(0, kolChange) * 0.25d + (last.mediaCount() > 0 ? 0.2d : 0d) + (last.kolCount() > 0 ? 0.2d : 0d));
        double negativeGrowthScore = clamp(Math.max(0, negativeChange) * 2d + last.negativeRatio() * 0.35d);
        double sensitiveRiskScore = switch (potentialRiskLevel == null ? "" : potentialRiskLevel) { case "CRITICAL" -> 1d; case "HIGH" -> 0.72d; case "MEDIUM" -> 0.35d; default -> 0.1d; };
        double logit = properties.getProbabilityIntercept()
                + growthScore * properties.getGrowthWeight() + accelerationScore * properties.getAccelerationWeight()
                + crossPlatformScore * properties.getCrossPlatformWeight() + mediaKolScore * properties.getMediaKolWeight()
                + negativeGrowthScore * properties.getNegativeGrowthWeight() + sensitiveRiskScore * properties.getSensitiveRiskWeight();
        double probability = clamp(1d / (1d + Math.exp(-logit)));
        double avgCompleteness = points.stream().mapToDouble(HourlyMetricPoint::dataCompleteness).average().orElse(0);
        double regularity = regularity(points);
        double pointCoverage = clamp(points.size() / 24d);
        double spanCoverage = clamp(spanHours / 24d);
        boolean simulated = points.stream().anyMatch(HourlyMetricPoint::simulated);
        double confidence = clamp(0.12d + avgCompleteness * 0.4d + regularity * 0.2d + pointCoverage * 0.15d + spanCoverage * 0.13d - (simulated ? 0.08d : 0d));

        Map<String,Object> features = new LinkedHashMap<>();
        features.put("commentIncrement1h", comment1h); features.put("commentIncrement3h", comment3h);
        features.put("commentGrowthRate6h", round(comment6hRate)); features.put("shareGrowthRate3h", round(share3hRate));
        features.put("newContentCount6h", newContent6h); features.put("growthAcceleration", round(acceleration));
        features.put("platformChange", platformChange); features.put("firstCrossPlatformSpread", firstCrossPlatform);
        features.put("mediaChange", mediaChange); features.put("kolChange", kolChange); features.put("negativeRatioChange", round(negativeChange));
        features.put("consecutiveRisingPoints", consecutiveRises); features.put("recentPeak", round(peak)); features.put("peakDropRatio", round(peakDrop));
        features.put("reboundAfterDecline", rebound); features.put("activityGrowthRate3h", round(activityRate));
        features.put("accelerationScore", round(accelerationScore));

        List<String> reasons = reasons(direction, comment3h, comment6hRate, share3hRate, platformChange, mediaChange, kolChange, negativeChange, rebound);
        String version = points.stream().map(HourlyMetricPoint::dataVersion).filter(java.util.Objects::nonNull).reduce((a,b) -> b).orElse("LIVE");
        return new TrendPredictionDecision(direction, round(probability), round(confidence), round(last.heat()), round(growthScore),
                round(crossPlatformScore), round(mediaKolScore), round(negativeGrowthScore), round(sensitiveRiskScore), Map.copyOf(features), List.copyOf(reasons),
                first.time(), last.time(), points.size(), round(avgCompleteness), null, simulated, version);
    }

    private TrendPredictionDecision insufficient(List<HourlyMetricPoint> points, String reason) {
        double completeness = points.stream().mapToDouble(HourlyMetricPoint::dataCompleteness).average().orElse(0);
        double confidence = clamp(Math.min(0.25d, points.size() * 0.06d + completeness * 0.08d));
        HourlyMetricPoint first = points.isEmpty() ? null : points.getFirst(); HourlyMetricPoint last = points.isEmpty() ? null : points.getLast();
        return new TrendPredictionDecision(TrendDirection.INSUFFICIENT_DATA, null, round(confidence), last == null ? 0 : round(last.heat()),
                0,0,0,0,0, Map.of("availablePointCount", points.size()), List.of(reason), first == null ? null : first.time(), last == null ? null : last.time(),
                points.size(), round(completeness), reason, points.stream().anyMatch(HourlyMetricPoint::simulated), last == null ? "LIVE" : last.dataVersion());
    }

    private List<String> reasons(TrendDirection direction, long comments, double commentRate, double shareRate, int platforms, int media, int kol, double negative, boolean rebound) {
        List<String> result = new ArrayList<>();
        if (comments > 0) result.add("最近3小时新增评论" + comments + "条");
        if (commentRate > 0) result.add("最近6小时评论增长" + percent(commentRate));
        if (shareRate > 0) result.add("最近3小时转发增长" + percent(shareRate));
        if (platforms > 0) result.add("新增" + platforms + "个传播平台");
        if (media > 0) result.add("新增" + media + "个媒体来源参与");
        if (kol > 0) result.add("新增" + kol + "个重点账号参与");
        if (negative > 0.01d) result.add("负向内容比例上升" + percent(negative));
        if (rebound && direction == TrendDirection.REBOUNDING) result.add("互动增量在回落后连续重新上升");
        if (result.isEmpty()) result.add(switch (direction) { case STABLE -> "主要互动增量处于稳定区间"; case DECREASING -> "近期互动增量持续回落"; default -> "根据当前可用时间序列形成规则判断"; });
        return result;
    }
    private List<Double> hourlyActivity(List<HourlyMetricPoint> points) { List<Double> result = new ArrayList<>(); result.add(0d); for(int i=1;i<points.size();i++) result.add(Math.max(0, points.get(i).heat()-points.get(i-1).heat())); return result; }
    private boolean declining(List<Double> values) { return values.size() >= 4 && values.getLast() < values.get(values.size()-2) && values.get(values.size()-2) < values.get(values.size()-3); }
    private boolean rebound(List<Double> values) {
        if(values.size()<5)return false;
        int n=values.size(),troughIndex=-1;double peak=Math.max(values.get(1),.0001d),trough=peak,maxDrop=0;
        for(int i=2;i<n-2;i++){double current=values.get(i);if(current>peak){peak=current;continue;}double drop=(peak-current)/peak;if(drop>maxDrop){maxDrop=drop;trough=current;troughIndex=i;}}
        return maxDrop>=.30d&&troughIndex<n-2&&values.get(n-1)>values.get(n-2)&&values.get(n-2)>values.get(n-3)&&values.get(n-1)>=trough*1.4d;
    }
    private int consecutiveRises(List<Double> values) { int count=0; for(int i=values.size()-1;i>0&&values.get(i)>values.get(i-1);i--)count++; return count; }
    private double regularity(List<HourlyMetricPoint> points) { if(points.size()<2)return 0; long regular=0; for(int i=1;i<points.size();i++){long minutes=Duration.between(points.get(i-1).time(),points.get(i).time()).toMinutes();if(minutes>=45&&minutes<=75)regular++;}return (double)regular/(points.size()-1); }
    private long delta(List<HourlyMetricPoint> points, java.util.function.ToLongFunction<HourlyMetricPoint> value, int hours) { HourlyMetricPoint last=points.getLast();HourlyMetricPoint base=points.get(Math.max(0,points.size()-1-hours));return Math.max(0,value.applyAsLong(last)-value.applyAsLong(base)); }
    private double growth(List<HourlyMetricPoint> points, java.util.function.ToLongFunction<HourlyMetricPoint> value, int hours) { HourlyMetricPoint last=points.getLast();HourlyMetricPoint base=points.get(Math.max(0,points.size()-1-hours));return rate(value.applyAsLong(base),value.applyAsLong(last)); }
    private double rate(double before,double after){return (after-before)/Math.max(1d,Math.abs(before));}
    private double clamp(double value){return Math.max(0d,Math.min(1d,value));}
    private double round(double value){return Math.round(value*1_000_000d)/1_000_000d;}
    private String percent(double value){return Math.round(value*100d)+"%";}
}
