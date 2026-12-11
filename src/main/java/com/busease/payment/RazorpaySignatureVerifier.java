package com.busease.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Checks that a message really came from Razorpay.
 *
 * A "signature" is a fingerprint made with a secret key (HMAC-SHA256).
 * Only Razorpay and we know the secret, so nobody else can produce a matching fingerprint.
 * Two different checks exist, using two different secrets:
 *
 *  1. Payment signature (sent by the browser after checkout):
 *        HMAC( order_id + "|" + payment_id , API KEY SECRET )
 *  2. Webhook signature (sent by Razorpay's server in the X-Razorpay-Signature header):
 *        HMAC( raw request body , WEBHOOK SECRET )
 */
@Component
public class RazorpaySignatureVerifier {

    private final String keySecret;
    private final String webhookSecret;

    public RazorpaySignatureVerifier(@Value("${razorpay.key-secret}") String keySecret,
                                     @Value("${razorpay.webhook-secret}") String webhookSecret) {
        this.keySecret = keySecret;
        this.webhookSecret = webhookSecret;
    }

    public boolean isValidPaymentSignature(String orderId, String paymentId, String signature) {
        byte[] message = (orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8);
        return matches(hmacSha256Hex(message, keySecret), signature);
    }

    // IMPORTANT: we receive the body as raw bytes and sign exactly those bytes.
    // If we parsed the JSON first and re-built it, even a changed space would break the match.
    public boolean isValidWebhookSignature(byte[] rawBody, String signature) {
        return matches(hmacSha256Hex(rawBody, webhookSecret), signature);
    }

    private static String hmacSha256Hex(byte[] data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not compute HMAC", e);
        }
    }

    // Constant-time comparison: takes the same time whether 1 or 60 characters match,
    // so an attacker can't guess a signature character by character from timing.
    private static boolean matches(String expected, String provided) {
        if (provided == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }
}
