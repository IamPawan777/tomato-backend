package com.tomato.tomato_backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.tomato.tomato_backend.entity.Rider;

public interface RiderRepository extends JpaRepository<Rider, Long> {

    /** Takes one slot only if there is room. Returns 0 when the rider is full. */
    @Modifying
    @Query("update Rider r set r.activeOrders = r.activeOrders + 1 where r.userId = :riderId and r.activeOrders < r.capacity")
    int takeSlot(Long riderId);

    /** Frees one slot when an order is delivered or cancelled. */
    @Modifying
    @Query("update Rider r set r.activeOrders = r.activeOrders - 1 where r.userId = :riderId and r.activeOrders > 0")
    int releaseSlot(Long riderId);
}
