package com.finledger.controller;

import com.finledger.domain.entity.AuditLog;
import com.finledger.domain.entity.ReconciliationReport;
import com.finledger.dto.response.PageResponse;
import com.finledger.repository.AuditLogRepository;
import com.finledger.repository.ReconciliationReportRepository;
import com.finledger.service.ReconciliationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin", description = "Reconciliation reports and audit log access - ADMIN role required")
public class AdminController {

    private final ReconciliationService reconciliationService;
    private final ReconciliationReportRepository reconciliationReportRepository;
    private final AuditLogRepository auditLogRepository;

    @PostMapping("/reconciliation/run")
    @Operation(summary = "Manually trigger a reconciliation run")
    public ResponseEntity<String> runReconciliation() {
        reconciliationService.runReconciliation();
        return ResponseEntity.ok("Reconciliation run completed - see /reconciliation/reports for results");
    }

    @GetMapping("/reconciliation/reports")
    @Operation(summary = "List past reconciliation reports (paginated)")
    public ResponseEntity<PageResponse<ReconciliationReport>> getReports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = reconciliationReportRepository.findAllByOrderByRunDateDesc(PageRequest.of(page, size));
        return ResponseEntity.ok(PageResponse.from(result));
    }

    @GetMapping("/audit-logs")
    @Operation(summary = "List audit log entries, optionally filtered by entity type (paginated)")
    public ResponseEntity<PageResponse<AuditLog>> getAuditLogs(
            @RequestParam(required = false) String entityType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        var result = (entityType == null || entityType.isBlank())
                ? auditLogRepository.findAll(pageable)
                : auditLogRepository.findByEntityType(entityType, pageable);
        return ResponseEntity.ok(PageResponse.from(result));
    }
}
