package com.harsha.ticketing.integration;

import com.harsha.ticketing.entity.*;
import com.harsha.ticketing.repository.*;
import com.harsha.ticketing.service.BookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Testcontainers
class ConcurrencyIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired private BookingService bookingService;
    @Autowired private EventRepository eventRepository;
    @Autowired private SeatRepository seatRepository;
    @Autowired private BookingRepository bookingRepository;

    @Test
    void guaranteesZeroDoubleBookingsUnderHighConcurrency() throws InterruptedException {
        bookingRepository.deleteAll();
        Event event = eventRepository.save(Event.builder().title("Test Concert").venue("Arena").eventDate(LocalDateTime.now()).totalSeats(1).build());
        Seat seat = seatRepository.save(Seat.builder().eventId(event.getId()).seatNumber("V0").price(BigDecimal.TEN).status(SeatStatus.AVAILABLE).build());

        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            String userId = "user-" + i;
            pool.submit(() -> {
                try {
                    bookingService.lockSeat(event.getId(), seat.getId(), userId);
                    bookingService.confirmBooking(event.getId(), seat.getId(), userId, UUID.randomUUID().toString());
                } catch (Exception ignored) {
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.SECONDS);
        pool.shutdown();
        assertEquals(1, bookingRepository.count());
    }
}
