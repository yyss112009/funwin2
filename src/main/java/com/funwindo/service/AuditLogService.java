package com.funwindo.service;

import com.funwindo.domain.entity.AuditLog;
import com.funwindo.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

@Service
public class AuditLogService {

    private final AuditLogRepository repository;

    public AuditLogService(AuditLogRepository repository) {
        this.repository = repository;
    }

    public void record(String actorUsername, String actionType, String entityName, String entityId, String summary) {
        AuditLog log = new AuditLog();
        log.setActorUsername(actorUsername == null || actorUsername.isBlank() ? "system" : actorUsername);
        log.setActionType(actionType);
        log.setEntityName(entityName);
        log.setEntityId(entityId);
        log.setSummary(summary);
        repository.save(log);
    }
}
