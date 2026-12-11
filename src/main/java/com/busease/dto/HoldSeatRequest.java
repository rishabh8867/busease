package com.busease.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class HoldSeatRequest {

    @NotNull(message = "tripId is required")
    private Long tripId;

    @NotNull(message = "seatNumber is required")
    @Min(value = 1, message = "seatNumber must be 1 or more")
    private Integer seatNumber;
}
