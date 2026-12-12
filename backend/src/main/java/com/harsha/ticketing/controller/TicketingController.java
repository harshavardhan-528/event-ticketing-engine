package com.harsha.ticketing.controller;

import com.harsha.ticketing.entity.*;
import com.harsha.ticketing.repository.*;
import com.harsha.ticketing.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class TicketingController {
    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;
    private final BookingService bookingService;

    @GetMapping("/events")
    public List<Event> getEvents() {
        return eventRepository.findAll();
    }

    @GetMapping("/events/{eventId}/seats")
    public List<Seat> getSeats(@PathVariable UUID eventId) {
        return seatRepository.findByEventIdOrderBySeatNumberAsc(eventId);
    }

    @PostMapping("/events/{eventId}/seats/{seatId}/lock")
    public ResponseEntity<Map<String, String>> lockSeat(
            @PathVariable UUID eventId,
            @PathVariable UUID seatId,
            @RequestBody Map<String, String> body) {
        bookingService.lockSeat(eventId, seatId, body.get("userId"));
        return ResponseEntity.ok(Map.of("message", "Seat locked for 5 minutes"));
    }

    @PostMapping("/bookings/confirm")
    public ResponseEntity<Booking> confirmBooking(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody Map<String, String> body) {
        Booking booking = bookingService.confirmBooking(
                UUID.fromString(body.get("eventId")),
                UUID.fromString(body.get("seatId")),
                body.get("userId"),
                idempotencyKey
        );
        return ResponseEntity.ok(booking);
    }
}
