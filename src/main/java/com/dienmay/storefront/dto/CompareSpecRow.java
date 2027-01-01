package com.dienmay.storefront.dto;

import java.util.List;

public record CompareSpecRow(
        String groupTitle,
        String label,
        List<String> values,
        boolean different
) {}
