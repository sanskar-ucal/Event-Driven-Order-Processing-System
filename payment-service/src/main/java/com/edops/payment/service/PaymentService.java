package com.edops.payment.service;

import com.edops.common.event.OrderEvent;
import com.edops.common.event.PaymentEvent;
import com.edops.common.model.PaymentStatus;
import com.edops.payment.entity.Payment;
import com.edops.payment.kafka.PaymentEventProducer;
import com.edops.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentEventProducer paymentEventProducer;

    @Transactional
    public void processPayment(OrderEvent orderEvent) {
        log.info("Processing payment for order: {}", orderEvent.getOrderId());

        String transactionId = UUID.randomUUID().toString();
        boolean paymentSuccessful = simulatePaymentProcessing(orderEvent);

        Payment payment = Payment.builder()
                .orderId(orderEvent.getOrderId())
                .amount(orderEvent.getTotalAmount())
                .status(paymentSuccessful ? PaymentStatus.COMPLETED : PaymentStatus.FAILED)
                .transactionId(transactionId)
                .build();

        Payment savedPayment = paymentRepository.save(payment);
        log.info("Payment {} for order {} - status: {}",
                savedPayment.getId(), orderEvent.getOrderId(), savedPayment.getStatus());

        PaymentEvent paymentEvent = PaymentEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(paymentSuccessful ? "PAYMENT_COMPLETED" : "PAYMENT_FAILED")
                .orderId(orderEvent.getOrderId())
                .paymentId(savedPayment.getId())
                .amount(savedPayment.getAmount())
                .status(savedPayment.getStatus())
                .transactionId(transactionId)
                .timestamp(LocalDateTime.now())
                .build();

        paymentEventProducer.sendPaymentEvent(paymentEvent);
    }

    @Transactional(readOnly = true)
    public Optional<Payment> getPaymentByOrderId(Long orderId) {
        return paymentRepository.findByOrderId(orderId);
    }

    @Transactional(readOnly = true)
    public List<Payment> getAllPayments() {
        return paymentRepository.findAll();
    }

    private boolean simulatePaymentProcessing(OrderEvent orderEvent) {
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        // Simulate ~95% success rate
        return Math.random() > 0.05;
    }
}
