package com.harsha.ticketing.repository;

import com.harsha.ticketing.entity.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID> {}
