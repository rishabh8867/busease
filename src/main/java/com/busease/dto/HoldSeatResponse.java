package com.busease.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoldSeatResponse {
    private Long bookingId;
    private Long tripId;
    private Integer seatNumber;
    private BigDecimal amount;
    private long holdSecondsRemaining;
}
