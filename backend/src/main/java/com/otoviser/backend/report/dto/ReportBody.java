package com.otoviser.backend.report.dto;

import com.otoviser.backend.report.model.ReportReason;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What the user reports: a business or a review, never both. */
public record ReportBody(
        Long businessId,
        Long reviewId,
        @NotNull ReportReason reason,
        @Size(max = 500) String description
) {

    @AssertTrue(message = "{validation.report.target}")
    public boolean isSingleTarget() {
        return (businessId == null) != (reviewId == null);
    }
}
