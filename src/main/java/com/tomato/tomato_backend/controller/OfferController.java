package com.tomato.tomato_backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tomato.tomato_backend.dto.OffersResponse;
import com.tomato.tomato_backend.dto.OrderResponse;
import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.security.CurrentUser;
import com.tomato.tomato_backend.service.OfferService;

@RestController
@RequestMapping("/api/riders/{id}/offers")
@PreAuthorize("hasRole('RIDER')")
public class OfferController {

    private final OfferService offerService;

    public OfferController(OfferService offerService) {
        this.offerService = offerService;
    }

    @GetMapping
    public OffersResponse offers(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        requireSelf(id, jwt);
        return offerService.openOffers(id);
    }

    @PostMapping("/{offerId}/accept")
    public OrderResponse accept(@PathVariable Long id, @PathVariable Long offerId,
            @AuthenticationPrincipal Jwt jwt) {
        requireSelf(id, jwt);
        return offerService.accept(id, offerId);
    }

    private void requireSelf(Long riderId, Jwt jwt) {
        if (!CurrentUser.from(jwt).id().equals(riderId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You can only use your own rider id");
        }
    }
}
