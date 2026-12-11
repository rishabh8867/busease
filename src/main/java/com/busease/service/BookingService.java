package com.busease.service;

import com.busease.dto.BookingResponse;
import com.busease.dto.HoldSeatRequest;
import com.busease.dto.HoldSeatResponse;
import com.busease.entity.Booking;
import com.busease.entity.Seat;
import com.busease.entity.Trip;
import com.busease.entity.User;
import com.busease.entity.enums.BookingStatus;
import com.busease.entity.enums.SeatStatus;
import com.busease.repository.BookingRepository;
import com.busease.repository.SeatRepository;
import com.busease.repository.TripRepository;
import com.busease.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final SeatLockService seatLockService;
    private final SeatRepository seatRepository;
    private final TripRepository tripRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;

    // ------------------------------------------------------------------
    // Step 1: user picks a seat -> HOLD it (Redis) + create a PENDING booking (DB)
    // (unchanged from Day 3)
    // ------------------------------------------------------------------
    public HoldSeatResponse holdSeat(User currentUser, HoldSeatRequest request) {

        Trip trip = tripRepository.findById(request.getTripId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"));

        Seat seat = seatRepository.findByTripIdAndSeatNumber(trip.getId(), request.getSeatNumber())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Seat not found on this trip"));

        if (seat.getStatus() == SeatStatus.BOOKED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Seat is already booked");
        }

        boolean gotLock = seatLockService.tryLock(trip.getId(), seat.getSeatNumber(), currentUser.getId());
        if (!gotLock) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Seat is currently held by another user. Try again in a few minutes.");
        }

        try {
            if (seatRepository.findStatusById(seat.getId()) == SeatStatus.BOOKED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Seat was just booked by someone else");
            }

            Booking booking = Booking.builder()
                    .user(userRepository.getReferenceById(currentUser.getId()))
                    .trip(trip)
                    .seat(seat)
                    .amount(trip.getFare())
                    .status(BookingStatus.PENDING)
                    .build();
            bookingRepository.save(booking);

            return HoldSeatResponse.builder()
                    .bookingId(booking.getId())
                    .tripId(trip.getId())
                    .seatNumber(seat.getSeatNumber())
                    .amount(booking.getAmount())
                    .holdSecondsRemaining(SeatLockService.LOCK_TTL.toSeconds())
                    .build();

        } catch (RuntimeException e) {
            seatLockService.unlock(trip.getId(), seat.getSeatNumber(), currentUser.getId());
            throw e;
        }
    }

    // ------------------------------------------------------------------
    // User changes their mind -> release the seat immediately
    // ------------------------------------------------------------------
    @Transactional
    public BookingResponse cancelBooking(User currentUser, Long bookingId) {

        Booking booking = findOwnedBooking(currentUser, bookingId);

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only pending bookings can be cancelled");
        }

        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);

        seatLockService.unlock(booking.getTrip().getId(), booking.getSeat().getSeatNumber(), currentUser.getId());

        return toResponse(booking);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(User currentUser) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(currentUser.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // ------------------------------------------------------------------
    // helpers (now public: PaymentService uses them too)
    // ------------------------------------------------------------------

    // Same "not found" for "doesn't exist" and "belongs to someone else".
    public Booking findOwnedBooking(User currentUser, Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        if (!booking.getUser().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found");
        }
        return booking;
    }

    // Call this inside a transaction: it reads lazily-loaded trip and seat.
    public BookingResponse toResponse(Booking booking) {
        return BookingResponse.builder()
                .bookingId(booking.getId())
                .tripId(booking.getTrip().getId())
                .seatNumber(booking.getSeat().getSeatNumber())
                .amount(booking.getAmount())
                .status(booking.getStatus().name())
                .createdAt(booking.getCreatedAt())
                .build();
    }
}
