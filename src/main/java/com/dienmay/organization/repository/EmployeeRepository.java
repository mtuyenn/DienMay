package com.dienmay.organization.repository;

import com.dienmay.organization.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    // join fetch: nạp role và branch trong một câu SQL, tránh N+1 và lỗi LazyInitializationException.
    @Query("""
            select e from Employee e
            join fetch e.role
            join fetch e.branch
            where e.username = :username
            """)
    Optional<Employee> findWithRoleAndBranchByUsername(@Param("username") String username);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths={"role","branch"})
    @Query("select e from Employee e where e.id=:id")
    Optional<Employee> findSalesActor(@Param("id") Long id);

    // Scalar query: không dùng entity cũ trong persistence context để xác minh session.
    @Query("select (count(e)>0) from Employee e where e.id=:id and e.active=true and e.branch.active=true and e.branch.id=:branchId and concat('ROLE_',e.role.code)=:authority")
    boolean matchesSession(@Param("id") Long id,@Param("branchId") Long branchId,@Param("authority") String authority);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths={"role","branch"})
    @Query("select e from Employee e where (:keyword is null or lower(e.username) like :keyword escape '!' or lower(e.fullName) like :keyword escape '!') and (:role is null or e.role.code=:role) and (:branch is null or e.branch.id=:branch) and (:active is null or e.active=:active)")
    org.springframework.data.domain.Page<Employee> search(@Param("keyword") String keyword,@Param("role") String role,@Param("branch") Long branch,@Param("active") Boolean active,org.springframework.data.domain.Pageable pageable);

    @Query("select count(e) from Employee e where e.active=true and e.branch.active=true and e.role.code='ADMIN'")
    long countLoginAdmins();

    @Query("select e from Employee e join fetch e.role join fetch e.branch where e.active=true and e.branch.active=true and e.role.code='ADMIN' order by e.id asc")
    java.util.List<Employee> findActiveAdmins(org.springframework.data.domain.Pageable pageable);

    boolean existsByUsername(String username);
}
