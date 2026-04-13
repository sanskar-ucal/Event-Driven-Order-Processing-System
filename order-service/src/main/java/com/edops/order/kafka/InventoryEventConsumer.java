package com.edops.order.kafka;

import com.edops.common.event.InventoryEvent;
import com.edops.common.model.OrderStatus;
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
public class InventoryEventConsumer {

    private final OrderService orderService;
    private final ProcessedEventRepository processedEventRepository;

    @KafkaListener(topics = "inventory-events", groupId = "order-service-group")
    @Transactional
    public void handleInventoryEvent(InventoryEvent event) {
        log.info("Received inventory event: {} for order: {}", event.getEventType(), event.getOrderId());

        if (processedEventRepository.existsById(event.getEventId())) {
            log.warn("Event {} already processed, skipping", event.getEventId());
            return;
        }

        if (event.isSuccess()) {
            orderService.updateOrderStatus(event.getOrderId(), OrderStatus.INVENTORY_RESERVED);
            log.info("Order {} inventory reserved successfully", event.getOrderId());
        } else {
            orderService.updateOrderStatus(event.getOrderId(), OrderStatus.INVENTORY_FAILED);
            log.warn("Order {} inventory reservation failed: {}", event.getOrderId(), event.getReason());
        }

        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(event.getEventId())
                .build());
    }
}
