package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.CampaignMute;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Set;

public interface CampaignMuteRepository extends JpaRepository<CampaignMute, CampaignMute.Key> {

    @Query("select m.id.customerId from CampaignMute m where m.id.businessId = :businessId")
    Set<Long> customerIdsOf(Long businessId);

    @Modifying
    @Query("delete from CampaignMute m where m.id.customerId = :customerId")
    int deleteAllOfCustomer(Long customerId);
}
