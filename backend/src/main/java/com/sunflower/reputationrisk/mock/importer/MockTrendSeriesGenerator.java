package com.sunflower.reputationrisk.mock.importer;

import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Deterministic, internal-only hourly histories for five existing mock events. */
final class MockTrendSeriesGenerator {
    static final String DATA_VERSION = "SUNFLOWER_MOCK_DATA_V4";
    static final int POINTS_PER_EVENT = 60;
    private static final long SEED = 2026072301L;
    private static final Map<String, String> PROFILES = new LinkedHashMap<>();
    static {
        PROFILES.put("EVT-0215NY607ZWV5", "RAPID_RISING");
        PROFILES.put("EVT-0215NY607ZWV6", "SLOW_RISING");
        PROFILES.put("EVT-0215NY607ZWV7", "STABLE");
        PROFILES.put("EVT-0215NY607ZWV8", "DECREASING");
        PROFILES.put("EVT-0215NY607ZWV9", "REBOUNDING");
    }

    private final JdbcTemplate jdbc;
    private final DistributedIdGenerator ids;

    MockTrendSeriesGenerator(JdbcTemplate jdbc, DistributedIdGenerator ids) {
        this.jdbc = jdbc;
        this.ids = ids;
    }

    void clearGeneratedSeries() {
        jdbc.update("DELETE FROM metric_snapshot WHERE is_simulated=1 AND data_version=?", DATA_VERSION);
    }

    int generate() {
        int written = 0;
        int profileIndex = 0;
        for (Map.Entry<String, String> profile : PROFILES.entrySet()) {
            Candidate candidate = candidate(profile.getKey());
            if (candidate == null) throw new IllegalStateException("趋势样例事件缺少至少60小时前的快照：" + profile.getKey());
            written += generate(candidate, profile.getValue(), profileIndex++);
        }
        return written;
    }

    private Candidate candidate(String eventCode) {
        List<Candidate> rows = jdbc.query("""
                SELECT opinion.id content_id,MAX(snapshot.snapshot_at) last_time,
                       SUBSTRING_INDEX(GROUP_CONCAT(snapshot.like_count ORDER BY snapshot.snapshot_at DESC),',',1) like_count,
                       SUBSTRING_INDEX(GROUP_CONCAT(snapshot.favorite_count ORDER BY snapshot.snapshot_at DESC),',',1) favorite_count,
                       SUBSTRING_INDEX(GROUP_CONCAT(snapshot.comment_count ORDER BY snapshot.snapshot_at DESC),',',1) comment_count,
                       SUBSTRING_INDEX(GROUP_CONCAT(snapshot.repost_count ORDER BY snapshot.snapshot_at DESC),',',1) repost_count,
                       SUBSTRING_INDEX(GROUP_CONCAT(snapshot.share_count ORDER BY snapshot.snapshot_at DESC),',',1) share_count,
                       SUBSTRING_INDEX(GROUP_CONCAT(snapshot.view_count ORDER BY snapshot.snapshot_at DESC),',',1) view_count
                FROM public_opinion_event event
                JOIN event_content_relation relation ON relation.event_id=event.id
                JOIN raw_public_opinion opinion ON opinion.id=relation.content_id
                JOIN metric_snapshot snapshot ON snapshot.content_id=opinion.id
                WHERE event.event_code=? AND snapshot.snapshot_at <= UTC_TIMESTAMP(3)-INTERVAL ? HOUR
                GROUP BY opinion.id ORDER BY MAX(snapshot.snapshot_at) DESC,opinion.id LIMIT 1
                "", (rs, n) -> new Candidate(rs.getLong("content_id"), time(rs.getTimestamp("last_time")),
                rs.getLong("like_count"), rs.getLong("favorite_count"), rs.getLong("comment_count"),
                rs.getLong("repost_count"), rs.getLong("share_count"), rs.getLong("view_count")), eventCode, POINTS_PER_EVENT);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private int generate(Candidate base, String profile, int profileIndex) {
        Random random = new Random(SEED + profileIndex * 997L);
        long likes = base.likes(), favorites = base.favorites(), comments = base.comments();
        long reposts = base.reposts(), shares = base.shares(), views = base.views();
        LocalDateTime start = base.lastTime().truncatedTo(ChronoUnit.HOURS).plusHours(1);
        for (int hour = 0; hour < POINTS_PER_EVENT; hour++) {
            double activity = activity(profile, hour, random);
            views += Math.max(1, Math.round(activity * (13 + random.nextDouble() * 5)));
            likes += Math.max(0, Math.round(activity * (0.8 + random.nextDouble() * .35)));
            favorites += Math.max(0, Math.round(activity * (.14 + random.nextDouble() * .08)));
            comments += Math.max(0, Math.round(activity * (.30 + random.nextDouble() * .16)));
            reposts += Math.max(0, Math.round(activity * (.17 + random.nextDouble() * .12)));
            shares += Math.max(0, Math.round(activity * (.12 + random.nextDouble() * .10)));
            long id = ids.nextId();
            jdbc.update("""
                    INSERT INTO metric_snapshot (id,public_id,content_id,snapshot_at,like_count,favorite_count,comment_count,repost_count,share_count,view_count,hot_rank,data_source,is_simulated,data_version)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,1,?)
                    ON DUPLICATE KEY UPDATE like_count=VALUES(like_count),favorite_count=VALUES(favorite_count),comment_count=VALUES(comment_count),repost_count=VALUES(repost_count),share_count=VALUES(share_count),view_count=VALUES(view_count),hot_rank=VALUES(hot_rank),data_source=VALUES(data_source),is_simulated=1,data_version=VALUES(data_version)
                    "", id, PublicIdCodec.encode("MET", null, id), base.contentId(), start.plusHours(hour), likes, favorites,
                    comments, reposts, shares, views, hotRank(profile, hour), "MOCK_TREND_" + profile, DATA_VERSION);
        }
        return POINTS_PER_EVENT;
    }

    private double activity(String profile, int hour, Random random) {
        double noise = .90 + random.nextDouble() * .20;
        return switch (profile) {
            case "RAPID_RISING" -> (4 + Math.pow(1.075, hour)) * noise;
            case "SLOW_RISING" -> (5 + hour * .16 + Math.sin(hour / 4d)) * noise;
            case "STABLE" -> (7 + Math.sin(hour / 3d) * .35) * noise;
            case "DECREASING" -> (2.5 + 18 * Math.exp(-hour / 17d)) * noise;
            case "REBOUNDING" -> (hour < 31 ? 3 + 15 * Math.exp(-hour / 11d) : 3 + Math.pow(1.065, hour - 30)) * noise;
            default -> throw new IllegalArgumentException("未知趋势样例：" + profile);
        };
    }

    private Integer hotRank(String profile, int hour) {
        if (!"RAPID_RISING".equals(profile) && !"REBOUNDING".equals(profile)) return null;
        return Math.max(1, 80 - hour);
    }

    private static LocalDateTime time(Timestamp value) { return value.toLocalDateTime(); }
    private record Candidate(long contentId, LocalDateTime lastTime, long likes, long favorites, long comments,
                             long reposts, long shares, long views) { }
}
