package com.busease.kafka;

import com.busease.event.BookingConfirmedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * CONSUMER #2 - "analytics service". A DIFFERENT group, so it gets its own copy of every event.
 * This is the point of Kafka: we added a second feature without touching the payment code at all.
 * (Counters live in memory and reset on restart - fine for a demo.)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnalyticsConsumer {

    private final ObjectMapper objectMapper;

    private long confirmedCount = 0;
    private BigDecimal revenue = BigDecimal.ZERO;

    @KafkaListener(topics = KafkaTopicConfig.BOOKING_EVENTS, groupId = "analytics-service")
    public synchronized void onMessage(String json) throws Exception {
        BookingConfirmedEvent e = objectMapper.readValue(json, BookingConfirmedEvent.class);
        confirmedCount++;
        revenue = revenue.add(e.amount());
        log.info("[analytics] confirmed bookings so far: {}, revenue: Rs {}", confirmedCount, revenue);
    }
}
