package com.finledger.service.impl;

import com.finledger.domain.entity.AuditLog;
import com.finledger.repository.AuditLogRepository;
import com.finledger.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;

    @Override
    public void log(Long actorId, String action, String entityType, Long entityId, String metadataJson) {
        AuditLog entry = AuditLog.builder()
                .actorId(actorId)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .metadata(metadataJson)
                .build();
        auditLogRepository.save(entry);
    }
}
