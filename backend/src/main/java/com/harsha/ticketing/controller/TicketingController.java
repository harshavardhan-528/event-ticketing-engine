package com.harsha.ticketing.controller;

import com.harsha.ticketing.entity.*;
import com.harsha.ticketing.repository.*;
import com.harsha.ticketing.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class TicketingController {
    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;
    private final BookingRepository bookingRepository;
    private final BookingService bookingService;
    private final StringRedisTemplate redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;

    @GetMapping("/events")
    public List<Event> getEvents() {
        return eventRepository.findAll();
    }

    @GetMapping("/events/{eventId}/seats")
    public List<Seat> getSeats(@PathVariable UUID eventId) {
        return seatRepository.findByEventIdOrderBySeatNumberAsc(eventId);
    }

    @GetMapping("/bookings")
    public List<Booking> getAllBookings() {
        return bookingRepository.findAll();
    }

    @PostMapping("/events/{eventId}/seats/{seatId}/lock")
    public ResponseEntity<Map<String, String>> lockSeat(
            @PathVariable UUID eventId, @PathVariable UUID seatId, @RequestBody Map<String, String> body) {
        bookingService.lockSeat(eventId, seatId, body.get("userId"));
        return ResponseEntity.ok(Map.of("message", "Seat locked for 5 minutes"));
    }

    @DeleteMapping("/events/{eventId}/seats/{seatId}/lock")
    public ResponseEntity<Map<String, String>> releaseSeat(
            @PathVariable UUID eventId, @PathVariable UUID seatId, @RequestParam String userId) {
        String lockKey = "seat_lock:" + eventId + ":" + seatId;
        String holder = redisTemplate.opsForValue().get(lockKey);
        if (userId.equals(holder)) {
            redisTemplate.delete(lockKey);
            messagingTemplate.convertAndSend("/topic/events/" + eventId,
                    (Object) Map.of("seatId", seatId.toString(), "status", "AVAILABLE"));
        }
        return ResponseEntity.ok(Map.of("message", "Seat released"));
    }

    @PostMapping("/bookings/confirm")
    public ResponseEntity<Booking> confirmBooking(
            @RequestHeader("Idempotency-Key") String idempotencyKey, @RequestBody Map<String, String> body) {
        Booking booking = bookingService.confirmBooking(
                UUID.fromString(body.get("eventId")),
                UUID.fromString(body.get("seatId")),
                body.get("userId"),
                idempotencyKey
        );
        return ResponseEntity.ok(booking);
    }

    @PostMapping("/events/{eventId}/reset")
    public ResponseEntity<Map<String, String>> resetEvent(@PathVariable UUID eventId) {
        List<Seat> seats = seatRepository.findByEventIdOrderBySeatNumberAsc(eventId);
        List<Booking> allBookings = bookingRepository.findAll();
        Set<UUID> seatIds = new HashSet<>();
        for (Seat s : seats) {
            seatIds.add(s.getId());
            s.setStatus(SeatStatus.AVAILABLE);
            redisTemplate.delete("seat_lock:" + eventId + ":" + s.getId());
            messagingTemplate.convertAndSend("/topic/events/" + eventId,
                    (Object) Map.of("seatId", s.getId().toString(), "status", "AVAILABLE"));
        }
        allBookings.stream().filter(b -> seatIds.contains(b.getSeatId())).forEach(bookingRepository::delete);
        seatRepository.saveAll(seats);
        return ResponseEntity.ok(Map.of("message", "Event inventory reset to AVAILABLE"));
    }
}
