package com.busease.event;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * "A booking was confirmed" - a FACT that already happened, so it is named in the past tense.
 *
 * It only holds plain values (no JPA entities): it travels through Spring and Kafka,
 * and must still make sense after the database transaction has ended.
 * The same class is used as the JSON message that goes into Kafka.
 */
public record BookingConfirmedEvent(
        String eventType,
        Long bookingId,
        Long userId,
        String userEmail,
        Long tripId,
        Integer seatNumber,
        BigDecimal amount,
        String confirmedAt
) {
    public static BookingConfirmedEvent of(Long bookingId, Long userId, String userEmail,
                                           Long tripId, Integer seatNumber, BigDecimal amount) {
        return new BookingConfirmedEvent("BOOKING_CONFIRMED", bookingId, userId, userEmail,
                tripId, seatNumber, amount, Instant.now().toString());
    }
}
