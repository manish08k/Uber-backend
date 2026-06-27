package com.uber.common.config;

public final class KafkaTopics {
    private KafkaTopics() {}

    public static final String TRIP_REQUESTS = "trip.requests";
    public static final String DRIVER_MATCHED = "driver.matched";
    public static final String TRIP_STATUS = "trip.status";
    public static final String LOCATION_UPDATES = "location.updates";
    public static final String PAYMENT_EVENTS = "payment.events";
    public static final String NOTIFICATIONS = "notifications";
    public static final String DRIVER_AVAILABILITY = "driver.availability";
    public static final String SURGE_PRICING = "surge.pricing";
}
