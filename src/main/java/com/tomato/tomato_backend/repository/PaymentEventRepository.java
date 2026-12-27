package com.tomato.tomato_backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tomato.tomato_backend.entity.PaymentEvent;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, String> {
}
