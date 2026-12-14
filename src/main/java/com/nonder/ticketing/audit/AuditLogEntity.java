package com.nonder.ticketing.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "audit_log")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class AuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long actorId;

    @Enumerated(EnumType.STRING)
    private AuditAction action;

    private String resourceType;
    private Long resourceId;
    private String ip;
    private String userAgent;
    private Instant createdAt;

    AuditLogEntity(Long actorId, AuditAction action, Long resourceId, String ip, String userAgent) {
        this.actorId = actorId;
        this.action = action;
        this.resourceType = action.getResourceType();
        this.resourceId = resourceId;
        this.ip = ip;
        this.userAgent = userAgent;
        this.createdAt = Instant.now();
    }
}