package com.busease.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Everything the browser needs to open Razorpay Checkout.
// keyId is the PUBLIC key id. The secret is never sent to the browser.
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentOrderResponse {
    private Long bookingId;
    private String orderId;
    private long amountInPaise;
    private String currency;
    private String keyId;
    private long holdSecondsRemaining;
}
