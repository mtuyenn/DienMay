package com.dienmay.inventory.repository;

import com.dienmay.inventory.entity.GoodsReceiptDraftSerial;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GoodsReceiptDraftSerialRepository extends JpaRepository<GoodsReceiptDraftSerial, Long> {
    @Query("select ds from GoodsReceiptDraftSerial ds join fetch ds.receiptItem ri where ri.receipt.id = :receiptId order by ds.id asc")
    List<GoodsReceiptDraftSerial> findAllByReceiptId(@Param("receiptId") Long receiptId);

    @Modifying
    @Query("delete from GoodsReceiptDraftSerial ds where ds.receiptItem.id in (select ri.id from GoodsReceiptItem ri where ri.receipt.id = :receiptId)")
    void deleteAllByReceiptId(@Param("receiptId") Long receiptId);
}
