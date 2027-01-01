package com.dienmay.storefront.dto;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;

public record CatalogChoice(Long id, String name, String imageUrl, BigDecimal minPrice) {
    public CatalogChoice(Long id, String name) {
        this(id, name, null, null);
    }

    public CatalogChoice(Long id, String name, String imageUrl) {
        this(id, name, imageUrl, null);
    }

    public String minPriceBadge() {
        if (minPrice == null || minPrice.signum() <= 0) {
            return null;
        }
        long vnd = minPrice.longValue();
        if (vnd >= 1000L) {
            long thousands = Math.round(vnd / 1000.0);
            DecimalFormatSymbols sym = new DecimalFormatSymbols();
            sym.setGroupingSeparator('.');
            DecimalFormat fmt = new DecimalFormat("#,###", sym);
            return fmt.format(thousands) + "k";
        }
        return vnd + "đ";
    }
}
