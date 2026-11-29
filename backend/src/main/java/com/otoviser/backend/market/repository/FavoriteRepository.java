package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.Favorite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Set;

public interface FavoriteRepository extends JpaRepository<Favorite, Favorite.Key> {

    @Query("select f.id.businessId from Favorite f where f.id.customerId = :customerId")
    Set<Long> businessIdsOf(Long customerId);

    @Query("select f.id.customerId from Favorite f where f.id.businessId = :businessId")
    Set<Long> customerIdsOf(Long businessId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from Favorite f where f.id.customerId = :customerId")
    int deleteAllOfCustomer(Long customerId);
}
