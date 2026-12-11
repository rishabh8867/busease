package com.busease.kafka;

import com.busease.event.BookingConfirmedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * CONSUMER #1 - "notification service". In real life this would send an email/SMS/WhatsApp ticket.
 * Here it just logs, which is enough to prove the pipeline works.
 *
 * groupId = the consumer's team name. Each group receives EVERY message once.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationConsumer {

    private final ObjectMapper objectMapper;

    @KafkaListener(topics = KafkaTopicConfig.BOOKING_EVENTS, groupId = "notification-service")
    public void onMessage(String json) throws Exception {
        BookingConfirmedEvent e = objectMapper.readValue(json, BookingConfirmedEvent.class);
        log.info("[notification] Sending ticket to {} : booking #{}, trip {}, seat {}, Rs {}",
                e.userEmail(), e.bookingId(), e.tripId(), e.seatNumber(), e.amount());
    }
}
