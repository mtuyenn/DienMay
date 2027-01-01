package com.dienmay.sales.repository;

import com.dienmay.sales.entity.InstallmentSchedule;
import com.dienmay.sales.entity.InstallmentScheduleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface InstallmentScheduleRepository extends JpaRepository<InstallmentSchedule, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM InstallmentSchedule s WHERE s.id = :id")
    Optional<InstallmentSchedule> findByIdForUpdate(@Param("id") Long id);

    List<InstallmentSchedule> findAllByContractIdOrderByInstallmentNoAsc(Long contractId);

    Optional<InstallmentSchedule> findByContractIdAndInstallmentNo(Long contractId, int installmentNo);

    List<InstallmentSchedule> findAllByContractIdInOrderByContractIdAscInstallmentNoAsc(List<Long> contractIds);

    long countByContractIdAndStatusNot(Long contractId, InstallmentScheduleStatus status);
}
