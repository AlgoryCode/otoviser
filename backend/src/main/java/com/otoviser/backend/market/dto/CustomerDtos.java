package com.otoviser.backend.market.dto;

import com.otoviser.backend.market.model.BusinessCustomer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** A business's own customer list ("Müşterilerim"). */
public final class CustomerDtos {

    private CustomerDtos() {
    }

    public record CustomerBody(
            @NotBlank(message = "{validation.full-name.required}")
            @Size(max = 100, message = "{validation.full-name.size}")
            String fullName,

            @Size(max = 20, message = "{validation.phone.size}")
            String phone,

            @Size(max = 10, message = "{validation.plates.size}")
            List<@Size(max = 16, message = "{validation.plate.size}") String> plates,

            @Size(max = 100, message = "{validation.vehicle-info.size}")
            String vehicle,

            @Size(max = 500, message = "{validation.note.size}")
            String note
    ) {
    }

    /**
     * @param linked      saved from a booking, so tied to the customer's OtoViser account
     * @param bookings    bookings at this business (by account or by plate), not counting rejected or cancelled ones
     * @param lastVisit   day of the latest completed booking
     */
    public record CustomerResponse(Long id, String fullName, String phone, List<String> plates, String vehicle, String note,
                                   boolean linked, int bookings, LocalDate lastVisit, Instant createdAt) {

        public static CustomerResponse from(BusinessCustomer customer, int bookings, LocalDate lastVisit) {
            return new CustomerResponse(customer.getId(), customer.getFullName(), customer.getPhone(), customer.plateList(),
                    customer.getVehicle(), customer.getNote(), customer.getUser() != null, bookings, lastVisit, customer.getCreatedAt());
        }
    }

    /** One customer with every booking they made at this business, newest first. */
    public record CustomerDetail(CustomerResponse customer, List<BookingResponse> history) {
    }
}
