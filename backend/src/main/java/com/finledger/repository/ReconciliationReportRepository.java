package com.finledger.repository;

import com.finledger.domain.entity.ReconciliationReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationReportRepository extends JpaRepository<ReconciliationReport, Long> {
    Page<ReconciliationReport> findAllByOrderByRunDateDesc(Pageable pageable);
}
