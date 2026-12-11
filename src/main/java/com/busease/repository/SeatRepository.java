package com.busease.repository;

import com.busease.entity.Seat;
import com.busease.entity.enums.SeatStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    List<Seat> findByTripIdOrderBySeatNumberAsc(Long tripId);
    List<Seat> findByTripIdAndStatus(Long tripId, SeatStatus status);

    // Spring builds the SQL from the method name: WHERE trip_id = ? AND seat_number = ?
    Optional<Seat> findByTripIdAndSeatNumber(Long tripId, Integer seatNumber);

    // Reads ONLY the status column, straight from the database.
    // We use this for the "check again after locking" step, so we never
    // accidentally get an older, cached copy of the Seat object.
    @Query("select s.status from Seat s where s.id = :id")
    SeatStatus findStatusById(@Param("id") Long id);
}
