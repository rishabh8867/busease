package com.busease.repository;

import com.busease.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TripRepository extends JpaRepository<Trip, Long> {

    @Query("""
            SELECT t FROM Trip t
            WHERE LOWER(t.source) = LOWER(:source)
            AND LOWER(t.destination) = LOWER(:destination)
            AND t.departureTime BETWEEN :dayStart AND :dayEnd
            ORDER BY t.departureTime ASC
            """)
    List<Trip> searchTrips(
            @Param("source") String source,
            @Param("destination") String destination,
            @Param("dayStart") LocalDateTime dayStart,
            @Param("dayEnd") LocalDateTime dayEnd
    );
}
