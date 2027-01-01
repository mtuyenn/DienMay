package com.dienmay.inventory.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "goods_receipt_draft_serial")
public class GoodsReceiptDraftSerial {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receipt_item_id", nullable = false)
    private GoodsReceiptItem receiptItem;

    @Column(name = "serial_no", nullable = false, length = 60)
    private String serialNo;

    public Long getId() { return id; }
    public GoodsReceiptItem getReceiptItem() { return receiptItem; }
    public void setReceiptItem(GoodsReceiptItem receiptItem) { this.receiptItem = receiptItem; }
    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }
}
