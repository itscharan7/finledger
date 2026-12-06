package com.finledger.service;

public interface AuditService {
    void log(Long actorId, String action, String entityType, Long entityId, String metadataJson);
}
