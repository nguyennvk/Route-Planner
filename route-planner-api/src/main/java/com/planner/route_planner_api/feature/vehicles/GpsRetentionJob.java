package com.planner.route_planner_api.feature.vehicles;

import java.time.Duration;
import java.time.Instant;
import java.sql.Timestamp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Deletes driver locations older than the retention period the Privacy Policy promises (tracking.gps-retention).
 *
 * Runs a couple of minutes after every startup, then once a day. Not a fixed time like 3 a.m.: a free Render
 * instance sleeps when idle and would miss it, but it always starts up again when someone uses the app.
 *
 * Plain SQL through JdbcTemplate: gps_points has no JPA entity, and a bulk DELETE shouldn't load rows into memory.
 */
@Component
public class GpsRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(GpsRetentionJob.class);

    private final JdbcTemplate jdbc;
    private final Duration retention;

    public GpsRetentionJob(JdbcTemplate jdbc, @Value("${tracking.gps-retention}") Duration retention) {
        this.jdbc = jdbc;
        this.retention = retention;
    }

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT24H")
    public void run() {
        try {
            purgeOlderThan(Instant.now().minus(retention));
        } catch (RuntimeException e) {
            // A failed run (database asleep, say) is retried tomorrow or at the next startup; don't kill the scheduler
            log.warn("GPS cleanup failed, will retry on the next run", e);
        }
    }

    /** Separate from run() so a test can pass its own cutoff. Returns how many rows were deleted. */
    public int purgeOlderThan(Instant cutoff) {
        Timestamp before = Timestamp.from(cutoff);
        // Position history. Postgres only scans the partitions whose month can hold older rows
        int history = jdbc.update("DELETE FROM gps_points WHERE recorded_at < ?", before);
        // A vehicle's latest position, once it's old: a van parked since last season shouldn't keep showing where
        int latest = jdbc.update("DELETE FROM vehicle_last_positions WHERE recorded_at < ?", before);
        if (history + latest > 0) {
            log.info("GPS cleanup: deleted {} history points and {} last positions recorded before {}", history, latest, cutoff);
        }
        return history + latest;
    }
}
