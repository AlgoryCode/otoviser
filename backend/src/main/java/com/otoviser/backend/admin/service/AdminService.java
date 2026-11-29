package com.otoviser.backend.admin.service;

import com.otoviser.backend.admin.dto.AdminDtos.ActiveBody;
import com.otoviser.backend.admin.dto.AdminDtos.AdminBusiness;
import com.otoviser.backend.admin.dto.AdminDtos.AdminReport;
import com.otoviser.backend.admin.dto.AdminDtos.AdminReview;
import com.otoviser.backend.admin.dto.AdminDtos.AdminUser;
import com.otoviser.backend.admin.dto.AdminDtos.BusinessRef;
import com.otoviser.backend.admin.dto.AdminDtos.Decision;
import com.otoviser.backend.admin.dto.AdminDtos.Person;
import com.otoviser.backend.admin.dto.AdminDtos.ReportDecisionBody;
import com.otoviser.backend.admin.dto.AdminDtos.Stats;
import com.otoviser.backend.admin.dto.AdminDtos.SuspensionBody;
import com.otoviser.backend.admin.dto.AdminDtos.VerificationBody;
import com.otoviser.backend.auth.service.RefreshTokenService;
import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.NotificationType;
import com.otoviser.backend.market.model.Review;
import com.otoviser.backend.market.model.VerificationStatus;
import com.otoviser.backend.market.repository.BookingRepository;
import com.otoviser.backend.market.repository.BusinessRepository;
import com.otoviser.backend.market.repository.ReviewRepository;
import com.otoviser.backend.market.service.BusinessService;
import com.otoviser.backend.market.service.NotificationService;
import com.otoviser.backend.report.model.Report;
import com.otoviser.backend.report.model.ReportStatus;
import com.otoviser.backend.report.repository.ReportRepository;
import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.user.model.User;
import com.otoviser.backend.user.repository.UserRepository;
import com.otoviser.backend.vehiclemark.service.VehicleMarkService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** OtoViser admin panel: business verification, reports, hidden reviews, suspended listings and blocked users. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminService {

    private final com.otoviser.backend.support.service.SupportService support;

    private static final Locale TURKISH = Locale.forLanguageTag("tr");
    private static final Set<Role> MARKET = EnumSet.of(Role.CUSTOMER, Role.PROVIDER);

    private final UserRepository users;
    private final BusinessRepository businesses;
    private final BusinessService businessService;
    private final BookingRepository bookings;
    private final ReviewRepository reviews;
    private final ReportRepository reports;
    private final NotificationService notifications;
    private final RefreshTokenService refreshTokens;

    public Stats stats() {
        return new Stats(users.countByRoleAndDeletedAtIsNull(Role.CUSTOMER), users.countByRoleAndDeletedAtIsNull(Role.PROVIDER),
                businesses.countByActiveTrue(), businesses.countByVerificationStatus(VerificationStatus.PENDING),
                businesses.countByVerificationStatus(VerificationStatus.VERIFIED), reports.countByStatus(ReportStatus.OPEN),
                bookings.countByCreatedAtAfter(Instant.now().minus(Duration.ofDays(30))), support.openCount());
    }

    /** Newest first; narrowed by verification state and a name, city or owner e-mail query. */
    public List<AdminBusiness> businesses(VerificationStatus status, String query) {
        String q = key(query);
        Map<Long, Long> openReports = openReportsByBusiness();
        return businesses.findAllByOrderByCreatedAtDesc().stream()
                .filter(b -> status == null || b.getVerificationStatus() == status)
                .filter(b -> q == null || key(b.getName()).contains(q) || key(b.getCity()).contains(q)
                        || key(b.getOwner().getEmail()).contains(q))
                .map(b -> toAdmin(b, openReports.getOrDefault(b.getId(), 0L)))
                .toList();
    }

    public AdminBusiness business(Long id) {
        Business business = find(id);
        return toAdmin(business, openReportsByBusiness().getOrDefault(id, 0L));
    }

    public VehicleMarkService.StoredPhoto document(Long id) {
        return businessService.document(find(id));
    }

    public VehicleMarkService.StoredPhoto photo(Long id) {
        return businessService.anyPhoto(find(id));
    }

    public List<AdminReview> reviews(Long businessId) {
        find(businessId);
        return reviews.findAllByBusinessIdOrderByCreatedAtDesc(businessId).stream().map(AdminReview::from).toList();
    }

    public List<AdminReport> reportsOf(Long businessId) {
        find(businessId);
        return reports.findAllByBusinessIdOrReviewBusinessIdOrderByCreatedAtDesc(businessId, businessId).stream()
                .map(AdminReport::from).toList();
    }

    @Transactional
    public AdminBusiness decideVerification(Long id, VerificationBody body) {
        Business business = find(id);
        if (business.getDocumentKey() == null) {
            throw new ResourceNotFoundException("document");
        }
        String note = clean(body.note());
        if (body.decision() == Decision.APPROVE) {
            business.setVerificationStatus(VerificationStatus.VERIFIED);
            business.setVerificationNote(null);
            business.setVerifiedAt(Instant.now());
            notifications.notify(business.getOwner().getId(), NotificationType.VERIFICATION_APPROVED, "İşletmeniz onaylandı",
                    business.getName() + " artık \"Onaylı işletme\" rozetiyle görünüyor", null);
        } else {
            business.setVerificationStatus(VerificationStatus.REJECTED);
            business.setVerificationNote(note);
            business.setVerifiedAt(null);
            notifications.notify(business.getOwner().getId(), NotificationType.VERIFICATION_REJECTED, "Vergi levhanız onaylanmadı",
                    note != null ? note : "Belgeyi kontrol edip yeniden yükleyin", null);
        }
        return business(id);
    }

    /** Takes the listing down (or brings it back); open reports about the business are resolved with it. */
    @Transactional
    public AdminBusiness setSuspended(Long id, SuspensionBody body) {
        Business business = find(id);
        if (business.getOwner().getDeletedAt() != null) {
            throw new ApiException(ErrorCode.USER_ROLE_NOT_MANAGEABLE);
        }
        String reason = clean(body.reason());
        if (body.suspended()) {
            business.setActive(false);
            business.setSuspendedReason(reason != null ? reason : "OtoViser kurallarına aykırılık");
            notifications.notify(business.getOwner().getId(), NotificationType.ADMIN_NOTICE, "İşletmeniz yayından kaldırıldı",
                    business.getSuspendedReason(), null);
            closeReports(reports.findAllByStatusAndBusinessId(ReportStatus.OPEN, id), ReportStatus.RESOLVED, "İşletme yayından kaldırıldı");
        } else {
            business.setActive(true);
            business.setSuspendedReason(null);
            notifications.notify(business.getOwner().getId(), NotificationType.ADMIN_NOTICE, "İşletmeniz yeniden yayında",
                    business.getName() + " aramalarda tekrar görünüyor", null);
        }
        return business(id);
    }

    /** Hides a review from the listing and the rating; open reports about it are resolved with it. */
    @Transactional
    public AdminReview setReviewHidden(Long id, boolean hidden) {
        Review review = reviews.findById(id).orElseThrow(() -> new ResourceNotFoundException("review"));
        review.setHidden(hidden);
        if (hidden) {
            closeReports(reports.findAllByStatusAndReviewId(ReportStatus.OPEN, id), ReportStatus.RESOLVED, "Değerlendirme kaldırıldı");
        }
        return AdminReview.from(review);
    }

    /** {@code status} {@code null} lists every report. */
    public List<AdminReport> reports(ReportStatus status) {
        Set<ReportStatus> statuses = status == null ? EnumSet.allOf(ReportStatus.class) : EnumSet.of(status);
        return reports.findAllByStatusInOrderByCreatedAtDesc(statuses).stream().map(AdminReport::from).toList();
    }

    @Transactional
    public AdminReport decideReport(Long id, ReportDecisionBody body) {
        if (body.status() == ReportStatus.OPEN) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED);
        }
        Report report = reports.findById(id).orElseThrow(() -> new ResourceNotFoundException("report"));
        closeReports(List.of(report), body.status(), clean(body.note()));
        return AdminReport.from(report);
    }

    /** OtoViser customers and providers, newest first, at most 200; narrowed by role and a name or e-mail query. */
    public List<AdminUser> users(Role role, String query) {
        if (role != null && !MARKET.contains(role)) {
            throw new ApiException(ErrorCode.USER_ROLE_NOT_MANAGEABLE);
        }
        String q = key(query);
        List<User> found = users.findTop200ByRoleInOrderByCreatedAtDesc(role == null ? MARKET : Set.of(role)).stream()
                .filter(u -> q == null || key(u.getFullName()).contains(q) || key(u.getEmail()).contains(q)
                        || (u.getPhone() != null && u.getPhone().contains(q)))
                .toList();
        Map<Long, Business> owned = businesses.findAllByOrderByCreatedAtDesc().stream()
                .collect(Collectors.toMap(b -> b.getOwner().getId(), Function.identity(), (a, b) -> a));
        return found.stream().map(u -> new AdminUser(Person.from(u), u.getCreatedAt(),
                owned.containsKey(u.getId()) ? BusinessRef.from(owned.get(u.getId())) : null)).toList();
    }

    /** Blocks or unblocks sign-in; a blocked user is signed out of every device. */
    @Transactional
    public AdminUser setUserActive(Long id, ActiveBody body) {
        User user = users.findById(id).filter(u -> MARKET.contains(u.getRole()))
                .orElseThrow(() -> new ApiException(ErrorCode.USER_ROLE_NOT_MANAGEABLE));
        if (user.getDeletedAt() != null) {
            throw new ApiException(ErrorCode.USER_ROLE_NOT_MANAGEABLE);
        }
        user.setActive(body.active());
        if (!body.active()) {
            refreshTokens.revokeAll(user.getId());
        }
        Business business = businesses.findByOwnerId(user.getId()).orElse(null);
        return new AdminUser(Person.from(user), user.getCreatedAt(), business != null ? BusinessRef.from(business) : null);
    }

    private void closeReports(List<Report> list, ReportStatus status, String note) {
        Instant now = Instant.now();
        for (Report report : list) {
            if (report.getStatus() != ReportStatus.OPEN) {
                continue;
            }
            report.setStatus(status);
            report.setAdminNote(note);
            report.setResolvedAt(now);
            notifications.notify(report.getReporter().getId(), NotificationType.ADMIN_NOTICE, "Bildiriminiz incelendi",
                    status == ReportStatus.RESOLVED ? "Gerekli işlem yapıldı. Teşekkür ederiz."
                            : "İncelendi; kurallara aykırı bir durum bulunmadı.", null);
        }
    }

    private Map<Long, Long> openReportsByBusiness() {
        Map<Long, Long> counts = new HashMap<>();
        for (Report report : reports.findAllByStatusInOrderByCreatedAtDesc(EnumSet.of(ReportStatus.OPEN))) {
            Long businessId = report.getBusiness() != null ? report.getBusiness().getId() : report.getReview().getBusiness().getId();
            counts.merge(businessId, 1L, Long::sum);
        }
        return counts;
    }

    private AdminBusiness toAdmin(Business business, long openReports) {
        return new AdminBusiness(businessService.adminView(business), Person.from(business.getOwner()),
                business.getDocumentContentType(), business.getDocumentUploadedAt(), business.getVerifiedAt(), openReports,
                business.getCreatedAt());
    }

    private Business find(Long id) {
        return businesses.findById(id).orElseThrow(() -> new ResourceNotFoundException("business"));
    }

    private static String key(String value) {
        return StringUtils.hasText(value) ? value.trim().toLowerCase(TURKISH) : null;
    }

    private static String clean(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
