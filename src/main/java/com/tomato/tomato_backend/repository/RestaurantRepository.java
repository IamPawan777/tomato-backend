package com.tomato.tomato_backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tomato.tomato_backend.entity.Restaurant;

public interface RestaurantRepository extends JpaRepository<Restaurant, Long> {
}
