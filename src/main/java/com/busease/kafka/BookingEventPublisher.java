package com.busease.kafka;

import com.busease.event.BookingConfirmedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * The PRODUCER: turns a Spring event into a Kafka message.
 *
 * AFTER_COMMIT matters. If we sent to Kafka inside the transaction and the database then rolled back,
 * the world would be told "booking confirmed" about a booking that does not exist.
 * So: database first, message only after the commit succeeded.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BookingEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBookingConfirmed(BookingConfirmedEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event);

            // key = bookingId: messages with the same key always land in the same partition,
            // so all events of ONE booking are read in the order they were sent.
            kafkaTemplate.send(KafkaTopicConfig.BOOKING_EVENTS, String.valueOf(event.bookingId()), json)
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            log.error("Could not publish event for booking {}", event.bookingId(), error);
                        } else {
                            log.info("Published BOOKING_CONFIRMED for booking {} -> partition {}, offset {}",
                                    event.bookingId(),
                                    result.getRecordMetadata().partition(),
                                    result.getRecordMetadata().offset());
                        }
                    });
        } catch (Exception e) {
            // The customer's payment already succeeded. A notification problem must never undo that.
            log.error("Could not publish event for booking {}", event.bookingId(), e);
        }
    }
}
