package com.busease.repository;

import com.busease.entity.Booking;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByRazorpayPaymentId(String razorpayPaymentId);

    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);

    // Does this user own the booking that has this Razorpay order?
    boolean existsByRazorpayOrderIdAndUserId(String razorpayOrderId, Long userId);

    // SELECT ... FOR UPDATE: locks this booking ROW until our transaction ends.
    // If the browser's /verify call and Razorpay's webhook arrive at the same moment,
    // the second one waits here, then sees "already CONFIRMED" and does nothing.
    // Must be called inside a @Transactional method.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.razorpayOrderId = :orderId")
    Optional<Booking> findByRazorpayOrderIdForUpdate(@Param("orderId") String orderId);
}
