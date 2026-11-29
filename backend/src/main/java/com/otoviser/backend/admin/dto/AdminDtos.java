package com.otoviser.backend.admin.dto;

import com.otoviser.backend.market.dto.BusinessResponse;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.Review;
import com.otoviser.backend.report.model.Report;
import com.otoviser.backend.report.model.ReportReason;
import com.otoviser.backend.report.model.ReportStatus;
import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.user.model.User;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Request and response bodies of the OtoViser admin panel API ({@code /api/v1/admin}). */
public final class AdminDtos {

    private AdminDtos() {
    }

    public record Stats(long customers, long providers, long activeBusinesses, long pendingVerifications,
                        long verifiedBusinesses, long openReports, long bookingsLast30Days,
                        long openSupportTickets) {
    }

    public record Person(Long id, String fullName, String email, String phone, Role role, boolean active, boolean deleted) {
        public static Person from(User user) {
            return new Person(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(), user.getRole(),
                    user.isActive(), user.getDeletedAt() != null);
        }
    }

    /** A business as the admin sees it: the listing, its owner and the document review details. */
    public record AdminBusiness(BusinessResponse business, Person owner, String documentContentType, Instant documentUploadedAt,
                                Instant verifiedAt, long openReports, Instant createdAt) {
    }

    public record BusinessRef(Long id, String name, String city, boolean active) {
        public static BusinessRef from(Business business) {
            return new BusinessRef(business.getId(), business.getName(), business.getCity(), business.isActive());
        }
    }

    public record AdminReview(Long id, int rating, String comment, String customerName, Long customerId, boolean hidden,
                              Instant createdAt, String reply) {
        public static AdminReview from(Review review) {
            return new AdminReview(review.getId(), review.getRating(), review.getComment(), review.getCustomer().getFullName(),
                    review.getCustomer().getId(), review.isHidden(), review.getCreatedAt(), review.getReply());
        }
    }

    /** {@code business} is the reported business, or the business the reported review is about. */
    public record AdminReport(Long id, String target, ReportReason reason, String description, ReportStatus status,
                              String adminNote, Instant createdAt, Instant resolvedAt, Person reporter,
                              BusinessRef business, AdminReview review) {
        public static AdminReport from(Report report) {
            Business business = report.getBusiness() != null ? report.getBusiness() : report.getReview().getBusiness();
            return new AdminReport(report.getId(), report.getReview() != null ? "REVIEW" : "BUSINESS", report.getReason(),
                    report.getDescription(), report.getStatus(), report.getAdminNote(), report.getCreatedAt(), report.getResolvedAt(),
                    Person.from(report.getReporter()), BusinessRef.from(business),
                    report.getReview() != null ? AdminReview.from(report.getReview()) : null);
        }
    }

    public record AdminUser(Person person, Instant createdAt, BusinessRef business) {
    }

    public enum Decision { APPROVE, REJECT }

    public record VerificationBody(@NotNull Decision decision, @Size(max = 300) String note) {
    }

    public record SuspensionBody(boolean suspended, @Size(max = 300) String reason) {
    }

    public record HiddenBody(boolean hidden) {
    }

    public record ActiveBody(boolean active) {
    }

    /** Closes a report; {@code status} must be RESOLVED or DISMISSED. */
    public record ReportDecisionBody(@NotNull ReportStatus status, @Size(max = 300) String note) {
    }
}
