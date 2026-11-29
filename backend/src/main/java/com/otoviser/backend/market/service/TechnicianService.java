package com.otoviser.backend.market.service;

import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.market.dto.StaffDtos.StaffBody;
import com.otoviser.backend.market.dto.StaffDtos.StaffResponse;
import com.otoviser.backend.market.model.Booking;
import com.otoviser.backend.market.model.BookingStatus;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.BusinessStaff;
import com.otoviser.backend.market.repository.BookingRepository;
import com.otoviser.backend.market.repository.BusinessStaffRepository;
import com.otoviser.backend.common.schedule.SlotCalendar;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/** The owner's list of technicians (ustalar). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TechnicianService {

    private final BusinessStaffRepository repository;
    private final BusinessService businessService;
    private final BookingRepository bookings;
    private final SlotCalendar slotCalendar;

    /** Active ones first. */
    public List<StaffResponse> mine(Long ownerId) {
        Business business = businessService.getOwned(ownerId);
        return repository.findAllByBusinessIdOrderByActiveDescNameAsc(business.getId()).stream().map(StaffResponse::from).toList();
    }

    /** Active technicians a customer may choose from. */
    public List<StaffResponse> ofBusiness(Long businessId) {
        businessService.getActive(businessId);
        return businessService.activeStaff(businessId).stream().map(StaffResponse::from).toList();
    }

    @Transactional
    public StaffResponse create(Long ownerId, StaffBody body) {
        Business business = businessService.getOwned(ownerId);
        BusinessStaff staff = repository.save(BusinessStaff.builder().business(business).name(body.name().trim())
                .title(clean(body.title())).build());
        return StaffResponse.from(staff);
    }

    @Transactional
    public StaffResponse update(Long ownerId, Long id, StaffBody body) {
        BusinessStaff staff = own(ownerId, id);
        staff.setName(body.name().trim());
        staff.setTitle(clean(body.title()));
        return StaffResponse.from(staff);
    }

    /**
     * Takes a technician off the list (or back on). Their upcoming open bookings become unassigned so another
     * technician can take them; past ones keep the name for history.
     */
    @Transactional
    public StaffResponse setActive(Long ownerId, Long id, boolean active) {
        BusinessStaff staff = own(ownerId, id);
        staff.setActive(active);
        if (!active) {
            for (Booking booking : bookings.findAllByStaffIdAndStatusIn(id, BookingStatus.ACTIVE)) {
                if (slotCalendar.isUpcoming(booking.getDate(), booking.getStartTime())) {
                    booking.setStaff(null);
                }
            }
        }
        return StaffResponse.from(staff);
    }

    BusinessStaff own(Long ownerId, Long id) {
        Business business = businessService.getOwned(ownerId);
        return repository.findById(id).filter(s -> s.getBusiness().getId().equals(business.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("staff"));
    }

    private static String clean(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
