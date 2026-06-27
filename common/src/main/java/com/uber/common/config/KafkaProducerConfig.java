package com.uber.common.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.*;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class KafkaProducerConfig {

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    @Bean
    public ProducerFactory<String, Object> producerFactory() {
        Map<String, Object> config = new HashMap<>();
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        config.put(ProducerConfig.ACKS_CONFIG, "all");
        config.put(ProducerConfig.RETRIES_CONFIG, 3);
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        config.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 1);
        config.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        config.put(ProducerConfig.LINGER_MS_CONFIG, 5);
        config.put(ProducerConfig.BATCH_SIZE_CONFIG, 32 * 1024);
        return new DefaultKafkaProducerFactory<>(config);
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }

    @Bean
    public NewTopic tripRequestsTopic() {
        return TopicBuilder.name(KafkaTopics.TRIP_REQUESTS)
            .partitions(12)
            .replicas(3)
            .config("retention.ms", "86400000")
            .build();
    }

    @Bean
    public NewTopic driverMatchedTopic() {
        return TopicBuilder.name(KafkaTopics.DRIVER_MATCHED)
            .partitions(12)
            .replicas(3)
            .build();
    }

    @Bean
    public NewTopic tripStatusTopic() {
        return TopicBuilder.name(KafkaTopics.TRIP_STATUS)
            .partitions(12)
            .replicas(3)
            .build();
    }

    @Bean
    public NewTopic locationUpdatesTopic() {
        return TopicBuilder.name(KafkaTopics.LOCATION_UPDATES)
            .partitions(24)
            .replicas(3)
            .config("retention.ms", "3600000")
            .config("segment.ms", "600000")
            .build();
    }

    @Bean
    public NewTopic paymentEventsTopic() {
        return TopicBuilder.name(KafkaTopics.PAYMENT_EVENTS)
            .partitions(6)
            .replicas(3)
            .config("retention.ms", "604800000")
            .build();
    }

    @Bean
    public NewTopic notificationsTopic() {
        return TopicBuilder.name(KafkaTopics.NOTIFICATIONS)
            .partitions(6)
            .replicas(3)
            .build();
    }

    @Bean
    public NewTopic driverAvailabilityTopic() {
        return TopicBuilder.name(KafkaTopics.DRIVER_AVAILABILITY)
            .partitions(12)
            .replicas(3)
            .config("retention.ms", "3600000")
            .build();
    }

    @Bean
    public NewTopic surgePricingTopic() {
        return TopicBuilder.name(KafkaTopics.SURGE_PRICING)
            .partitions(6)
            .replicas(3)
            .build();
    }
}
