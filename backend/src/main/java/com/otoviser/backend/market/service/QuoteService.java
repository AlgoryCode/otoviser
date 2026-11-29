package com.otoviser.backend.market.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.market.dto.OfferBody;
import com.otoviser.backend.market.dto.OfferResponse;
import com.otoviser.backend.market.dto.QuoteRequestBody;
import com.otoviser.backend.market.dto.QuoteResponse;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.NotificationType;
import com.otoviser.backend.market.model.OfferStatus;
import com.otoviser.backend.market.model.QuoteOffer;
import com.otoviser.backend.market.model.QuoteRequest;
import com.otoviser.backend.market.model.QuoteStatus;
import com.otoviser.backend.market.repository.BusinessRepository;
import com.otoviser.backend.market.repository.QuoteOfferRepository;
import com.otoviser.backend.market.repository.QuoteRequestRepository;
import com.otoviser.backend.user.repository.UserRepository;
import com.otoviser.backend.vehicle.service.VehicleService;
import com.otoviser.backend.vehiclemark.service.VehicleMarkService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * "Teklif iste": a customer describes a fault for a service and a city; the businesses offering that service there
 * see it and send a price; the customer accepts one and books it.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuoteService {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private final QuoteRequestRepository requests;
    private final QuoteOfferRepository offers;
    private final BusinessRepository businesses;
    private final UserRepository users;
    private final BusinessService businessService;
    private final MarketPhotoService photos;
    private final NotificationService notifications;

    @Transactional
    public QuoteResponse create(Long customerId, QuoteRequestBody body) {
        QuoteRequest request = requests.save(QuoteRequest.builder()
                .customer(users.getReferenceById(customerId))
                .category(body.category())
                .city(body.city().trim())
                .plate(VehicleService.normalizePlate(body.plate()))
                .vehicle(clean(body.vehicle()))
                .description(body.description().trim())
                .status(QuoteStatus.OPEN)
                .build());
        String cityKey = key(request.getCity());
        businesses.findAllByActiveTrueAndOwnerEmailVerifiedTrueOrderByNameAsc().stream()
                .filter(b -> b.getCategories().contains(request.getCategory()) && key(b.getCity()).equals(cityKey))
                .forEach(b -> notifications.notify(b.getOwner().getId(), NotificationType.NEW_QUOTE_REQUEST,
                        "Yeni teklif isteği · " + request.getPlate(), truncate(request.getDescription(), 120), null));
        return customerView(request);
    }

    public List<QuoteResponse> mine(Long customerId) {
        return requests.findAllByCustomerIdOrderByCreatedAtDesc(customerId).stream().map(this::customerView).toList();
    }

    public QuoteResponse get(Long customerId, Long id) {
        return customerView(own(customerId, id));
    }

    @Transactional
    public Long addPhoto(Long customerId, Long id, byte[] bytes) {
        QuoteRequest request = own(customerId, id);
        requireOpen(request);
        return photos.addToRequest(request.getId(), bytes);
    }

    @Transactional
    public QuoteResponse cancel(Long customerId, Long id) {
        QuoteRequest request = own(customerId, id);
        requireOpen(request);
        request.setStatus(QuoteStatus.CANCELLED);
        return customerView(request);
    }

    /** The chosen offer wins, the others are declined; the customer then books the winning business. */
    @Transactional
    public QuoteResponse accept(Long customerId, Long id, Long offerId) {
        QuoteRequest request = own(customerId, id);
        requireOpen(request);
        List<QuoteOffer> all = offers.findAllByRequestIdOrderByPriceMinAsc(id);
        QuoteOffer chosen = all.stream().filter(o -> o.getId().equals(offerId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("offer"));
        all.forEach(o -> o.setStatus(o == chosen ? OfferStatus.ACCEPTED : OfferStatus.DECLINED));
        request.setStatus(QuoteStatus.ACCEPTED);
        request.setAcceptedOfferId(chosen.getId());
        notifications.notify(chosen.getBusiness().getOwner().getId(), NotificationType.OFFER_ACCEPTED, "Teklifiniz kabul edildi",
                "%s · %s · randevu talebi gelecek".formatted(request.getCustomer().getFullName(), request.getPlate()), null);
        return customerView(request);
    }

    /** Open requests in the business's city for the services it offers, newest first. */
    public List<QuoteResponse> openForBusiness(Long ownerId) {
        Business business = businessService.getOwned(ownerId);
        String cityKey = key(business.getCity());
        List<QuoteRequest> open = requests.findAllByStatusAndCategoryInOrderByCreatedAtDesc(QuoteStatus.OPEN, business.getCategories())
                .stream().filter(r -> key(r.getCity()).equals(cityKey)).toList();
        Map<Long, Integer> counts = new HashMap<>();
        Map<Long, QuoteOffer> mine = new HashMap<>();
        if (!open.isEmpty()) {
            for (QuoteOffer offer : offers.findAllByRequestIdIn(open.stream().map(QuoteRequest::getId).toList())) {
                counts.merge(offer.getRequest().getId(), 1, Integer::sum);
                if (offer.getBusiness().getId().equals(business.getId())) {
                    mine.put(offer.getRequest().getId(), offer);
                }
            }
        }
        return open.stream().map(r -> QuoteResponse.forProvider(r, photos.ofRequest(r.getId()), counts.getOrDefault(r.getId(), 0),
                Optional.ofNullable(mine.get(r.getId())).map(OfferResponse::from).orElse(null))).toList();
    }

    public QuoteResponse getForBusiness(Long ownerId, Long id) {
        return openForBusiness(ownerId).stream().filter(r -> r.id().equals(id)).findFirst()
                .orElseGet(() -> answeredByBusiness(ownerId, id));
    }

    /** Sends or changes this business's price while the request is open. */
    @Transactional
    public QuoteResponse offer(Long ownerId, Long id, OfferBody body) {
        Business business = businessService.getOwned(ownerId);
        QuoteRequest request = requests.findById(id)
                .filter(r -> business.getCategories().contains(r.getCategory()) && key(r.getCity()).equals(key(business.getCity())))
                .orElseThrow(() -> new ResourceNotFoundException("quote"));
        requireOpen(request);
        if (body.max() != null && body.max() < body.min()) {
            throw new ApiException(ErrorCode.PRICE_RANGE_INVALID);
        }
        QuoteOffer offer = offers.findByRequestIdAndBusinessId(id, business.getId())
                .orElseGet(() -> QuoteOffer.builder().request(request).business(business).status(OfferStatus.PENDING).build());
        boolean isNew = offer.getId() == null;
        offer.setPriceMin(body.min());
        offer.setPriceMax(body.max() != null && body.max() > body.min() ? body.max() : null);
        offer.setNote(clean(body.note()));
        offers.saveAndFlush(offer);
        if (isNew) {
            notifications.notify(request.getCustomer().getId(), NotificationType.NEW_OFFER, "Yeni teklif · " + business.getName(),
                    priceLabel(offer) + " · " + request.getPlate(), null);
        }
        return getForBusiness(ownerId, id);
    }

    /** Photos are visible to the customer and to businesses that may answer the request. */
    public VehicleMarkService.StoredPhoto photo(Long userId, boolean provider, Long requestId, Long photoId) {
        QuoteRequest request = requests.findById(requestId).orElseThrow(() -> new ResourceNotFoundException("quote"));
        boolean allowed = provider || request.getCustomer().getId().equals(userId);
        if (!allowed) {
            throw new ResourceNotFoundException("quote");
        }
        return photos.read(photoId, null, requestId);
    }

    private QuoteResponse answeredByBusiness(Long ownerId, Long id) {
        Business business = businessService.getOwned(ownerId);
        QuoteOffer offer = offers.findByRequestIdAndBusinessId(id, business.getId())
                .orElseThrow(() -> new ResourceNotFoundException("quote"));
        QuoteRequest request = offer.getRequest();
        return QuoteResponse.forProvider(request, photos.ofRequest(id), offers.findAllByRequestIdOrderByPriceMinAsc(id).size(),
                OfferResponse.from(offer));
    }

    private QuoteResponse customerView(QuoteRequest request) {
        List<OfferResponse> list = request.getId() == null ? List.of()
                : offers.findAllByRequestIdOrderByPriceMinAsc(request.getId()).stream().map(OfferResponse::from).toList();
        return QuoteResponse.forCustomer(request, photos.ofRequest(request.getId()), list);
    }

    private QuoteRequest own(Long customerId, Long id) {
        return requests.findById(id).filter(r -> r.getCustomer().getId().equals(customerId))
                .orElseThrow(() -> new ResourceNotFoundException("quote"));
    }

    private static void requireOpen(QuoteRequest request) {
        if (request.getStatus() != QuoteStatus.OPEN) {
            throw new ApiException(ErrorCode.QUOTE_CLOSED);
        }
    }

    private static String priceLabel(QuoteOffer offer) {
        return offer.getPriceMax() == null ? offer.getPriceMin() + " ₺" : offer.getPriceMin() + "–" + offer.getPriceMax() + " ₺";
    }

    private static String key(String value) {
        return value == null ? "" : value.trim().toLowerCase(TURKISH);
    }

    private static String clean(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}
