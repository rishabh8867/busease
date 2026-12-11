package com.busease.service;

import com.busease.dto.BookingResponse;
import com.busease.dto.PaymentOrderResponse;
import com.busease.dto.VerifyPaymentRequest;
import com.busease.entity.Booking;
import com.busease.entity.Seat;
import com.busease.entity.User;
import com.busease.entity.enums.BookingStatus;
import com.busease.entity.enums.SeatStatus;
import com.busease.event.BookingConfirmedEvent;
import com.busease.payment.RazorpayClient;
import com.busease.payment.RazorpaySignatureVerifier;
import com.busease.repository.BookingRepository;
import com.busease.repository.SeatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final BookingRepository bookingRepository;
    private final SeatRepository seatRepository;
    private final SeatLockService seatLockService;
    private final BookingService bookingService;
    private final RazorpayClient razorpayClient;
    private final RazorpaySignatureVerifier signatureVerifier;
    // DAY 5: used to announce "a booking was confirmed" without knowing who is listening.
    private final ApplicationEventPublisher eventPublisher;

    // ------------------------------------------------------------------
    // STEP A: "I want to pay for my held seat" -> create a Razorpay order
    // ------------------------------------------------------------------
    @Transactional
    public PaymentOrderResponse createOrder(User currentUser, Long bookingId) {

        Booking booking = bookingService.findOwnedBooking(currentUser, bookingId);

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Booking is already " + booking.getStatus());
        }

        Long tripId = booking.getTrip().getId();
        Integer seatNumber = booking.getSeat().getSeatNumber();

        // No point taking money for a seat we no longer hold.
        if (!seatLockService.isLockedBy(tripId, seatNumber, currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your seat hold expired. Please select the seat again.");
        }

        // Calling this endpoint twice must NOT create two Razorpay orders.
        if (booking.getRazorpayOrderId() == null) {
            String orderId = razorpayClient.createOrder(toPaise(booking.getAmount()), "booking_" + booking.getId());
            booking.setRazorpayOrderId(orderId);
            bookingRepository.save(booking);
        }

        return PaymentOrderResponse.builder()
                .bookingId(booking.getId())
                .orderId(booking.getRazorpayOrderId())
                .amountInPaise(toPaise(booking.getAmount()))
                .currency("INR")
                .keyId(razorpayClient.getKeyId())
                .holdSecondsRemaining(seatLockService.getRemainingSeconds(tripId, seatNumber))
                .build();
    }

    // ------------------------------------------------------------------
    // STEP B1: the BROWSER tells us "payment done" (with proof = signature)
    // ------------------------------------------------------------------
    @Transactional
    public BookingResponse verifyAndConfirm(User currentUser, VerifyPaymentRequest request) {

        // The caller may only verify payments for their OWN booking.
        if (!bookingRepository.existsByRazorpayOrderIdAndUserId(request.getOrderId(), currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }

        if (!signatureVerifier.isValidPaymentSignature(
                request.getOrderId(), request.getPaymentId(), request.getSignature())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid payment signature");
        }

        return confirmPayment(request.getOrderId(), request.getPaymentId());
    }

    // ------------------------------------------------------------------
    // STEP B2: RAZORPAY'S SERVER tells us "payment done" (webhook) - or step B1 above.
    // Both roads end here, and they may BOTH arrive, even at the same instant.
    // So this method must be IDEMPOTENT: running it twice = same result as once.
    // ------------------------------------------------------------------
    @Transactional
    public BookingResponse confirmPayment(String orderId, String paymentId) {

        // Lock this booking row until we finish. A second caller waits here,
        // then sees the updated status below and does nothing.
        Booking booking = bookingRepository.findByRazorpayOrderIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No booking found for this order"));

        // 1) Already done? Then this is a duplicate. Do nothing, report success.
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            log.info("Duplicate payment notification for booking {} - ignored", booking.getId());
            return bookingService.toResponse(booking);
        }

        // 2) Normal case: waiting for payment.
        if (booking.getStatus() == BookingStatus.PENDING) {
            return confirmPendingBooking(booking, paymentId);
        }

        // 3) Booking is CANCELLED/FAILED but money arrived anyway -> give it back (once).
        log.warn("Payment {} arrived for booking {} which is {} - refunding",
                paymentId, booking.getId(), booking.getStatus());
        refundOnce(booking, paymentId);
        return bookingService.toResponse(booking);
    }

    private BookingResponse confirmPendingBooking(Booking booking, String paymentId) {

        Seat seat = booking.getSeat();
        Long tripId = booking.getTrip().getId();
        Long userId = booking.getUser().getId();
        Integer seatNumber = seat.getSeatNumber();

        boolean holdIsStillOurs = seatLockService.isLockedBy(tripId, seatNumber, userId);

        if (!holdIsStillOurs) {
            // The 5-minute hold ran out before the money arrived (slow bank, user took too long).
            // The seat may still be free: if so, re-take it for this user and carry on.
            boolean seatStillFree = seat.getStatus() == SeatStatus.AVAILABLE
                    && seatLockService.tryLock(tripId, seatNumber, userId);

            if (!seatStillFree) {
                // Someone else got the seat in the meantime. The customer paid for nothing -> refund.
                log.warn("Seat {} on trip {} was lost before payment {} arrived - refunding",
                        seatNumber, tripId, paymentId);
                refundOnce(booking, paymentId);
                booking.setStatus(BookingStatus.FAILED);
                bookingRepository.save(booking);
                return bookingService.toResponse(booking);
            }
        }

        // Make it permanent. (@Version on Seat is still our last line of defence.)
        seat.setStatus(SeatStatus.BOOKED);
        seatRepository.saveAndFlush(seat);

        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setRazorpayPaymentId(paymentId);
        bookingRepository.save(booking);

        seatLockService.unlock(tripId, seatNumber, userId);

        // DAY 5: announce it. Spring holds this event until the transaction has really COMMITTED,
        // and only then does BookingEventPublisher send it to Kafka (see that class for why).
        eventPublisher.publishEvent(BookingConfirmedEvent.of(
                booking.getId(), userId, booking.getUser().getEmail(), tripId, seatNumber, booking.getAmount()));

        return bookingService.toResponse(booking);
    }

    // Refund must also be idempotent: if razorpayPaymentId is already filled in,
    // we have already dealt with a payment for this booking.
    private void refundOnce(Booking booking, String paymentId) {
        if (booking.getRazorpayPaymentId() != null) {
            return;
        }
        razorpayClient.refundPayment(paymentId, toPaise(booking.getAmount()));
        booking.setRazorpayPaymentId(paymentId);
        bookingRepository.save(booking);
    }

    // Rs 450.00 -> 45000 paise. Money is a BigDecimal, never a double.
    private static long toPaise(BigDecimal amount) {
        return amount.movePointRight(2).longValueExact();
    }
}
