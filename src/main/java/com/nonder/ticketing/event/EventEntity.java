package com.nonder.ticketing.event;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "event")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class EventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long ownerId;
    private String title;
    private String venue;
    private Instant startsAt;
    private Instant endsAt;
    private int capacity;
    private boolean published;

    @Version
    private long version;

    EventEntity(Long ownerId, String title, String venue, Instant startsAt, Instant endsAt, int capacity) {
        this.ownerId = ownerId;
        update(title, venue, startsAt, endsAt, capacity);
    }

    final void update(String title, String venue, Instant startsAt, Instant endsAt, int capacity) {
        this.title = title;
        this.venue = venue;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.capacity = capacity;
    }

    void publish() {
        this.published = true;
    }
}