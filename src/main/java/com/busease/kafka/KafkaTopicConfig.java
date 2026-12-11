package com.busease.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    // One place for the topic name, so producer and consumers can never disagree by a typo.
    public static final String BOOKING_EVENTS = "booking-events";

    // Spring creates this topic at startup if it does not exist yet.
    // 3 partitions = up to 3 consumers of the same group can share the work.
    // 1 replica = we run a single local broker (production would use 3).
    @Bean
    public NewTopic bookingEventsTopic() {
        return TopicBuilder.name(BOOKING_EVENTS).partitions(3).replicas(1).build();
    }
}
