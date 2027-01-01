package com.dienmay.inventory.repository;

import com.dienmay.inventory.serial.SerialHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SerialHistoryRepository extends JpaRepository<SerialHistory, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"fromBranch", "toBranch"})
    java.util.List<SerialHistory> findAllBySerialItemIdOrderByChangedAtAscIdAsc(Long serialItemId);
}
