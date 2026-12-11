package com.busease.service;

import com.busease.payment.RazorpaySignatureVerifier;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

/**
 * Handles messages that RAZORPAY'S SERVER sends us (webhooks).
 *
 * Why is this a separate class from PaymentService?
 * Spring's @Transactional only works when a method is called FROM ANOTHER bean.
 * If PaymentService called its own confirmPayment(), the transaction (and the row lock)
 * would silently NOT be applied. Calling it from here goes through Spring's proxy, so it works.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookService {

    private final RazorpaySignatureVerifier signatureVerifier;
    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;

    public void handle(byte[] rawBody, String signature, String eventId) {

        // 1) Is this really from Razorpay? Anyone on the internet can POST to this URL.
        if (!signatureVerifier.isValidWebhookSignature(rawBody, signature)) {
            log.warn("Webhook rejected: invalid signature (event id: {})", eventId);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid webhook signature");
        }

        // 2) Only now is it safe to read the contents.
        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Webhook body is not valid JSON");
        }

        String event = root.path("event").asText("");
        log.info("Webhook received: event={}, eventId={}", event, eventId);

        switch (event) {
            case "payment.captured", "order.paid" -> {
                JsonNode payment = root.path("payload").path("payment").path("entity");
                String orderId = payment.path("order_id").asText("");
                String paymentId = payment.path("id").asText("");

                if (orderId.isEmpty() || paymentId.isEmpty()) {
                    log.warn("Webhook {} had no order id / payment id - ignored", event);
                    return;
                }
                try {
                    paymentService.confirmPayment(orderId, paymentId);
                } catch (ResponseStatusException e) {
                    // "No booking for this order" is not our problem to retry forever.
                    // Answer 200 so Razorpay stops resending. Any OTHER error is rethrown,
                    // so Razorpay gets a 5xx and tries again later.
                    if (e.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                        log.warn("Webhook for unknown order {} - ignored", orderId);
                    } else {
                        throw e;
                    }
                }
            }
            // The customer can retry in Checkout, so a failed attempt does NOT fail our booking.
            case "payment.failed" -> log.info("A payment attempt failed (event {}); the booking stays PENDING", eventId);
            default -> log.info("Ignoring webhook event type '{}'", event);
        }
    }
}
