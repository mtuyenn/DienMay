package com.dienmay.orders.web;

import com.dienmay.orders.dto.VnpayIpnResponse;
import com.dienmay.orders.service.VnpayPaymentService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

/**
 * Endpoint nhận IPN Server-to-Server từ VNPAY (GET, không cần phiên đăng nhập trình duyệt).
 */
@RestController
public class VnpayIpnController {
    private final VnpayPaymentService vnpay;

    public VnpayIpnController(VnpayPaymentService vnpay) {
        this.vnpay = vnpay;
    }

    @GetMapping(value = "/api/payments/vnpay/ipn", produces = MediaType.APPLICATION_JSON_VALUE)
    public VnpayIpnResponse ipn(@RequestParam Map<String, String> params) {
        return vnpay.handleIpn(params);
    }
}
