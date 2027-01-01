package com.dienmay.warranty.repository;

import com.dienmay.warranty.entity.WarrantyTicketImage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WarrantyTicketImageRepository extends JpaRepository<WarrantyTicketImage, Long> {
    List<WarrantyTicketImage> findByTicketIdOrderByIdAsc(Long ticketId);
    Optional<WarrantyTicketImage> findByIdAndTicketId(Long id, Long ticketId);
}
