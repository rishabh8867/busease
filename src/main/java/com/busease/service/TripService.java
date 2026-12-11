package com.busease.service;

import com.busease.dto.SeatDisplayStatus;
import com.busease.dto.SeatView;
import com.busease.dto.TripSearchResponse;
import com.busease.entity.Seat;
import com.busease.entity.Trip;
import com.busease.entity.enums.SeatStatus;
import com.busease.repository.SeatRepository;
import com.busease.repository.TripRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TripService {

    private final TripRepository tripRepository;
    private final SeatRepository seatRepository;
    private final SeatLockService seatLockService;

    public List<TripSearchResponse> searchTrips(String source, String destination, LocalDate date) {
        LocalDateTime dayStart = LocalDateTime.of(date, LocalTime.MIN);
        LocalDateTime dayEnd = LocalDateTime.of(date, LocalTime.MAX);

        List<Trip> trips = tripRepository.searchTrips(source, destination, dayStart, dayEnd);

        return trips.stream()
                .map(trip -> {
                    long availableCount = seatRepository
                            .findByTripIdAndStatus(trip.getId(), SeatStatus.AVAILABLE)
                            .size();

                    return TripSearchResponse.builder()
                            .tripId(trip.getId())
                            .source(trip.getSource())
                            .destination(trip.getDestination())
                            .busName(trip.getBusName())
                            .busType(trip.getBusType())
                            .departureTime(trip.getDepartureTime())
                            .arrivalTime(trip.getArrivalTime())
                            .fare(trip.getFare())
                            .availableSeatCount(availableCount)
                            .build();
                })
                .toList();
    }

    /**
     * Seat map = permanent truth (database) + temporary holds (Redis).
     *   DB says BOOKED            -> BOOKED
     *   else Redis has a hold key -> HELD
     *   else                      -> AVAILABLE
     */
    public List<SeatView> getSeatMap(Long tripId) {
        if (!tripRepository.existsById(tripId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found");
        }

        List<Seat> seats = seatRepository.findByTripIdOrderBySeatNumberAsc(tripId);
        List<Integer> seatNumbers = seats.stream().map(Seat::getSeatNumber).toList();
        List<String> holders = seatLockService.getHolders(tripId, seatNumbers);

        List<SeatView> result = new ArrayList<>();
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            SeatDisplayStatus status;
            if (seat.getStatus() == SeatStatus.BOOKED) {
                status = SeatDisplayStatus.BOOKED;
            } else if (holders.get(i) != null) {
                status = SeatDisplayStatus.HELD;
            } else {
                status = SeatDisplayStatus.AVAILABLE;
            }
            result.add(new SeatView(seat.getSeatNumber(), status));
        }
        return result;
    }
}
