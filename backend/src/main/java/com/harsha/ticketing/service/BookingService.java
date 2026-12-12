package com.harsha.ticketing.service;

import com.harsha.ticketing.entity.*;
import com.harsha.ticketing.exception.SeatConflictException;
import com.harsha.ticketing.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.*;

@Service
@RequiredArgsConstructor
public class BookingService {
    private final StringRedisTemplate redisTemplate;
    private final SeatRepository seatRepository;
    private final BookingRepository bookingRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public void lockSeat(UUID eventId, UUID seatId, String userId) {
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new SeatConflictException("Seat not found"));
        if (seat.getStatus() == SeatStatus.BOOKED) {
            throw new SeatConflictException("Seat is already booked");
        }

        String lockKey = "seat_lock:" + eventId + ":" + seatId;
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(lockKey, userId, Duration.ofMinutes(5));

        if (!Boolean.TRUE.equals(acquired)) {
            throw new SeatConflictException("Seat is currently held by another user");
        }

        messagingTemplate.convertAndSend("/topic/events/" + eventId,
                (Object) Map.of("seatId", seatId.toString(), "status", "LOCKED"));
    }

    @Transactional
    public Booking confirmBooking(UUID eventId, UUID seatId, String userId, String idempotencyKey) {
        Optional<Booking> existing = bookingRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        Seat seat = seatRepository.findByIdWithPessimisticLock(seatId)
                .orElseThrow(() -> new SeatConflictException("Seat not found"));

        // Re-verify Redis lock ownership inside the DB transaction to prevent TTL expiry race conditions
        String lockKey = "seat_lock:" + eventId + ":" + seatId;
        String currentHolder = redisTemplate.opsForValue().get(lockKey);
        if (currentHolder == null || !currentHolder.equals(userId)) {
            throw new SeatConflictException("Seat lock expired or owned by another user");
        }

        if (seat.getStatus() != SeatStatus.AVAILABLE) {
            throw new SeatConflictException("Seat already booked");
        }

        seat.setStatus(SeatStatus.BOOKED);
        seatRepository.save(seat);

        Booking booking = bookingRepository.save(Booking.builder()
                .userId(userId)
                .seatId(seatId)
                .idempotencyKey(idempotencyKey)
                .build());

        redisTemplate.delete(lockKey);
        messagingTemplate.convertAndSend("/topic/events/" + eventId,
                (Object) Map.of("seatId", seatId.toString(), "status", "BOOKED"));

        return booking;
    }
}
