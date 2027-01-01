package com.dienmay.orders.exception;

import com.dienmay.common.exception.BusinessException;

/**
 * Ném ra khi đơn giá thực tế trên server tăng so với giá khách đã xem lúc mở trang thanh toán,
 * yêu cầu làm mới bản nháp để khách xác nhận lại trước khi tạo đơn.
 */
public class OrderPriceChangedException extends BusinessException {
    public OrderPriceChangedException(String message) {
        super(message);
    }
}
