package com.tomato.tomato_backend.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.tomato.tomato_backend.entity.Offer;

public interface OfferRepository extends JpaRepository<Offer, Long> {

    List<Offer> findByOrderId(Long orderId);

    /** Offers the rider can still accept. */
    @Query("""
            select f from Offer f, Order o
            where o.id = f.orderId and f.riderId = :riderId and f.status = 'PENDING'
              and f.expiresAt > :now and o.status = 'READY' and o.riderId is null
            order by f.id""")
    List<Offer> findOpenForRider(Long riderId, Instant now);

    @Query("""
            select f.riderId from Offer f, Order o
            where o.id = f.orderId and f.riderId in :riderIds and f.status = 'PENDING'
              and f.expiresAt > :now and o.status = 'READY' and o.riderId is null""")
    List<Long> findRiderIdsOfOpenOffers(List<Long> riderIds, Instant now);
}
