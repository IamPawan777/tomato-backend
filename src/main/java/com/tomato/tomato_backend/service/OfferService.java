package com.tomato.tomato_backend.service;

import com.tomato.tomato_backend.dto.OffersResponse;
import com.tomato.tomato_backend.dto.OrderResponse;

public interface OfferService {

    OffersResponse openOffers(Long riderId);

    OrderResponse accept(Long riderId, Long offerId);
}
