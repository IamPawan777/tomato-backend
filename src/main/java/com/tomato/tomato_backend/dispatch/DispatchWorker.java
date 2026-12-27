package com.tomato.tomato_backend.dispatch;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.tomato.tomato_backend.entity.OrderStatus;
import com.tomato.tomato_backend.event.OrderChangedEvent;
import com.tomato.tomato_backend.repository.OrderRepository;
import com.tomato.tomato_backend.service.DispatchService;

/** Runs in the background: HTTP requests only put orders on the queue. */
@Component
public class DispatchWorker {

    private static final Logger log = LoggerFactory.getLogger(DispatchWorker.class);

    private final DispatchQueue queue;
    private final DispatchService dispatchService;
    private final OrderRepository orders;

    public DispatchWorker(DispatchQueue queue, DispatchService dispatchService, OrderRepository orders) {
        this.queue = queue;
        this.dispatchService = dispatchService;
        this.orders = orders;
    }

    @TransactionalEventListener
    public void onOrderChanged(OrderChangedEvent event) {
        if (event.status() == OrderStatus.READY) {
            queue.addIfMissing(event.orderId());
        }
    }

    @Scheduled(fixedDelay = 500)
    public void processQueue() {
        for (Long orderId : queue.takeDue(100)) {
            try {
                dispatchService.dispatch(orderId);
            } catch (RuntimeException e) {
                log.warn("Dispatch of order {} failed, will retry", orderId, e);
                queue.add(orderId, Duration.ofSeconds(3));
            }
        }
    }

    /** Safety net: nothing is lost if the app stopped between taking and processing an entry. */
    @Scheduled(fixedDelay = 30000)
    public void requeueWaitingOrders() {
        orders.findIdsWaitingForRider().forEach(queue::addIfMissing);
    }
}
