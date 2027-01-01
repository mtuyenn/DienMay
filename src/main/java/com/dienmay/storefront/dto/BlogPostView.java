package com.dienmay.storefront.dto;

import java.util.List;

public record BlogPostView(
        String slug,
        String categoryBadge,
        String title,
        String summary,
        String publishedDate,
        String readTime,
        String coverImage,
        List<String> highlights,
        List<String> paragraphs,
        String voucherCode,
        String voucherNote,
        String ctaLabel,
        String ctaUrl,
        boolean featured
) {}
