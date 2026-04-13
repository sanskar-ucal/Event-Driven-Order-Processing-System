package com.edops.inventory.service;

import com.edops.common.dto.InventoryRequest;
import com.edops.common.dto.InventoryResponse;
import com.edops.common.event.InventoryEvent;
import com.edops.common.event.OrderEvent;
import com.edops.inventory.entity.InventoryItem;
import com.edops.inventory.entity.InventoryReservation;
import com.edops.inventory.kafka.InventoryEventProducer;
import com.edops.inventory.repository.InventoryRepository;
import com.edops.inventory.repository.InventoryReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryReservationRepository reservationRepository;
    private final InventoryEventProducer inventoryEventProducer;

    @CacheEvict(value = "inventory", key = "#request.productId")
    @Transactional
    public InventoryResponse addOrUpdateInventory(InventoryRequest request) {
        Optional<InventoryItem> existing = inventoryRepository.findByProductId(request.getProductId());

        InventoryItem item;
        if (existing.isPresent()) {
            item = existing.get();
            item.setQuantity(item.getQuantity() + request.getQuantity());
            item.setProductName(request.getProductName());
        } else {
            item = InventoryItem.builder()
                    .productId(request.getProductId())
                    .productName(request.getProductName())
                    .quantity(request.getQuantity())
                    .reservedQuantity(0)
                    .build();
        }

        InventoryItem saved = inventoryRepository.save(item);
        log.info("Inventory updated for product: {} - quantity: {}", saved.getProductId(), saved.getQuantity());
        return mapToResponse(saved);
    }

    @Cacheable(value = "inventory", key = "#productId")
    @Transactional(readOnly = true)
    public InventoryResponse getInventoryByProductId(String productId) {
        InventoryItem item = inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Inventory not found for product: " + productId));
        return mapToResponse(item);
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> getAllInventory() {
        return inventoryRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public void reserveInventory(OrderEvent orderEvent) {
        log.info("Reserving inventory for order: {}", orderEvent.getOrderId());

        List<InventoryEvent.ReservationDetail> details = new ArrayList<>();
        boolean allReserved = true;
        String failureReason = null;

        for (OrderEvent.OrderItemEvent itemEvent : orderEvent.getItems()) {
            Optional<InventoryItem> optItem = inventoryRepository.findByProductId(itemEvent.getProductId());

            if (optItem.isEmpty()) {
                allReserved = false;
                failureReason = "Product not found: " + itemEvent.getProductId();
                details.add(InventoryEvent.ReservationDetail.builder()
                        .productId(itemEvent.getProductId())
                        .requestedQuantity(itemEvent.getQuantity())
                        .availableQuantity(0)
                        .reserved(false)
                        .build());
                continue;
            }

            InventoryItem item = optItem.get();
            if (item.getAvailableQuantity() >= itemEvent.getQuantity()) {
                item.setReservedQuantity(item.getReservedQuantity() + itemEvent.getQuantity());
                inventoryRepository.save(item);

                reservationRepository.save(InventoryReservation.builder()
                        .orderId(orderEvent.getOrderId())
                        .productId(itemEvent.getProductId())
                        .quantity(itemEvent.getQuantity())
                        .build());

                details.add(InventoryEvent.ReservationDetail.builder()
                        .productId(itemEvent.getProductId())
                        .requestedQuantity(itemEvent.getQuantity())
                        .availableQuantity(item.getAvailableQuantity())
                        .reserved(true)
                        .build());
            } else {
                allReserved = false;
                failureReason = "Insufficient stock for product: " + itemEvent.getProductId();
                details.add(InventoryEvent.ReservationDetail.builder()
                        .productId(itemEvent.getProductId())
                        .requestedQuantity(itemEvent.getQuantity())
                        .availableQuantity(item.getAvailableQuantity())
                        .reserved(false)
                        .build());
            }
        }

        InventoryEvent event = InventoryEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(allReserved ? "INVENTORY_RESERVED" : "INVENTORY_FAILED")
                .orderId(orderEvent.getOrderId())
                .success(allReserved)
                .reason(failureReason)
                .reservations(details)
                .timestamp(LocalDateTime.now())
                .build();

        inventoryEventProducer.sendInventoryEvent(event);
        log.info("Inventory reservation for order {} - success: {}", orderEvent.getOrderId(), allReserved);
    }

    private InventoryResponse mapToResponse(InventoryItem item) {
        return InventoryResponse.builder()
                .id(item.getId())
                .productId(item.getProductId())
                .productName(item.getProductName())
                .quantity(item.getQuantity())
                .reservedQuantity(item.getReservedQuantity())
                .availableQuantity(item.getAvailableQuantity())
                .build();
    }
}
