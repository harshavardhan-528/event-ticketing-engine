package com.harsha.ticketing.config;

import com.harsha.ticketing.entity.*;
import com.harsha.ticketing.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {
    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;

    @Override
    public void run(String... args) {
        if (eventRepository.count() == 0) {
            seedEvent("Coldplay: Music of the Spheres Tour", "DY Patil Stadium, Mumbai", LocalDateTime.now().plusDays(12), 40);
            seedEvent("IND vs AUS — T20 International Final", "Chinnaswamy Stadium, Bengaluru", LocalDateTime.now().plusDays(20), 40);
            seedEvent("Arijit Singh Live in Concert", "Gachibowli Arena, Hyderabad", LocalDateTime.now().plusDays(28), 40);
        }
    }

    private void seedEvent(String title, String venue, LocalDateTime date, int count) {
        Event event = eventRepository.save(Event.builder()
                .title(title).venue(venue).eventDate(date).totalSeats(count).build());
        List<Seat> seats = new ArrayList<>();
        String[] rows = {"VIP", "PREM", "STD1", "STD2"};
        for (int r = 0; r < rows.length; r++) {
            BigDecimal price = r == 0 ? new BigDecimal("4500") : (r == 1 ? new BigDecimal("2500") : new BigDecimal("1200"));
            for (int c = 1; c <= 10; c++) {
                seats.add(Seat.builder()
                        .eventId(event.getId())
                        .seatNumber(rows[r] + "-" + String.format("%02d", c))
                        .price(price)
                        .status(SeatStatus.AVAILABLE)
                        .build());
            }
        }
        seatRepository.saveAll(seats);
    }
}
