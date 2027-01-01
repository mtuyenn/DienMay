package com.dienmay.inventory.repository;

import com.dienmay.inventory.entity.GoodsReceiptAttachment;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GoodsReceiptAttachmentRepository extends JpaRepository<GoodsReceiptAttachment, Long> {
    long countByReceiptId(Long receiptId);

    @EntityGraph(attributePaths = {"uploadedBy"})
    List<GoodsReceiptAttachment> findAllByReceiptIdOrderByUploadedAtDescIdDesc(Long receiptId);
}
