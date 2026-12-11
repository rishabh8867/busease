package com.busease.controller;

import com.busease.dto.BookingResponse;
import com.busease.dto.HoldSeatRequest;
import com.busease.dto.HoldSeatResponse;
import com.busease.entity.User;
import com.busease.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// DAY 4: the temporary "/confirm" endpoint is GONE. A booking can now only become
// CONFIRMED through a verified payment (PaymentController).
@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping("/hold")
    public HoldSeatResponse holdSeat(@AuthenticationPrincipal User user,
                                     @Valid @RequestBody HoldSeatRequest request) {
        return bookingService.holdSeat(user, request);
    }

    @DeleteMapping("/{bookingId}")
    public BookingResponse cancel(@AuthenticationPrincipal User user, @PathVariable Long bookingId) {
        return bookingService.cancelBooking(user, bookingId);
    }

    @GetMapping("/my")
    public List<BookingResponse> myBookings(@AuthenticationPrincipal User user) {
        return bookingService.getMyBookings(user);
    }
}
