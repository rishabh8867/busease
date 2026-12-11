package com.busease.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class SeatView {
    private Integer seatNumber;
    private SeatDisplayStatus status;
}
