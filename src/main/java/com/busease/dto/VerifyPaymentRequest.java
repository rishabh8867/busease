package com.busease.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

// The three values Razorpay Checkout hands to the browser after a successful payment
// (razorpay_order_id, razorpay_payment_id, razorpay_signature).
@Getter
@Setter
public class VerifyPaymentRequest {

    @NotBlank(message = "orderId is required")
    private String orderId;

    @NotBlank(message = "paymentId is required")
    private String paymentId;

    @NotBlank(message = "signature is required")
    private String signature;
}
