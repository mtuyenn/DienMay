package com.dienmay.marketing.repository;

import com.dienmay.marketing.entity.ApprovalStatus;
import com.dienmay.marketing.entity.Voucher;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface VoucherRepository extends JpaRepository<Voucher, Long> {
    boolean existsByCode(String code);

    Optional<Voucher> findByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Voucher v where v.code = :code")
    Optional<Voucher> findForUpdateByCode(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Voucher v where v.id = :id")
    Optional<Voucher> findForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"createdBy", "approvedBy"})
    @Query("select v from Voucher v where (:status is null or v.status = :status) order by v.createdAt desc, v.id desc")
    List<Voucher> findAllByOptionalStatus(@Param("status") ApprovalStatus status);
}
