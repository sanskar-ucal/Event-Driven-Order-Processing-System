package com.edops.inventory.kafka;

import com.edops.common.event.OrderEvent;
import com.edops.inventory.entity.ProcessedEvent;
import com.edops.inventory.repository.ProcessedEventRepository;
import com.edops.inventory.service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventConsumer {

    private final InventoryService inventoryService;
    private final ProcessedEventRepository processedEventRepository;

    @KafkaListener(topics = "order-events", groupId = "inventory-service-group")
    @Transactional
    public void handleOrderEvent(OrderEvent event) {
        log.info("Received order event: {} for order: {}", event.getEventType(), event.getOrderId());

        if (processedEventRepository.existsById(event.getEventId())) {
            log.warn("Event {} already processed, skipping", event.getEventId());
            return;
        }

        if ("ORDER_CREATED".equals(event.getEventType())) {
            inventoryService.reserveInventory(event);
        } else {
            log.debug("Ignoring event type: {}", event.getEventType());
        }

        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(event.getEventId())
                .build());
    }
}
