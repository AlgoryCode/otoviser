package com.otoviser.backend.report.repository;

import com.otoviser.backend.report.model.Report;
import com.otoviser.backend.report.model.ReportStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporterIdAndBusinessIdAndStatus(Long reporterId, Long businessId, ReportStatus status);

    boolean existsByReporterIdAndReviewIdAndStatus(Long reporterId, Long reviewId, ReportStatus status);

    @EntityGraph(attributePaths = {"reporter", "business", "review", "review.business", "review.customer"})
    List<Report> findAllByStatusInOrderByCreatedAtDesc(Collection<ReportStatus> statuses);

    @EntityGraph(attributePaths = {"reporter", "business", "review", "review.business", "review.customer"})
    List<Report> findAllByBusinessIdOrReviewBusinessIdOrderByCreatedAtDesc(Long businessId, Long reviewBusinessId);

    List<Report> findAllByStatusAndBusinessId(ReportStatus status, Long businessId);

    List<Report> findAllByStatusAndReviewId(ReportStatus status, Long reviewId);

    long countByStatus(ReportStatus status);
}
