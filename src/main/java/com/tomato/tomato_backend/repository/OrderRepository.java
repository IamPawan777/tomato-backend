package com.tomato.tomato_backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.tomato.tomato_backend.entity.Order;

import jakarta.persistence.LockModeType;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey);

    @Query("select o.id from Order o where o.status = 'READY' and o.riderId is null")
    java.util.List<Long> findIdsWaitingForRider();

    java.util.List<Order> findTop5ByCustomerIdOrderByIdDesc(Long customerId);

    java.util.List<Order> findTop500ByStatusInOrderByIdDesc(java.util.Collection<com.tomato.tomato_backend.entity.OrderStatus> statuses);

    /** Locks the row, so two status changes on one order run one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(Long id);
}
