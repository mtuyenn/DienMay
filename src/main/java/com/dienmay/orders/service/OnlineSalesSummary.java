package com.dienmay.orders.service;

import java.math.BigDecimal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class OnlineSalesSummary {
    private final JdbcTemplate jdbc;

    public OnlineSalesSummary(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Totals(long completedOrders, BigDecimal gross, BigDecimal refunded) {
        public BigDecimal net() {
            return gross.subtract(refunded);
        }
    }

    // Một hóa đơn có thể có nhiều phiếu trả. Cộng các phiếu trước để tránh nhân doanh thu.
    public Totals totals() {
        return jdbc.queryForObject("""
                SELECT COUNT(*) AS completed,
                       COALESCE(SUM(i.total_amount), 0) AS gross,
                       COALESCE(SUM(r.refunded), 0) AS refunded
                FROM orders o JOIN invoice i ON i.order_id = o.id
                LEFT JOIN (
                    SELECT invoice_id, SUM(refund_total) AS refunded
                    FROM sales_return GROUP BY invoice_id
                ) r ON r.invoice_id = i.id
                WHERE o.status = 'COMPLETED'
                """, (row, index) -> new Totals(row.getLong("completed"),
                        row.getBigDecimal("gross"), row.getBigDecimal("refunded")));
    }
}
