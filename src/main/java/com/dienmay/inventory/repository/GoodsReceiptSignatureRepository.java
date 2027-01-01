package com.dienmay.inventory.repository;

import com.dienmay.inventory.entity.GoodsReceiptSignature;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GoodsReceiptSignatureRepository extends JpaRepository<GoodsReceiptSignature, Long> {
    @EntityGraph(attributePaths = {"employee"})
    List<GoodsReceiptSignature> findAllByReceiptIdOrderBySignedAtDescIdDesc(Long receiptId);

    @Query("""
        select distinct s.signerRole from GoodsReceiptSignature s
        where s.receipt.id = :receiptId and s.invalidatedAt is null and s.contentHash = :contentHash
        """)
    List<String> findActiveRoles(@Param("receiptId") Long receiptId, @Param("contentHash") String contentHash);

    @Modifying
    @Query("update GoodsReceiptSignature s set s.invalidatedAt = :now, s.invalidationReason = :reason where s.receipt.id = :receiptId and s.invalidatedAt is null")
    int invalidateAllActive(@Param("receiptId") Long receiptId, @Param("now") LocalDateTime now, @Param("reason") String reason);

    @Modifying
    @Query("update GoodsReceiptSignature s set s.invalidatedAt = :now, s.invalidationReason = :reason where s.receipt.id = :receiptId and s.signerRole = :role and s.invalidatedAt is null")
    int invalidateActiveByRole(@Param("receiptId") Long receiptId, @Param("role") String role, @Param("now") LocalDateTime now, @Param("reason") String reason);
}
