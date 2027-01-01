package com.dienmay.storefront.dto;

import java.util.List;

public record ProductDetail(
        ProductCard product,
        String description,
        int warrantyMonths,
        List<BranchAvailability> availability,
        List<String> galleryImages,
        List<SpecGroup> specGroups,
        List<HighlightItem> highlights,
        String articleBody
) {
    public record SpecRow(String label, String value) {}
    public record SpecGroup(String title, List<SpecRow> rows) {}
    public record HighlightItem(String title, String text) {}

    public ProductDetail(ProductCard product, String description, int warrantyMonths, List<BranchAvailability> availability) {
        this(product, description, warrantyMonths, availability,
                product != null && product.imageUrl() != null && !product.imageUrl().isBlank()
                        ? List.of(product.imageUrl())
                        : List.of(),
                List.of(), List.of(), description);
    }

    public ProductDetail(ProductCard product, String description, int warrantyMonths,
                         List<BranchAvailability> availability, List<String> galleryImages) {
        this(product, description, warrantyMonths, availability, galleryImages, List.of(), List.of(), description);
    }
}
