package com.nonder.ticketing.reservation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "idempotency_key")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class IdempotencyKeyEntity {

    private static final Duration TTL = Duration.ofHours(24);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    @Column(name = "idempotency_key")
    private UUID key;

    private String endpoint;
    private String requestHash;
    private String responseHash;
    private Long reservationId;
    private int status;
    private Instant createdAt;
    private long ttlSeconds;

    IdempotencyKeyEntity(Long userId, UUID key, String endpoint,
                         String requestHash, String responseHash, Long reservationId) {
        this.userId = userId;
        this.key = key;
        this.endpoint = endpoint;
        this.requestHash = requestHash;
        this.responseHash = responseHash;
        this.reservationId = reservationId;
        this.status = HttpStatus.CREATED.value();
        this.createdAt = Instant.now();
        this.ttlSeconds = TTL.toSeconds();
    }

    boolean isExpired() {
        return createdAt.plusSeconds(ttlSeconds).isBefore(Instant.now());
    }
}