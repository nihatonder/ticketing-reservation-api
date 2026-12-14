package com.nonder.ticketing.event;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

interface EventRepository extends JpaRepository<EventEntity, Long> {

    List<EventEntity> findByOwnerId(Long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EventEntity e where e.id = :id")
    Optional<EventEntity> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select e from EventEntity e
            where e.published = true
              and e.startsAt between :from and :to
              and (lower(e.title) like :pattern or lower(e.venue) like :pattern)
            order by e.startsAt
            """)
    List<EventEntity> findPublished(@Param("from") Instant from,
                                    @Param("to") Instant to,
                                    @Param("pattern") String pattern);
}