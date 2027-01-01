package com.dienmay.orders.repository;

import com.dienmay.orders.entity.PaymentAttempt;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, Long> {
    Optional<PaymentAttempt> findByTxnRef(String txnRef);

    @Query("select a.order.id from PaymentAttempt a where a.txnRef = :txnRef")
    Optional<Long> findOrderId(@Param("txnRef") String txnRef);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from PaymentAttempt a where a.txnRef = :txnRef")
    Optional<PaymentAttempt> findByTxnRefForUpdate(@Param("txnRef") String txnRef);
}
