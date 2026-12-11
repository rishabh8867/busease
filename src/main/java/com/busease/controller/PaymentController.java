package com.busease.controller;

import com.busease.dto.BookingResponse;
import com.busease.dto.CreateOrderRequest;
import com.busease.dto.PaymentOrderResponse;
import com.busease.dto.VerifyPaymentRequest;
import com.busease.entity.User;
import com.busease.service.PaymentService;
import com.busease.service.WebhookService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final WebhookService webhookService;

    // Needs a JWT. Step A: "I want to pay for booking 5" -> we create a Razorpay order.
    @PostMapping("/create-order")
    public PaymentOrderResponse createOrder(@AuthenticationPrincipal User user,
                                            @Valid @RequestBody CreateOrderRequest request) {
        return paymentService.createOrder(user, request.getBookingId());
    }

    // Needs a JWT. Step B: the browser reports "payment done" together with Razorpay's signature.
    @PostMapping("/verify")
    public BookingResponse verify(@AuthenticationPrincipal User user,
                                  @Valid @RequestBody VerifyPaymentRequest request) {
        return paymentService.verifyAndConfirm(user, request);
    }

    // PUBLIC URL (no JWT): Razorpay's server cannot log in. Security = the signature check inside.
    // byte[] = we receive the RAW body, because the signature is computed over the exact bytes.
    @PostMapping("/webhook")
    public ResponseEntity<Map<String, String>> webhook(
            @RequestBody byte[] rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId) {

        webhookService.handle(rawBody, signature, eventId);
        // 200 = "received, stop resending". A 4xx/5xx makes Razorpay retry later.
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
