package com.busease.dto;

// What the CLIENT sees. Note it has HELD, which does not exist in the database:
// "held" lives only in Redis. The service combines DB + Redis to produce this.
public enum SeatDisplayStatus {
    AVAILABLE,
    HELD,
    BOOKED
}
