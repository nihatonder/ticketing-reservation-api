package com.nonder.ticketing.audit;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
@RequiredArgsConstructor
public class AuditService {

    private static final int MAX_USER_AGENT_LENGTH = 255;

    private final AuditLogRepository auditLogRepository;

    /** Runs in the caller's transaction, so that an action and its audit log are saved together or not at all. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long actorId, AuditAction action, Long resourceId) {
        String ip = null;
        String userAgent = null;
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            HttpServletRequest request = attributes.getRequest();
            ip = request.getRemoteAddr();
            userAgent = shorten(request.getHeader(HttpHeaders.USER_AGENT));
        }
        auditLogRepository.save(new AuditLogEntity(actorId, action, resourceId, ip, userAgent));
    }

    private String shorten(String userAgent) {
        if (userAgent == null || userAgent.length() <= MAX_USER_AGENT_LENGTH) {
            return userAgent;
        }
        return userAgent.substring(0, MAX_USER_AGENT_LENGTH);
    }
}