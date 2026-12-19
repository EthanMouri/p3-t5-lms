package com.rev.lms.notificationreporting.repository;

import com.rev.lms.notificationreporting.domain.ReportSnapshot;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportSnapshotRepository extends JpaRepository<ReportSnapshot, UUID> {}
