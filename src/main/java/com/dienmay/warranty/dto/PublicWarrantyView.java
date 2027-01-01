package com.dienmay.warranty.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import com.dienmay.warranty.entity.WarrantyTicketStatus;

// Cấu trúc riêng: không chứa định danh khách, chi nhánh, giá vốn hay Serial nội bộ.
public record PublicWarrantyView(String productName, LocalDate startDate, LocalDate endDate,
                                 boolean valid, long daysRemaining, WarrantyTicketStatus repairStatus,
                                 String categoryName, String brandName, boolean homeService,
                                 List<PastTicket> ticketHistory) {
    public record PastTicket(WarrantyTicketStatus status, LocalDateTime receivedAt,
                             LocalDateTime completedAt, LocalDateTime returnedAt) {}

    public PublicWarrantyView(String productName, LocalDate startDate, LocalDate endDate,
                              boolean valid, long daysRemaining, WarrantyTicketStatus repairStatus) {
        this(productName, startDate, endDate, valid, daysRemaining, repairStatus, null, null, false, List.of());
    }

    public PublicWarrantyView(String productName, LocalDate startDate, LocalDate endDate,
                              boolean valid, long daysRemaining, WarrantyTicketStatus repairStatus,
                              String categoryName, String brandName, boolean homeService) {
        this(productName, startDate, endDate, valid, daysRemaining, repairStatus, categoryName, brandName, homeService, List.of());
    }
}
