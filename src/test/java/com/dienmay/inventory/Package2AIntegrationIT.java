package com.dienmay.inventory;

import com.dienmay.catalog.dto.ProductForm;
import com.dienmay.catalog.entity.SerialType;
import com.dienmay.catalog.service.ProductService;
import com.dienmay.common.exception.BusinessException;
import com.dienmay.inventory.dto.*;
import com.dienmay.inventory.security.InventoryActor;
import com.dienmay.inventory.service.*;
import com.dienmay.sales.security.SalesActor;
import com.dienmay.support.MySqlIntegrationTestBase;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.*;

class Package2AIntegrationIT extends MySqlIntegrationTestBase {
    @Autowired JdbcTemplate jdbc;
    @Autowired ProductService productService;
    @Autowired GoodsReceiptService receiptService;
    @Autowired GoodsReceiptSeedService seedReceipts;
    @Autowired StockService stockService;

    String prefix;
    long branchA, branchB, branchInactive, adminId, cashierId, supplierId, categoryId, brandId;
    final List<Long> createdProducts = new ArrayList<>();
    final List<Long> createdReceipts = new ArrayList<>();

    long id(String sql, Object... args) { return jdbc.queryForObject(sql, Long.class, args); }

    @BeforeEach void setup() {
        prefix = "P2A" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        jdbc.update("INSERT INTO branch(code,name,active) VALUES (?,?,true)", prefix + "A", prefix + " Branch A");
        jdbc.update("INSERT INTO branch(code,name,active) VALUES (?,?,true)", prefix + "B", prefix + " Branch B");
        jdbc.update("INSERT INTO branch(code,name,active) VALUES (?,?,false)", prefix + "X", prefix + " Inactive");
        branchA = id("SELECT id FROM branch WHERE code=?", prefix + "A");
        branchB = id("SELECT id FROM branch WHERE code=?", prefix + "B");
        branchInactive = id("SELECT id FROM branch WHERE code=?", prefix + "X");
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,'hash','Admin P2A' FROM role WHERE code='ADMIN'", branchA, prefix + "ADM");
        jdbc.update("INSERT INTO employee(branch_id,role_id,username,password_hash,full_name) SELECT ?,id,?,'hash','Cashier P2A' FROM role WHERE code='STAFF'", branchA, prefix + "CSH");
        adminId = id("SELECT id FROM employee WHERE username=?", prefix + "ADM");
        cashierId = id("SELECT id FROM employee WHERE username=?", prefix + "CSH");
        jdbc.update("INSERT INTO supplier(name,active) VALUES (?,true)", prefix + " Supplier");
        supplierId = id("SELECT id FROM supplier WHERE name=?", prefix + " Supplier");
        jdbc.update("INSERT INTO category(name) VALUES (?)", prefix + "Cat");
        categoryId = id("SELECT id FROM category WHERE name=?", prefix + "Cat");
        jdbc.update("INSERT INTO brand(name) VALUES (?)", prefix + "Brand");
        brandId = id("SELECT id FROM brand WHERE name=?", prefix + "Brand");
    }

    @AfterEach void cleanup() {
        for (Long rid : createdReceipts) {
            jdbc.update("DELETE FROM goods_receipt_audit_log WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM serial_history WHERE ref_id=? AND ref_type='GOODS_RECEIPT'", rid);
            jdbc.update("DELETE FROM serial_item WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM goods_receipt_item WHERE receipt_id=?", rid);
            jdbc.update("DELETE FROM goods_receipt WHERE id=?", rid);
        }
        for (Long pid : createdProducts) {
            jdbc.update("DELETE FROM stock_movement WHERE product_id=?", pid);
            jdbc.update("DELETE FROM serial_item WHERE product_id=?", pid);
            jdbc.update("DELETE FROM stock_quantity WHERE product_id=?", pid);
            jdbc.update("DELETE FROM product WHERE id=?", pid);
        }
        jdbc.update("DELETE FROM supplier WHERE id=?", supplierId);
        jdbc.update("DELETE FROM employee WHERE id IN (?,?)", adminId, cashierId);
        jdbc.update("DELETE FROM branch WHERE id IN (?,?,?)", branchA, branchB, branchInactive);
        jdbc.update("DELETE FROM category WHERE id=?", categoryId);
        jdbc.update("DELETE FROM brand WHERE id=?", brandId);
    }

