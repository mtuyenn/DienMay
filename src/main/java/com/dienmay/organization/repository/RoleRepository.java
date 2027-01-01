package com.dienmay.organization.repository;

import com.dienmay.organization.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {
    // Mutex DB dùng chung mọi thao tác có thể giảm số ADMIN đăng nhập được.
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from Role r where r.code='ADMIN'")
    Role lockAdminRole();
    Optional<Role> findByCode(String code);
}
