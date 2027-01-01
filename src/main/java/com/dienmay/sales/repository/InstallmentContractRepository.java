package com.dienmay.sales.repository;

import com.dienmay.sales.entity.InstallmentContract;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface InstallmentContractRepository extends JpaRepository<InstallmentContract, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM InstallmentContract c WHERE c.id = :id")
    Optional<InstallmentContract> findByIdForUpdate(@Param("id") Long id);
}
