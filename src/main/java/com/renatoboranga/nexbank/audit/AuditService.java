package com.renatoboranga.nexbank.audit;

import com.renatoboranga.nexbank.shared.web.PageResponse;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class AuditService {

    private final AuditRepository repository;

    public AuditService(AuditRepository repository) {
        this.repository = repository;
    }

    public void record(String action, String entityType, String entityId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String actor = authentication == null || !authentication.isAuthenticated()
                ? "system"
                : authentication.getName();
        repository.save(new AuditEvent(action, actor, entityType, entityId));
    }

    public PageResponse<Response> list(Pageable pageable) {
        return PageResponse.from(repository.findAll(pageable).map(Response::from));
    }

    public record Response(
            UUID id, String action, String actor, String entityType, String entityId, Instant occurredAt) {
        static Response from(AuditEvent event) {
            return new Response(event.getId(), event.getAction(), event.getActor(),
                    event.getEntityType(), event.getEntityId(), event.getOccurredAt());
        }
    }
}
