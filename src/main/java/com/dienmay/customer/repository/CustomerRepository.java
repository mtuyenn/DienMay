package com.dienmay.customer.repository;
import com.dienmay.customer.entity.Customer;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
public interface CustomerRepository extends JpaRepository<Customer,Long> {
    // Scalar query đọc trạng thái DB hiện hành, không dùng entity đã cache trong request.
    @Query("select c.passwordHash from Customer c where c.id=:id and c.active=true")
    Optional<String> findActivePasswordHash(@Param("id") Long id);
    Optional<Customer> findByEmail(String email);
    Optional<Customer> findByPhone(String phone);
    boolean existsByEmail(String email);
    boolean existsByPhone(String phone);
    boolean existsByPhoneAndIdNot(String phone,Long id);
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) @Query("select c from Customer c where c.id=:id")
    Optional<Customer> findForUpdate(@Param("id") Long id);
}
