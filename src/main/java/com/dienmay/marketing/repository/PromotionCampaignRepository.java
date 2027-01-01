package com.dienmay.marketing.repository;

import com.dienmay.marketing.entity.ApprovalStatus;
import com.dienmay.marketing.entity.CampaignPlacement;
import com.dienmay.marketing.entity.PromotionCampaign;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PromotionCampaignRepository extends JpaRepository<PromotionCampaign, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from PromotionCampaign c join fetch c.product where c.id = :id")
    Optional<PromotionCampaign> findForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"product", "createdBy", "approvedBy"})
    @Query("select c from PromotionCampaign c where (:status is null or c.status = :status) order by c.createdAt desc, c.id desc")
    List<PromotionCampaign> findAllByOptionalStatus(@Param("status") ApprovalStatus status);

    @EntityGraph(attributePaths = {"product"})
    @Query("""
        select c from PromotionCampaign c
        where c.placement = :placement
          and c.status = com.dienmay.marketing.entity.ApprovalStatus.APPROVED
          and c.startsAt <= :now and c.endsAt >= :now
          and c.usedCount < c.quotaLimit
        order by c.endsAt asc, c.salePrice asc
        """)
    List<PromotionCampaign> findLiveByPlacement(@Param("placement") CampaignPlacement placement, @Param("now") LocalDateTime now);

    @EntityGraph(attributePaths = {"product"})
    @Query("""
        select c from PromotionCampaign c
        where c.product.id in :productIds
          and c.status = com.dienmay.marketing.entity.ApprovalStatus.APPROVED
          and c.startsAt <= :now and c.endsAt >= :now
          and c.usedCount < c.quotaLimit
        order by c.salePrice asc, c.endsAt asc
        """)
    List<PromotionCampaign> findLiveByProductIds(@Param("productIds") Collection<Long> productIds, @Param("now") LocalDateTime now);

    @EntityGraph(attributePaths = {"product"})
    @Query("""
        select c from PromotionCampaign c
        where c.status = com.dienmay.marketing.entity.ApprovalStatus.APPROVED
          and c.startsAt > :now and c.endsAt > c.startsAt
          and c.usedCount < c.quotaLimit
        order by c.startsAt asc, c.salePrice asc
        """)
    List<PromotionCampaign> findUpcomingApproved(@Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select c from PromotionCampaign c
        where c.product.id = :productId
          and c.status = com.dienmay.marketing.entity.ApprovalStatus.APPROVED
          and c.startsAt <= :now and c.endsAt >= :now
          and c.usedCount < c.quotaLimit
        order by c.salePrice asc, c.id asc
        """)
    List<PromotionCampaign> findLiveForUpdateByProductId(@Param("productId") Long productId, @Param("now") LocalDateTime now);
}
