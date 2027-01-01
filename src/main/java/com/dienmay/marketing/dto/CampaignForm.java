package com.dienmay.marketing.dto;

import com.dienmay.marketing.entity.CampaignPlacement;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class CampaignForm {
    private String name;
    private CampaignPlacement placement = CampaignPlacement.FLASH_SALE;
    private Long productId;
    private List<Long> productIds = new ArrayList<>();
    private Integer discountPercent;
    private BigDecimal salePrice;
    private int quotaLimit = 50;
    private String startsAt;
    private String endsAt;
    private boolean autoApprove = true;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public CampaignPlacement getPlacement() { return placement; }
    public void setPlacement(CampaignPlacement placement) { this.placement = placement; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public List<Long> getProductIds() { return productIds; }
    public void setProductIds(List<Long> productIds) { this.productIds = productIds == null ? new ArrayList<>() : productIds; }
    public Integer getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(Integer discountPercent) { this.discountPercent = discountPercent; }
    public BigDecimal getSalePrice() { return salePrice; }
    public void setSalePrice(BigDecimal salePrice) { this.salePrice = salePrice; }
    public int getQuotaLimit() { return quotaLimit; }
    public void setQuotaLimit(int quotaLimit) { this.quotaLimit = quotaLimit; }
    public String getStartsAt() { return startsAt; }
    public void setStartsAt(String startsAt) { this.startsAt = startsAt; }
    public String getEndsAt() { return endsAt; }
    public void setEndsAt(String endsAt) { this.endsAt = endsAt; }
    public boolean isAutoApprove() { return autoApprove; }
    public void setAutoApprove(boolean autoApprove) { this.autoApprove = autoApprove; }
}
