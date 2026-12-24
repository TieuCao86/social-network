package com.socialnetwork.module.moderation.internal.repository;

import com.socialnetwork.module.moderation.internal.entity.Report;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportStatus;
import com.socialnetwork.module.moderation.internal.entity.enums.ReportTargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReportRepository extends JpaRepository<Report, UUID> {

    boolean existsByReporterIdAndTargetTypeAndTargetId(UUID reporterId, ReportTargetType targetType, UUID targetId);

    Page<Report> findByStatusOrderByCreatedAtDesc(ReportStatus status, Pageable pageable);
}