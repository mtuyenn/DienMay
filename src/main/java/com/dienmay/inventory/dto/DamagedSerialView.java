package com.dienmay.inventory.dto;

public record DamagedSerialView(Long branchId, String branchName, Long productId,
                                String sku, String productName, String serialNo) {
}
