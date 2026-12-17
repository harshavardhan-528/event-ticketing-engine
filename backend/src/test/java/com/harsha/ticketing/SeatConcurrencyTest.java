package com.harsha.ticketing;

import com.harsha.ticketing.entity.Event;
import com.harsha.ticketing.entity.Seat;
import com.harsha.ticketing.entity.SeatStatus;
import com.harsha.ticketing.repository.EventRepository;
import com.harsha.ticketing.repository.SeatRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
public class SeatConcurrencyTest {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private SeatRepository seatRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void fiftyThreadsRacingForSameSeat_onlyOneWins() throws InterruptedException {
        Event event = eventRepository.save(Event.builder()
                .title("Concurrency Stress Test")
                .venue("Test Arena")
                .eventDate(LocalDateTime.now().plusDays(1))
                .totalSeats(1)
                .build());

        Seat seat = seatRepository.save(Seat.builder()
                .eventId(event.getId())
                .seatNumber("VIP-99")
                .price(new BigDecimal("4500"))
                .status(SeatStatus.AVAILABLE)
                .build());

        String lockKey = "seat_lock:" + event.getId() + ":" + seat.getId();
        int threads = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        AtomicInteger winners = new AtomicInteger(0);
        AtomicInteger conflicts = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            final String user = "Bot-" + i;
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    Boolean acquired = redisTemplate.opsForValue()
                            .setIfAbsent(lockKey, user, Duration.ofMinutes(5));
                    if (Boolean.TRUE.equals(acquired)) {
                        winners.incrementAndGet();
                    } else {
                        conflicts.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();
        start.countDown();   // release all 50 threads simultaneously
        done.await();
        pool.shutdown();

        // Clean up test data
        redisTemplate.delete(lockKey);
        seatRepository.delete(seat);
        eventRepository.delete(event);

        assertEquals(1, winners.get(), "Exactly 1 thread must acquire the distributed seat lock");
        assertEquals(threads - 1, conflicts.get(), "Remaining 49 threads must be rejected");
    }
}
