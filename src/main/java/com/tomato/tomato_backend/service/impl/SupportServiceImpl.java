package com.tomato.tomato_backend.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.tomato.tomato_backend.dto.DelayReportResponse;
import com.tomato.tomato_backend.dto.SupportRequest;
import com.tomato.tomato_backend.dto.SupportResponse;
import com.tomato.tomato_backend.entity.Order;
import com.tomato.tomato_backend.entity.OrderStatus;
import com.tomato.tomato_backend.exception.ApiException;
import com.tomato.tomato_backend.repository.OrderRepository;
import com.tomato.tomato_backend.security.CurrentUser;
import com.tomato.tomato_backend.service.OrderService;
import com.tomato.tomato_backend.service.RiderLocationService;
import com.tomato.tomato_backend.service.SupportService;
import com.tomato.tomato_backend.service.TrackingService;
import com.tomato.tomato_backend.support.DelayClassifier;
import com.tomato.tomato_backend.support.DelayReason;
import com.tomato.tomato_backend.support.LlmClient;
import com.tomato.tomato_backend.support.OrderFacts;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The AI only gets order data through one tool, and the tool only returns the order the user may see.
 * Its answer is checked afterwards; if it names a wrong status, a template answer is sent instead.
 */
@Service
public class SupportServiceImpl implements SupportService {

    private static final Logger log = LoggerFactory.getLogger(SupportServiceImpl.class);
    private static final String TOOL = "get_order_facts";
    private static final String SYSTEM_PROMPT = """
            You are Tomato's food delivery support assistant.
            Always call get_order_facts before answering. Use only what it returns.
            Never guess or invent a status, time, name or reason. If something is not in the data, say you don't know.
            Answer in at most 3 short sentences, in the user's language.""";

    private static final List<Map<String, Object>> TOOLS = List.of(Map.of(
            "type", "function",
            "function", Map.of(
                    "name", TOOL,
                    "description", "Real, current data of the customer's order",
                    "parameters", Map.of("type", "object", "properties", Map.of()))));

    /** Words that claim a state. Each may appear only if the order really is in one of these states. */
    private static final Map<Pattern, List<OrderStatus>> CLAIMS = Map.of(
            claim("delivered"), List.of(OrderStatus.DELIVERED),
            claim("cancell?ed"), List.of(OrderStatus.CANCELLED),
            claim("picked[ _-]?up|on (its|the) way|out for delivery"),
            List.of(OrderStatus.PICKED_UP, OrderStatus.DELIVERED));
    private static final Pattern NEGATION = Pattern.compile("\\b(not|no|yet|once|when|after|until|will)\\b|n't|n’t");

    private final OrderRepository orders;
    private final OrderService orderService;
    private final TrackingService trackingService;
    private final RiderLocationService locations;
    private final DelayClassifier classifier;
    private final LlmClient llm;
    private final JsonMapper jsonMapper;

    public SupportServiceImpl(OrderRepository orders, OrderService orderService, TrackingService trackingService,
            RiderLocationService locations, DelayClassifier classifier, LlmClient llm, JsonMapper jsonMapper) {
        this.orders = orders;
        this.orderService = orderService;
        this.trackingService = trackingService;
        this.locations = locations;
        this.classifier = classifier;
        this.llm = llm;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public SupportResponse ask(SupportRequest request, CurrentUser user) {
        OrderFacts facts = facts(findOrder(request, user));

        String answer = askAi(request.question(), facts);
        String source = "ai";
        if (answer == null || !isGrounded(answer, facts.status())) {
            answer = template(facts);
            source = "template";
        }
        return new SupportResponse(answer, facts.orderId(), facts.status(), facts.delayReason(),
                facts.etaMinutes(), source);
    }

    @Override
    public DelayReportResponse delayReport() {
        List<OrderFacts> delayed = orders.findTop500ByStatusInOrderByIdDesc(
                        List.of(OrderStatus.PLACED, OrderStatus.ACCEPTED, OrderStatus.READY, OrderStatus.PICKED_UP))
                .stream()
                .map(this::facts)
                .filter(f -> f.delayReason() != DelayReason.NOT_DELAYED)
                .toList();
        var counts = delayed.stream()
                .collect(Collectors.groupingBy(OrderFacts::delayReason, Collectors.counting()));
        return new DelayReportResponse(counts, delayed);
    }

    /** The order is chosen by us, with the normal access rules, never by the AI. */
    private Order findOrder(SupportRequest request, CurrentUser user) {
        Long orderId = request.orderId();
        if (orderId == null) {
            List<Order> recent = orders.findTop5ByCustomerIdOrderByIdDesc(user.id());
            orderId = recent.stream()
                    .filter(o -> o.getStatus() != OrderStatus.DELIVERED && o.getStatus() != OrderStatus.CANCELLED)
                    .findFirst()
                    .or(() -> recent.stream().findFirst())
                    .map(Order::getId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND",
                            "You have no orders"));
        }
        orderService.get(orderId, user); // 404 or 403
        return orders.findById(orderId).orElseThrow();
    }

