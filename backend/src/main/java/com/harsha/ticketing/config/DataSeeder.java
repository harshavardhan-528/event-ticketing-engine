package com.harsha.ticketing.config;

import com.harsha.ticketing.entity.*;
import com.harsha.ticketing.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {
    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;

    @Override
    public void run(String... args) {
        if (eventRepository.count() == 0) {
            Event event = eventRepository.save(Event.builder()
                    .title("Coldplay Live Tour - Tirupati Arena")
                    .venue("Main Stadium")
                    .eventDate(LocalDateTime.now().plusDays(15))
                    .totalSeats(20)
                    .build());

            List<Seat> seats = new ArrayList<>();
            for (int i = 1; i <= 20; i++) {
                seats.add(Seat.builder()
                        .eventId(event.getId())
                        .seatNumber("A" + i)
                        .price(new BigDecimal("1500.00"))
                        .status(SeatStatus.AVAILABLE)
                        .build());
            }
            seatRepository.saveAll(seats);
        }
    }
}
