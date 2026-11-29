package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.Booking;
import com.otoviser.backend.market.model.BookingStatus;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.ServiceCategory;
import com.otoviser.backend.user.model.User;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** The same view for both sides: the customer needs the business's address, the business the customer's phone. */
public record BookingResponse(
        Long id,
        BusinessRef business,
        CustomerRef customer,
        ServiceCategory category,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        String plate,
        String vehicle,
        String note,
        BookingStatus status,
        String statusNote,
        Instant createdAt,
        Integer rating,
        List<Long> photoIds,
        StaffRef staff,
        CampaignRef campaign
) {

    /** The campaign the booking was made with; {@code id} is {@code null} once the campaign was deleted. */
    public record CampaignRef(Long id, String title, Integer discountPercent) {

        static CampaignRef from(Booking booking) {
            if (booking.getCampaignTitle() == null) {
                return null;
            }
            Long id = booking.getCampaign() == null ? null : booking.getCampaign().getId();
            return new CampaignRef(id, booking.getCampaignTitle(), booking.getCampaignDiscount());
        }
    }

    /** The assigned technician. */
    public record StaffRef(Long id, String name, String title) {

        public static StaffRef from(com.otoviser.backend.market.model.BusinessStaff staff) {
            return staff == null ? null : new StaffRef(staff.getId(), staff.getName(), staff.getTitle());
        }
    }

    public record BusinessRef(Long id, String name, String phone, String city, String district, String address) {

        static BusinessRef from(Business business) {
            return new BusinessRef(business.getId(), business.getName(), business.getPhone(), business.getCity(),
                    business.getDistrict(), business.getAddress());
        }
    }

    public record CustomerRef(Long id, String fullName, String phone) {

        static CustomerRef from(User user) {
            return new CustomerRef(user.getId(), user.getFullName(), user.getPhone());
        }
    }

    /** @param rating the customer's review score, {@code null} while not reviewed */
    public static BookingResponse from(Booking booking, LocalTime endTime, Integer rating, List<Long> photoIds) {
        return new BookingResponse(booking.getId(), BusinessRef.from(booking.getBusiness()),
                CustomerRef.from(booking.getCustomer()), booking.getCategory(), booking.getDate(),
                booking.getStartTime(), endTime, booking.getPlate(), booking.getVehicle(), booking.getNote(),
                booking.getStatus(), booking.getStatusNote(), booking.getCreatedAt(), rating, photoIds,
                StaffRef.from(booking.getStaff()), CampaignRef.from(booking));
    }
}
