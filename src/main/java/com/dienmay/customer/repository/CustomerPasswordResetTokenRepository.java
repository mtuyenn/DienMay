package com.dienmay.customer.repository;

import com.dienmay.customer.entity.CustomerPasswordResetToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.Optional;

public interface CustomerPasswordResetTokenRepository extends JpaRepository<CustomerPasswordResetToken, Long> {
    @EntityGraph(attributePaths = "customer")
    Optional<CustomerPasswordResetToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from CustomerPasswordResetToken t join fetch t.customer where t.tokenHash = :hash")
    Optional<CustomerPasswordResetToken> findForUpdateByTokenHash(@Param("hash") String hash);

    @Modifying
    @Query("update CustomerPasswordResetToken t set t.usedAt = :now where t.customer.id = :customerId and t.usedAt is null")
    int invalidateActiveForCustomer(@Param("customerId") Long customerId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("delete from CustomerPasswordResetToken t where t.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") LocalDateTime cutoff);
}
