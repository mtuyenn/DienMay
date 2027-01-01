package com.dienmay.marketing.repository;

import com.dienmay.marketing.entity.HeroBanner;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface HeroBannerRepository extends JpaRepository<HeroBanner, Long> {
    List<HeroBanner> findAllByActiveTrueOrderBySortOrderAscIdAsc();
    List<HeroBanner> findAllByOrderBySortOrderAscIdAsc();
}
