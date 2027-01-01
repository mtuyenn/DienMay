package com.dienmay.inventory.repository;

import com.dienmay.inventory.entity.GoodsReceiptAuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GoodsReceiptAuditLogRepository extends JpaRepository<GoodsReceiptAuditLog, Long> {
    @EntityGraph(attributePaths = {"actor"})
    List<GoodsReceiptAuditLog> findAllByReceiptIdOrderByCreatedAtDescIdDesc(Long receiptId);
}
