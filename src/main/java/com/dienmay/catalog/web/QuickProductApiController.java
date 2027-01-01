package com.dienmay.catalog.web;

import com.dienmay.catalog.dto.*;
import com.dienmay.catalog.entity.SerialType;
import com.dienmay.catalog.service.*;
import com.dienmay.common.exception.*;
import jakarta.validation.ConstraintViolationException;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/catalog/products/quick")
@PreAuthorize("hasRole('ADMIN')")
public class QuickProductApiController {
    private final ProductService products;
    private final CategoryService categories;
    private final BrandService brands;
    private final ProductInventoryGuard inventoryGuard;

    public QuickProductApiController(ProductService products, CategoryService categories,
                                     BrandService brands, ProductInventoryGuard inventoryGuard) {
        this.products = products;
        this.categories = categories;
        this.brands = brands;
        this.inventoryGuard = inventoryGuard;
    }

    public record ChoiceItem(Long id, String name) {}
    public record QuickMetaResponse(List<ChoiceItem> categories, List<ChoiceItem> brands) {}
    public record QuickProductResponse(Long id, String sku, String name, Long categoryId, Long brandId,
                                       BigDecimal price, boolean tracksSerial, SerialType serialType,
                                       Integer warrantyMonths, String description, boolean inventoryLocked) {
        static QuickProductResponse from(ProductView view, boolean locked) {
            return new QuickProductResponse(
                view.getId(), view.getSku(), view.getName(), view.getCategoryId(), view.getBrandId(),
                view.getPrice(), view.isTracksSerial(), view.getSerialType(),
                view.getWarrantyMonths(), view.getDescription(), locked
            );
        }
    }

    @GetMapping("/meta")
    public QuickMetaResponse meta() {
        var cats = categories.list().stream().map(c -> new ChoiceItem(c.getId(), c.getName())).toList();
        var brs = brands.list().stream().map(b -> new ChoiceItem(b.getId(), b.getName())).toList();
        return new QuickMetaResponse(cats, brs);
    }

    @GetMapping("/{id}")
    public QuickProductResponse detail(@PathVariable Long id) {
        ProductView view = products.getById(id);
        return QuickProductResponse.from(view, inventoryGuard.hasInventoryData(id));
    }

    @PostMapping
    public ResponseEntity<QuickProductResponse> create(@RequestBody ProductForm form) {
        if (form == null) throw new BusinessException("Thiếu thông tin sản phẩm.");
        // Không nhận imageUrl tùy ý từ client; tạo sản phẩm không tạo tồn kho.
        form.setImageUrl(null);
        ProductView created = products.create(form);
        return ResponseEntity.status(HttpStatus.CREATED).body(QuickProductResponse.from(created, false));
    }

    @PostMapping("/{id}")
    @org.springframework.transaction.annotation.Transactional
    public QuickProductResponse update(@PathVariable Long id, @RequestBody ProductForm form) {
        if (form == null) throw new BusinessException("Thiếu thông tin sản phẩm.");
        // Khóa dòng FOR UPDATE trước khi kiểm tra khóa SKU để chống race condition đồng thời.
        ProductView current = products.getByIdForUpdate(id);
        boolean locked = inventoryGuard.hasInventoryData(id);
        if (locked) {
            String nextSku = form.getSku() == null ? null : form.getSku().trim().toUpperCase(Locale.ROOT);
            if (nextSku == null || !nextSku.equals(current.getSku())) {
                throw new BusinessException("Không được đổi SKU khi sản phẩm đã có dữ liệu kho hoặc giao dịch.");
            }
        }
        // Bảo toàn ảnh hiện có; ProductService khóa FOR UPDATE và chặn đổi tracksSerial/serialType nếu đã có dữ liệu kho.
        form.setImageUrl(current.getImageUrl());
        ProductView updated = products.update(id, form);
        return QuickProductResponse.from(updated, inventoryGuard.hasInventoryData(id));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Map<String, String>> handleBusiness(BusinessException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Map<String, String>> handleValidation(ConstraintViolationException ex) {
        String msg = ex.getConstraintViolations().stream()
            .map(v -> v.getMessage())
            .filter(Objects::nonNull)
            .findFirst()
            .orElse("Dữ liệu sản phẩm không hợp lệ.");
        return ResponseEntity.badRequest().body(Map.of("error", msg));
    }
}
