package com.dienmay.storefront.service;

import com.dienmay.catalog.entity.Product;
import com.dienmay.storefront.repository.PublicProductRepository;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nhóm các sản phẩm cùng dòng chỉ khác dung lượng/kích thước/dung tích thành thanh chọn phiên bản (giống ĐMX)
 * và cung cấp bảng chọn màu sắc phù hợp theo từng dòng sản phẩm.
 */
@Service
@Transactional(readOnly = true)
public class ProductVariantResolver {

    public record VariantOption(Long productId, String label, BigDecimal price, boolean current) {}
    public record ColorOption(String name, String hex) {}

    private static final Pattern CAPACITY_TOKEN = Pattern.compile(
            "(?i)\\b(\\d+(?:[.,]\\d+)?)\\s*(gb|tb|inch|kg|hp|lít|lit)\\b");

    private final PublicProductRepository products;

    public ProductVariantResolver(PublicProductRepository products) {
        this.products = products;
    }

    public List<VariantOption> siblingVariants(Long currentProductId) {
        if (currentProductId == null) return List.of();
        var currentOpt = products.findActive(currentProductId);
        if (currentOpt.isEmpty()) return List.of();
        Product current = currentOpt.get();
        ParsedName curParsed = parseVariant(current.getName());
        if (curParsed == null) return List.of();

        Long catId = current.getCategory() == null ? null : current.getCategory().getId();
        Long brandId = current.getBrand() == null ? null : current.getBrand().getId();
        if (catId == null) return List.of();

        List<Product> all = products.findAllActiveForShowcase();
        if (all == null || all.isEmpty()) return List.of();

        List<VariantOption> matches = new ArrayList<>();
        Set<String> seenLabels = new HashSet<>();
        for (Product p : all) {
            if (p.getCategory() == null || !Objects.equals(catId, p.getCategory().getId())) continue;
            Long pBrand = p.getBrand() == null ? null : p.getBrand().getId();
            if (!Objects.equals(brandId, pBrand)) continue;
            ParsedName pn = parseVariant(p.getName());
            if (pn == null || !pn.familyKey().equals(curParsed.familyKey())) continue;
            if (!seenLabels.add(pn.label().toLowerCase(Locale.ROOT))) continue;
            matches.add(new VariantOption(p.getId(), pn.label(), p.getPrice(), Objects.equals(p.getId(), currentProductId)));
        }
        if (matches.size() < 2) return List.of();
        matches.sort(Comparator.comparing(VariantOption::price, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(VariantOption::productId));
        return List.copyOf(matches);
    }

    public List<ColorOption> colorsFor(String categoryName, String productName) {
        String cat = categoryName == null ? "" : categoryName.toLowerCase(Locale.ROOT);
        String name = productName == null ? "" : productName.toLowerCase(Locale.ROOT);

        if (cat.contains("điện thoại") || name.contains("iphone") || name.contains("galaxy") || name.contains("redmi") || name.contains("xiaomi")) {
            if (name.contains("17 pro") || name.contains("18 pro")) {
                return List.of(
                        new ColorOption("Cam Vũ Trụ", "#d95b26"),
                        new ColorOption("Xanh Đậm", "#1d2d50"),
                        new ColorOption("Bạc", "#d6dae0"),
                        new ColorOption("Đen Titan", "#2b2d32")
                );
            }
            if (name.contains("iphone")) {
                return List.of(
                        new ColorOption("Đen", "#22252a"),
                        new ColorOption("Trắng", "#f3f4f6"),
                        new ColorOption("Hồng", "#f2b8c6"),
                        new ColorOption("Xanh Dương", "#4a78b5")
                );
            }
            return List.of(
                    new ColorOption("Đen", "#22252a"),
                    new ColorOption("Xám Titan", "#7d848d"),
                    new ColorOption("Xanh Dương", "#4f7eb3"),
                    new ColorOption("Tím", "#9d89bc")
            );
        }
        if (cat.contains("tivi") || cat.contains("loa")) {
            return List.of(
                    new ColorOption("Đen", "#1e2228"),
                    new ColorOption("Xám Titan", "#68707a")
            );
        }
        if (cat.contains("tủ lạnh") || cat.contains("máy giặt") || cat.contains("máy sấy")) {
            return List.of(
                    new ColorOption("Đen Gương", "#1f2329"),
                    new ColorOption("Bạc Inox", "#c2c8cf"),
                    new ColorOption("Xám Đậm", "#585f68"),
                    new ColorOption("Trắng", "#f3f5f8")
            );
        }
        if (cat.contains("laptop")) {
            return List.of(
                    new ColorOption("Bạc", "#cfd5dc"),
                    new ColorOption("Xám Không Gian", "#5c646e"),
                    new ColorOption("Đen", "#22252a")
            );
        }
        if (cat.contains("máy lạnh") || cat.contains("điều hòa") || cat.contains("máy nước nóng")) {
            return List.of(
                    new ColorOption("Trắng", "#f5f7fa"),
                    new ColorOption("Bạc", "#d1d7de")
            );
        }
        return List.of(
                new ColorOption("Đen", "#22252a"),
                new ColorOption("Trắng", "#f3f5f8"),
                new ColorOption("Xám", "#7b828c")
        );
    }

    private record ParsedName(String familyKey, String label) {}

    private static ParsedName parseVariant(String rawName) {
        if (rawName == null || rawName.isBlank()) return null;
        Matcher m = CAPACITY_TOKEN.matcher(rawName);
        String lastNum = null, lastUnit = null;
        int start = -1, end = -1;
        while (m.find()) {
            lastNum = m.group(1);
            lastUnit = m.group(2);
            start = m.start();
            end = m.end();
        }
        if (lastNum == null || start < 0) return null;
        String unitNorm = switch (lastUnit.toLowerCase(Locale.ROOT)) {
            case "gb" -> "GB";
            case "tb" -> "TB";
            case "hp" -> "HP";
            case "lit", "lít" -> "lít";
            default -> lastUnit.toLowerCase(Locale.ROOT);
        };
        String label = lastNum + (unitNorm.equals("GB") || unitNorm.equals("TB") ? " " + unitNorm : " " + unitNorm);
        // Xóa mã model ngắn phía sau số đo nếu có (VD: "RT38CG6584B1SV") chỉ khi familyKey còn đủ dài
        String family = (rawName.substring(0, start) + " " + rawName.substring(end))
                .replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
        if (family.length() < 4) return null;
        return new ParsedName(family, label);
    }
}
