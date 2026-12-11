package com.busease.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Handles ONLY the temporary seat "holds" stored in Redis.
 *
 * One hold = one Redis key:
 *    key   -> "seat-lock:{tripId}:{seatNumber}"   e.g. "seat-lock:1:3"
 *    value -> the userId who holds the seat       e.g. "7"
 *    TTL   -> 5 minutes (Redis deletes the key by itself after that)
 */
@Service
@RequiredArgsConstructor
public class SeatLockService {

    // How long a user may keep a seat while paying.
    public static final Duration LOCK_TTL = Duration.ofMinutes(5);

    private static final String KEY_PREFIX = "seat-lock:";

    // Auto-configured by Spring Boot because spring-boot-starter-data-redis is on the classpath.
    private final StringRedisTemplate redisTemplate;

    // "Delete this key ONLY IF it still belongs to me", done atomically inside Redis.
    // Lua scripts run as one uninterruptible step, so nobody can sneak in between
    // the GET and the DEL.
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                    "  return redis.call('del', KEYS[1]) " +
                    "else " +
                    "  return 0 " +
                    "end",
            Long.class
    );

    private String key(Long tripId, Integer seatNumber) {
        return KEY_PREFIX + tripId + ":" + seatNumber;
    }

    /**
     * Try to grab the seat. Returns true if WE got it, false if someone else already holds it.
     * Redis command behind this: SET key value NX EX 300
     *   NX = "only set if the key does NOT exist yet"  (this is the whole trick)
     *   EX = "expire after N seconds"
     * Because "check" and "set" happen as ONE command, two users can never both succeed.
     */
    public boolean tryLock(Long tripId, Integer seatNumber, Long userId) {
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(key(tripId, seatNumber), String.valueOf(userId), LOCK_TTL);
        return Boolean.TRUE.equals(acquired);
    }

    /** Is this seat currently held by exactly this user? */
    public boolean isLockedBy(Long tripId, Integer seatNumber, Long userId) {
        String owner = redisTemplate.opsForValue().get(key(tripId, seatNumber));
        return owner != null && owner.equals(String.valueOf(userId));
    }

    /** Release the hold, but only if this user is the owner. Safe to call even if it already expired. */
    public void unlock(Long tripId, Integer seatNumber, Long userId) {
        redisTemplate.execute(UNLOCK_SCRIPT, List.of(key(tripId, seatNumber)), String.valueOf(userId));
    }

    /**
     * For the seat map: ask Redis about many seats in ONE round trip.
     * The returned list has the same order as seatNumbers.
     * An entry is null when nobody holds that seat.
     */
    public List<String> getHolders(Long tripId, List<Integer> seatNumbers) {
        if (seatNumbers.isEmpty()) {
            return List.of();
        }
        List<String> keys = seatNumbers.stream().map(n -> key(tripId, n)).toList();
        List<String> values = redisTemplate.opsForValue().multiGet(keys);
        return values != null ? values : Collections.<String>nCopies(keys.size(), null);
    }

    /** Seconds left on a hold (useful for showing a countdown timer in the UI). */
    public long getRemainingSeconds(Long tripId, Integer seatNumber) {
        Long ttl = redisTemplate.getExpire(key(tripId, seatNumber), TimeUnit.SECONDS);
        return (ttl == null || ttl < 0) ? 0 : ttl;
    }
}
