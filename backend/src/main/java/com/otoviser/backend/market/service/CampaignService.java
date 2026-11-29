package com.otoviser.backend.market.service;

import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import com.otoviser.backend.common.exception.ResourceNotFoundException;
import com.otoviser.backend.common.schedule.SlotCalendar;
import com.otoviser.backend.market.dto.CampaignBody;
import com.otoviser.backend.market.dto.CampaignResponse;
import com.otoviser.backend.market.model.Business;
import com.otoviser.backend.market.model.Campaign;
import com.otoviser.backend.market.model.CampaignAction;
import com.otoviser.backend.market.repository.CampaignRepository;
import com.otoviser.backend.common.storage.ImageType;
import com.otoviser.backend.common.storage.PhotoStorage;
import com.otoviser.backend.common.storage.StorageProperties;
import com.otoviser.backend.vehiclemark.service.VehicleMarkService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

/** Business announcements; customers see the ones running today, in their city when they pick one. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignService {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");
    /** A campaign may run for at most about three months. */
    private static final int MAX_DAYS = 92;

    private final CampaignRepository repository;
    private final BusinessService businessService;
    private final SlotCalendar slotCalendar;
    private final PhotoStorage storage;
    private final StorageProperties storageProperties;

    public List<CampaignResponse> active(String city) {
        String cityKey = StringUtils.hasText(city) ? city.trim().toLowerCase(TURKISH) : null;
        return repository.activeOn(slotCalendar.today()).stream()
                .filter(c -> cityKey == null || c.getBusiness().getCity().trim().toLowerCase(TURKISH).equals(cityKey))
                .map(CampaignResponse::from)
                .toList();
    }

    public List<CampaignResponse> activeOfBusiness(Long businessId) {
        return repository.activeOn(slotCalendar.today()).stream()
                .filter(c -> c.getBusiness().getId().equals(businessId))
                .map(CampaignResponse::from)
                .toList();
    }

    public List<CampaignResponse> mine(Long ownerId) {
        return repository.findAllByBusinessIdOrderByStartsOnDesc(businessService.getOwned(ownerId).getId()).stream()
                .map(CampaignResponse::forOwner).toList();
    }

    @Transactional
    public CampaignResponse create(Long ownerId, CampaignBody body) {
        Campaign campaign = Campaign.builder().business(businessService.getOwned(ownerId)).build();
        apply(campaign, body);
        return CampaignResponse.from(repository.save(campaign));
    }

    @Transactional
    public CampaignResponse update(Long ownerId, Long id, CampaignBody body) {
        Campaign campaign = own(ownerId, id);
        apply(campaign, body);
        return CampaignResponse.from(campaign);
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        Campaign campaign = own(ownerId, id);
        String photo = campaign.getPhotoKey();
        repository.delete(campaign);
        if (photo != null) {
            storage.deleteQuietly(photo);
        }
    }

    /** Sets or replaces the campaign's image (JPEG, PNG or WebP); the old file goes once the new one is saved. */
    @Transactional
    public CampaignResponse setPhoto(Long ownerId, Long id, byte[] bytes) {
        Campaign campaign = own(ownerId, id);
        if (bytes.length > storageProperties.maxFileSizeBytes()) {
            throw new ApiException(ErrorCode.PHOTO_TOO_LARGE);
        }
        ImageType type = ImageType.detect(bytes);
        if (type == null) {
            throw new ApiException(ErrorCode.PHOTO_INVALID);
        }
        String key = "campaigns/%s/%s.%s".formatted(campaign.getBusiness().getUuid(), java.util.UUID.randomUUID(), type.extension());
        storage.put(key, bytes, type.contentType());
        String previous = campaign.getPhotoKey();
        campaign.setPhotoKey(key);
        campaign.setPhotoContentType(type.contentType());
        repository.saveAndFlush(campaign);
        if (previous != null) {
            storage.deleteQuietly(previous);
        }
        return CampaignResponse.forOwner(campaign);
    }

    @Transactional
    public CampaignResponse removePhoto(Long ownerId, Long id) {
        Campaign campaign = own(ownerId, id);
        String previous = campaign.getPhotoKey();
        campaign.setPhotoKey(null);
        campaign.setPhotoContentType(null);
        if (previous != null) {
            storage.deleteQuietly(previous);
        }
        return CampaignResponse.forOwner(campaign);
    }

    /** The image of a campaign at an active business. */
    public VehicleMarkService.StoredPhoto photo(Long businessId, Long id) {
        Campaign campaign = repository.findById(id)
                .filter(c -> c.getBusiness().getId().equals(businessId) && c.getBusiness().isActive() && c.getPhotoKey() != null)
                .orElseThrow(() -> new ResourceNotFoundException("photo"));
        return new VehicleMarkService.StoredPhoto(storage.get(campaign.getPhotoKey()), campaign.getPhotoContentType());
    }

    private void apply(Campaign campaign, CampaignBody body) {
        if (body.endsOn().isBefore(body.startsOn()) || body.endsOn().isAfter(body.startsOn().plusDays(MAX_DAYS))
                || body.endsOn().isBefore(slotCalendar.today())) {
            throw new ApiException(ErrorCode.CAMPAIGN_DATES_INVALID);
        }
        Business business = campaign.getBusiness();
        if (body.category() != null && !business.getCategories().contains(body.category())) {
            throw new ApiException(ErrorCode.SERVICE_NOT_OFFERED);
        }
        campaign.setTitle(body.title().trim());
        campaign.setDescription(StringUtils.hasText(body.description()) ? body.description().trim() : null);
        campaign.setCategory(body.category());
        campaign.setDiscountPercent(body.discountPercent());
        campaign.setStartsOn(body.startsOn());
        campaign.setEndsOn(body.endsOn());
        campaign.setAction(body.action() == null ? CampaignAction.BOOK : body.action());
    }

    private Campaign own(Long ownerId, Long id) {
        Long businessId = businessService.getOwned(ownerId).getId();
        return repository.findById(id).filter(c -> c.getBusiness().getId().equals(businessId))
                .orElseThrow(() -> new ResourceNotFoundException("campaign"));
    }
}
