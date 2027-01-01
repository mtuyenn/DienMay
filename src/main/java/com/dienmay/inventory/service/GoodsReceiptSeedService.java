package com.dienmay.inventory.service;

import com.dienmay.inventory.dto.GoodsReceiptForm;
import com.dienmay.inventory.security.InventoryActor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tạo tồn ban đầu cho bộ dữ liệu mẫu và kiểm thử, không dùng cho phiếu của nhân viên. */
@Service
@Profile("(demo | test) & !prod & !dev & !perf")
public class GoodsReceiptSeedService {
    private final GoodsReceiptService receipts;

    public GoodsReceiptSeedService(GoodsReceiptService receipts) {
        this.receipts = receipts;
    }

    @Transactional
    public Long create(GoodsReceiptForm form, InventoryActor actor) {
        return receipts.createSeedReceipt(form, actor);
    }
}
