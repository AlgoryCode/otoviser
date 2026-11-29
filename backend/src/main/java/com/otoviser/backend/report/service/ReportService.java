package com.otoviser.backend.report.service;

import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.Review;
import com.otoviser.backend.market.repository.BusinessRepository;
import com.otoviser.backend.market.repository.ReviewRepository;
import com.otoviser.backend.report.dto.ReportBody;
import com.otoviser.backend.report.model.Report;
import com.otoviser.backend.report.model.ReportStatus;
import com.otoviser.backend.report.repository.ReportRepository;
import com.otoviser.backend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Customers and providers report a business or a review; platform admins handle them in the admin panel. */
@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportRepository reports;
    private final BusinessRepository businesses;
    private final ReviewRepository reviews;
    private final UserRepository users;

    /** Reporting the same thing again while the first report is open does nothing. */
    @Transactional
    public void report(Long userId, ReportBody body) {
        Business business = null;
        Review review = null;
        if (body.businessId() != null) {
            business = businesses.findById(body.businessId()).filter(Business::isActive)
                    .orElseThrow(() -> new ResourceNotFoundException("business"));
            if (reports.existsByReporterIdAndBusinessIdAndStatus(userId, business.getId(), ReportStatus.OPEN)) {
                return;
            }
        } else {
            review = reviews.findById(body.reviewId()).filter(r -> !r.isHidden())
                    .orElseThrow(() -> new ResourceNotFoundException("review"));
            if (reports.existsByReporterIdAndReviewIdAndStatus(userId, review.getId(), ReportStatus.OPEN)) {
                return;
            }
        }
        reports.save(Report.builder()
                .reporter(users.getReferenceById(userId))
                .business(business)
                .review(review)
                .reason(body.reason())
                .description(StringUtils.hasText(body.description()) ? body.description().trim() : null)
                .status(ReportStatus.OPEN)
                .build());
    }
}
