package com.rev.lms.notificationreporting.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "report_snapshots")
public class ReportSnapshot {
    @Id
    @Column(name = "report_snapshot_id", length = 36)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.CHAR)
    private UUID id;
    @Column(name = "metric_name", nullable = false, length = 100)
    private String metricName;
    @Column(name = "metric_value", nullable = false, columnDefinition = "json")
    private String metricValue;
    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;

    protected ReportSnapshot() {}

    public ReportSnapshot(String metricName, String metricValue) {
        this.id = UUID.randomUUID();
        this.metricName = metricName;
        this.metricValue = metricValue;
        this.capturedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getMetricName() { return metricName; }
    public String getMetricValue() { return metricValue; }
    public Instant getCapturedAt() { return capturedAt; }
}
