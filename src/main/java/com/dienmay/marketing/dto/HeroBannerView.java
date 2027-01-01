package com.dienmay.marketing.dto;

public record HeroBannerView(
        Long id,
        String badgeText,
        String title,
        String subtitle,
        String ctaLabel,
        String ctaUrl,
        String imageUrl,
        int sortOrder,
        boolean active
) {}
