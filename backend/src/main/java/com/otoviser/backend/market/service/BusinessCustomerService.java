package com.otoviser.backend.market.service;

import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.market.dto.BookingResponse;
import com.otoviser.backend.market.dto.CustomerDtos.CustomerBody;
import com.otoviser.backend.market.dto.CustomerDtos.CustomerDetail;
import com.otoviser.backend.market.dto.CustomerDtos.CustomerResponse;
import com.otoviser.backend.market.model.Booking;
import com.otoviser.backend.market.model.BookingStatus;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.BusinessCustomer;
import com.otoviser.backend.market.repository.BookingRepository;
import com.otoviser.backend.market.repository.BusinessCustomerRepository;
import com.otoviser.backend.vehicle.service.VehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * "Müşterilerim": the business keeps its customers, saved from a booking (linked to the account, plate taken from
 * the booking) or typed in for walk-ins. A customer's history is every booking at this business by their account or
 * by one of their plates.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BusinessCustomerService {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");
    private static final Set<BookingStatus> ALL = EnumSet.allOf(BookingStatus.class);

    private final BusinessCustomerRepository repository;
    private final BusinessService businessService;
    private final BookingRepository bookings;
    private final BookingService bookingService;

    /** By name, matching name, phone or plate. */
    public List<CustomerResponse> list(Long ownerId, String query) {
        Business business = businessService.getOwned(ownerId);
        List<Booking> all = bookings.findAllByBusinessIdAndStatusInOrderByDateAscStartTimeAsc(business.getId(), ALL);
        String text = StringUtils.hasText(query) ? query.trim().toLowerCase(TURKISH) : null;
        String plate = text == null ? "" : VehicleService.normalizePlate(query);
        return repository.findAllByBusinessIdOrderByFullNameAsc(business.getId()).stream()
                .filter(c -> text == null || c.getFullName().toLowerCase(TURKISH).contains(text)
                        || (c.getPhone() != null && c.getPhone().replace(" ", "").contains(text.replace(" ", "")))
                        || (!plate.isEmpty() && c.plateList().stream().anyMatch(p -> p.contains(plate))))
                .map(c -> response(c, historyOf(c, all)))
                .toList();
    }

    public CustomerDetail get(Long ownerId, Long id) {
        BusinessCustomer customer = own(ownerId, id);
        List<Booking> history = historyOf(customer,
                bookings.findAllByBusinessIdAndStatusInOrderByDateAscStartTimeAsc(customer.getBusiness().getId(), ALL));
        List<Booking> newestFirst = history.stream()
                .sorted(Comparator.comparing(Booking::getDate).thenComparing(Booking::getStartTime).reversed()).toList();
        return new CustomerDetail(response(customer, history), bookingService.responses(newestFirst));
    }

    @Transactional
    public CustomerResponse create(Long ownerId, CustomerBody body) {
        Business business = businessService.getOwned(ownerId);
        BusinessCustomer customer = BusinessCustomer.builder().business(business).fullName(body.fullName().trim()).build();
        apply(customer, body);
        repository.save(customer);
        return response(customer, List.of());
    }

    @Transactional
    public CustomerResponse update(Long ownerId, Long id, CustomerBody body) {
        BusinessCustomer customer = own(ownerId, id);
        apply(customer, body);
        return get(ownerId, id).customer();
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        repository.delete(own(ownerId, id));
    }

    /**
     * Saves the customer of one of the business's bookings, or returns the record already kept for that account;
     * the booking's plate is added to it.
     */
    @Transactional
    public CustomerResponse saveFromBooking(Long ownerId, Long bookingId) {
        Business business = businessService.getOwned(ownerId);
        Booking booking = bookings.findById(bookingId).filter(b -> b.getBusiness().getId().equals(business.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("booking"));
        BusinessCustomer customer = repository.findFirstByBusinessIdAndUserId(business.getId(), booking.getCustomer().getId())
                .orElseGet(() -> repository.save(BusinessCustomer.builder().business(business).user(booking.getCustomer())
                        .fullName(booking.getCustomer().getFullName()).phone(booking.getCustomer().getPhone())
                        .vehicle(booking.getVehicle()).build()));
        if (!customer.plateList().contains(booking.getPlate())) {
            LinkedHashSet<String> plates = new LinkedHashSet<>(customer.plateList());
            plates.add(booking.getPlate());
            customer.setPlateList(List.copyOf(plates));
        }
        return get(ownerId, customer.getId()).customer();
    }

    private static List<Booking> historyOf(BusinessCustomer customer, List<Booking> all) {
        Long userId = customer.getUser() != null ? customer.getUser().getId() : null;
        List<String> plates = customer.plateList();
        return all.stream().filter(b -> (userId != null && b.getCustomer().getId().equals(userId)) || plates.contains(b.getPlate())).toList();
    }

    private static CustomerResponse response(BusinessCustomer customer, List<Booking> history) {
        int count = (int) history.stream()
                .filter(b -> b.getStatus() != BookingStatus.REJECTED && b.getStatus() != BookingStatus.CANCELLED).count();
        LocalDate last = history.stream().filter(b -> b.getStatus() == BookingStatus.COMPLETED).map(Booking::getDate)
                .max(Comparator.naturalOrder()).orElse(null);
        return CustomerResponse.from(customer, count, last);
    }

    private BusinessCustomer own(Long ownerId, Long id) {
        Business business = businessService.getOwned(ownerId);
        return repository.findById(id).filter(c -> c.getBusiness().getId().equals(business.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("customer"));
    }

    private static void apply(BusinessCustomer customer, CustomerBody body) {
        customer.setFullName(body.fullName().trim());
        customer.setPhone(clean(body.phone()));
        customer.setVehicle(clean(body.vehicle()));
        customer.setNote(clean(body.note()));
        if (body.plates() != null) {
            customer.setPlateList(body.plates().stream().filter(StringUtils::hasText).map(VehicleService::normalizePlate).distinct().toList());
        }
    }

    private static String clean(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
