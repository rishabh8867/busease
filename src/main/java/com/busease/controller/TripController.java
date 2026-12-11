package com.busease.controller;

import com.busease.dto.SeatView;
import com.busease.dto.TripSearchResponse;
import com.busease.service.TripService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class TripController {

    private final TripService tripService;

    // Example: GET /api/trips/search?source=Indore&destination=Bhopal&date=2026-09-20
    @GetMapping("/api/trips/search")
    public List<TripSearchResponse> searchTrips(
            @RequestParam String source,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return tripService.searchTrips(source, destination, date);
    }

    // Example: GET /api/trips/1/seats   (public, like search)
    @GetMapping("/api/trips/{tripId}/seats")
    public List<SeatView> getSeatMap(@PathVariable Long tripId) {
        return tripService.getSeatMap(tripId);
    }
}
