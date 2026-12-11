package com.busease.payment;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * The ONLY class that talks to Razorpay's servers.
 * Razorpay has an official Java SDK, but it is just a thin wrapper around these same HTTP calls.
 * Calling the REST API directly shows what really happens, and needs no extra dependency.
 *
 * Authentication = HTTP Basic: username = Key ID, password = Key Secret.
 */
@Slf4j
@Component
public class RazorpayClient {

    private final RestClient restClient;
    private final String keyId;

    public RazorpayClient(@Value("${razorpay.key-id}") String keyId,
                          @Value("${razorpay.key-secret}") String keySecret) {
        this.keyId = keyId;
        this.restClient = RestClient.builder()
                .baseUrl("https://api.razorpay.com/v1")
                .defaultHeaders(headers -> headers.setBasicAuth(keyId, keySecret))
                .build();
    }

    // The Key ID is public information (the browser needs it for Checkout).
    // The Key Secret never leaves this class.
    public String getKeyId() {
        return keyId;
    }

    /**
     * Creates an "order" on Razorpay = "we expect a payment of this amount".
     * Razorpay answers with an order id (order_xxxx) that Checkout needs.
     * amountInPaise: Razorpay always wants the SMALLEST currency unit. Rs 450 -> 45000 paise.
     */
    public String createOrder(long amountInPaise, String receipt) {
        ensureConfigured();
        try {
            JsonNode response = restClient.post()
                    .uri("/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "amount", amountInPaise,
                            "currency", "INR",
                            "receipt", receipt,
                            "payment_capture", true))
                    .retrieve()
                    .body(JsonNode.class);

            String orderId = response == null ? "" : response.path("id").asText("");
            if (orderId.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment gateway returned no order id");
            }
            return orderId;

        } catch (RestClientResponseException e) {
            // Razorpay answered with an error (wrong keys, bad amount...). The body says why.
            log.error("Razorpay create-order failed: HTTP {} {}", e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment gateway rejected the request. See server log.");
        } catch (RestClientException e) {
            log.error("Could not reach Razorpay", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment gateway is not reachable. Try again.");
        }
    }

    /** Returns the customer's money (used when a payment arrives but the seat is already gone). */
    public void refundPayment(String paymentId, long amountInPaise) {
        ensureConfigured();
        try {
            restClient.post()
                    .uri("/payments/{id}/refund", paymentId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", amountInPaise))
                    .retrieve()
                    .toBodilessEntity();
            log.info("Refund requested for payment {} ({} paise)", paymentId, amountInPaise);

        } catch (RestClientResponseException e) {
            log.error("Razorpay refund failed: HTTP {} {}", e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Refund request failed. See server log.");
        } catch (RestClientException e) {
            log.error("Could not reach Razorpay for refund", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment gateway is not reachable. Try again.");
        }
    }

    // Friendly error for the most common beginner problem: keys not filled in yet.
    private void ensureConfigured() {
        if (keyId.contains("replace_me")) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Razorpay test keys are not configured. Add them to application.properties.");
        }
    }
}