    private ProductForm newProductForm(String sku, String name, boolean serial, SerialType type) {
        ProductForm f = new ProductForm();
        f.setSku(sku);
        f.setName(name);
        f.setCategoryId(categoryId);
        f.setBrandId(brandId);
        f.setPrice(new BigDecimal("1250000"));
        f.setWarrantyMonths(12);
        f.setTracksSerial(serial);
        f.setSerialType(type);
        return f;
    }

    @Test void receiptAndProductHistory_onIsolatedMySql() {
        // 1. NK-04: Tạo sản phẩm mới (không làm tăng tồn kho)
        var acc = productService.create(newProductForm(prefix + "-ACC", "Phụ kiện mới 2A", false, null));
        createdProducts.add(acc.getId());
        assertThat(stockService.getAvailableQuantity(branchA, acc.getId())).isZero();
        assertThat(stockService.getAvailableQuantity(branchB, acc.getId())).isZero();

        var phone = productService.create(newProductForm(prefix + "-IMEI", "Điện thoại mới 2A", true, SerialType.IMEI));
        createdProducts.add(phone.getId());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM serial_item WHERE product_id=?", Long.class, phone.getId())).isZero();

        // 2. Nhập kho sản phẩm mới (cả phụ kiện & IMEI 15 chữ số Luhn) vào Branch A và Branch B
        InventoryActor adminInv = new InventoryActor(adminId, branchA, Set.of("ROLE_ADMIN"));
        GoodsReceiptForm recA = new GoodsReceiptForm();
        recA.setBranchId(branchA);
        recA.setSupplierId(supplierId);
        recA.setNote("Nhập test 2A chi nhánh A");
        ReceiptLineForm lineAccA = new ReceiptLineForm();
        lineAccA.setProductId(acc.getId());
        lineAccA.setQuantity("2");
        lineAccA.setUnitCost("300000");
        ReceiptLineForm lineImeiA = new ReceiptLineForm();
        lineImeiA.setProductId(phone.getId());
        lineImeiA.setUnitCost("9500000");
        lineImeiA.setSerialText("490154203237518\n356938035643809");
        recA.setLines(List.of(lineAccA, lineImeiA));
        Long receiptIdA = seedReceipts.create(recA, adminInv);
        createdReceipts.add(receiptIdA);

        GoodsReceiptForm recB = new GoodsReceiptForm();
        recB.setBranchId(branchB);
        recB.setSupplierId(supplierId);
        ReceiptLineForm lineAccB = new ReceiptLineForm();
        lineAccB.setProductId(acc.getId());
        lineAccB.setQuantity("9");
        lineAccB.setUnitCost("300000");
        recB.setLines(List.of(lineAccB));
        Long receiptIdB = seedReceipts.create(recB, adminInv);
        createdReceipts.add(receiptIdB);

        assertThat(stockService.getAvailableQuantity(branchA, acc.getId())).isEqualTo(2);
        assertThat(stockService.getAvailableQuantity(branchB, acc.getId())).isEqualTo(9);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM serial_item WHERE product_id=? AND branch_id=? AND status='IN_STOCK'", Long.class, phone.getId(), branchA)).isEqualTo(2L);

        // 4. NK-05: Chỉnh sửa sản phẩm đã có lịch sử kho -> chặn đổi tracksSerial, cho phép sửa tên
        ProductForm badEdit = newProductForm(phone.getSku(), "Đổi chế độ Serial", false, null);
        assertThatThrownBy(() -> productService.update(phone.getId(), badEdit))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("Serial");

        ProductForm safeEdit = newProductForm(phone.getSku(), "Điện thoại mới 2A (Đã sửa tên)", true, SerialType.IMEI);
        var updated = productService.update(phone.getId(), safeEdit);
        assertThat(updated.getName()).isEqualTo("Điện thoại mới 2A (Đã sửa tên)");
        // Tồn kho & phiếu nhập đã hoàn tất không bị ảnh hưởng
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM serial_item WHERE product_id=? AND branch_id=? AND status='IN_STOCK'", Long.class, phone.getId(), branchA)).isEqualTo(2L);
        assertThat(receiptService.getById(receiptIdA, adminInv).items()).hasSize(2);

    }
}