    private OrderFacts facts(Order order) {
        boolean riderOnline = order.getRiderId() != null && locations.find(order.getRiderId()).isPresent();
        Instant now = Instant.now();
        DelayReason reason = classifier.classify(order, riderOnline, now);
        Integer etaSeconds = trackingService.snapshot(order.getId()).etaSeconds();
        return new OrderFacts(order.getId(), order.getStatus(), order.isPaid(), order.getRiderId() != null,
                etaSeconds == null ? null : (int) Math.ceil(etaSeconds / 60.0),
                Duration.between(order.getStatusChangedAt(), now).toMinutes(),
                reason, reason.explanation());
    }

    /** Returns null when the AI cannot be used. */
    private String askAi(String question, OrderFacts facts) {
        if (!llm.isConfigured()) {
            return null;
        }
        try {
            List<Object> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));
            messages.add(Map.of("role", "user", "content", question));

            JsonNode toolRequest = llm.chat(messages, TOOLS, "required");
            JsonNode calls = toolRequest.path("tool_calls");
            if (!calls.isArray() || calls.isEmpty()) {
                return null;
            }
            List<Object> sentCalls = new ArrayList<>();
            List<Object> results = new ArrayList<>();
            for (JsonNode call : calls) {
                String id = call.path("id").asString("");
                sentCalls.add(Map.of("id", id, "type", "function", "function",
                        Map.of("name", TOOL, "arguments", "{}")));
                results.add(Map.of("role", "tool", "tool_call_id", id,
                        "content", jsonMapper.writeValueAsString(facts)));
            }
            messages.add(Map.of("role", "assistant", "tool_calls", sentCalls));
            messages.addAll(results);

            String answer = llm.chat(messages, TOOLS, "none").path("content").asString("").trim();
            return answer.isEmpty() ? null : answer;
        } catch (RuntimeException e) {
            log.warn("AI support unavailable: {}", e.getMessage());
            return null;
        }
    }

    private boolean isGrounded(String answer, OrderStatus actual) {
        for (String sentence : answer.toLowerCase(Locale.ROOT).split("[.!?\\n]+")) {
            for (var claim : CLAIMS.entrySet()) {
                if (claim.getKey().matcher(sentence).find() && !claim.getValue().contains(actual)
                        && !NEGATION.matcher(sentence).find()) {
                    return false;
                }
            }
        }
        return true;
    }

    private String template(OrderFacts facts) {
        StringBuilder text = new StringBuilder("Order " + facts.orderId() + " is currently " + facts.status() + ".");
        if (facts.delayReason() != DelayReason.NOT_DELAYED) {
            text.append(' ').append(facts.delayExplanation());
        }
        if (facts.status() != OrderStatus.DELIVERED && facts.etaMinutes() != null) {
            text.append(" Estimated arrival in about ").append(facts.etaMinutes()).append(" minutes.");
        }
        return text.toString();
    }

    private static Pattern claim(String words) {
        return Pattern.compile("\\b(" + words + ")\\b");
    }
}
