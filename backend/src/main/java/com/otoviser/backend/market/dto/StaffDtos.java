package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.BusinessStaff;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Technicians (ustalar) of a business and its day calendar. */
public final class StaffDtos {

    private StaffDtos() {
    }

    public record StaffBody(
            @NotBlank(message = "{validation.staff-name.required}")
            @Size(max = 80, message = "{validation.staff-name.size}")
            String name,

            @Size(max = 60, message = "{validation.staff-title.size}")
            String title
    ) {
    }

    /** @param staffId {@code null} takes the booking off any technician */
    public record AssignBody(Long staffId) {
    }

    public record StaffResponse(Long id, String name, String title, boolean active) {
        public static StaffResponse from(BusinessStaff staff) {
            return new StaffResponse(staff.getId(), staff.getName(), staff.getTitle(), staff.isActive());
        }
    }

    /**
     * One day of the business: its slot times, the technicians (inactive ones only if they still hold a booking that
     * day) and the requested, confirmed and completed bookings.
     */
    public record CalendarResponse(LocalDate date, boolean closed, int capacity, List<LocalTime> times,
                                   List<StaffResponse> staff, List<BookingResponse> bookings) {
    }
}
