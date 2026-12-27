package com.tomato.tomato_backend.dto;

import java.util.List;
import java.util.Map;

import com.tomato.tomato_backend.support.DelayReason;
import com.tomato.tomato_backend.support.OrderFacts;

public record DelayReportResponse(Map<DelayReason, Long> counts, List<OrderFacts> orders) {
}
