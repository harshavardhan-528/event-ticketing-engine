package com.harsha.ticketing.service;

import com.harsha.ticketing.entity.*;
import com.harsha.ticketing.exception.SeatConflictException;
import com.harsha.ticketing.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.*;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private SeatRepository seatRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @InjectMocks private BookingService bookingService;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void returnsExistingBookingOnIdempotencyRetry() {
        UUID eventId = UUID.randomUUID(), seatId = UUID.randomUUID();
        Booking existing = Booking.builder().id(UUID.randomUUID()).seatId(seatId).build();
        when(bookingRepository.findByIdempotencyKey("key-123")).thenReturn(Optional.of(existing));

        Booking result = bookingService.confirmBooking(eventId, seatId, "user1", "key-123");
        assertEquals(existing.getId(), result.getId());
        verify(seatRepository, never()).findByIdWithPessimisticLock(any());
    }

    @Test
    void throwsConflictWhenRedisLockExpiredDuringCheckout() {
        UUID eventId = UUID.randomUUID(), seatId = UUID.randomUUID();
        Seat seat = Seat.builder().id(seatId).eventId(eventId).price(BigDecimal.TEN).status(SeatStatus.AVAILABLE).build();
        when(bookingRepository.findByIdempotencyKey("key-999")).thenReturn(Optional.empty());
        when(seatRepository.findByIdWithPessimisticLock(seatId)).thenReturn(Optional.of(seat));
        when(valueOperations.get("seat_lock:" + eventId + ":" + seatId)).thenReturn("user2");

        assertThrows(SeatConflictException.class,
                () -> bookingService.confirmBooking(eventId, seatId, "user1", "key-999"));
    }
}
