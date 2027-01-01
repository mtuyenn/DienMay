package com.dienmay.sales.repository;

import com.dienmay.sales.entity.InstallmentPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface InstallmentPlanRepository extends JpaRepository<InstallmentPlan, Long> {
    List<InstallmentPlan> findAllByActiveTrueOrderByTermMonthsAsc();
}
