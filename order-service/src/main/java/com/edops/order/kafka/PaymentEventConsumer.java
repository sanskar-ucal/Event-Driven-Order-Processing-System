package com.edops.order.kafka;

import com.edops.common.event.PaymentEvent;
import com.edops.common.model.OrderStatus;
import com.edops.common.model.PaymentStatus;
import com.edops.order.entity.ProcessedEvent;
import com.edops.order.repository.ProcessedEventRepository;
import com.edops.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEventConsumer {

    private final OrderService orderService;
    private final ProcessedEventRepository processedEventRepository;

    @KafkaListener(topics = "payment-events", groupId = "order-service-group")
    @Transactional
    public void handlePaymentEvent(PaymentEvent event) {
        log.info("Received payment event: {} for order: {}", event.getEventType(), event.getOrderId());

        if (processedEventRepository.existsById(event.getEventId())) {
            log.warn("Event {} already processed, skipping", event.getEventId());
            return;
        }

        if (event.getStatus() == PaymentStatus.COMPLETED) {
            orderService.updateOrderStatus(event.getOrderId(), OrderStatus.CONFIRMED);
            log.info("Order {} confirmed after successful payment", event.getOrderId());
        } else if (event.getStatus() == PaymentStatus.FAILED) {
            orderService.updateOrderStatus(event.getOrderId(), OrderStatus.PAYMENT_FAILED);
            log.warn("Order {} payment failed", event.getOrderId());
        }

        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(event.getEventId())
                .build());
    }
}
