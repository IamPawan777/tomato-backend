package com.tomato.tomato_backend.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tomato.tomato_backend.dto.DelayReportResponse;
import com.tomato.tomato_backend.dto.SupportRequest;
import com.tomato.tomato_backend.dto.SupportResponse;
import com.tomato.tomato_backend.security.CurrentUser;
import com.tomato.tomato_backend.service.SupportService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/support")
public class SupportController {

    private final SupportService supportService;

    public SupportController(SupportService supportService) {
        this.supportService = supportService;
    }

    @PostMapping("/ask")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public SupportResponse ask(@Valid @RequestBody SupportRequest request, @AuthenticationPrincipal Jwt jwt) {
        return supportService.ask(request, CurrentUser.from(jwt));
    }

    @GetMapping("/delays")
    @PreAuthorize("hasRole('ADMIN')")
    public DelayReportResponse delays() {
        return supportService.delayReport();
    }
}
