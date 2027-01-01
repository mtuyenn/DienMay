package com.dienmay.storefront.web;

import com.dienmay.customer.web.CustomerController;
import com.dienmay.customer.web.CustomerPasswordResetController;
import com.dienmay.orders.web.OrderController;
import com.dienmay.orders.web.OrderLookupController;
import com.dienmay.storefront.dto.CatalogChoice;
import com.dienmay.storefront.service.StorefrontService;
import com.dienmay.warranty.web.CustomerWarrantyController;
import com.dienmay.warranty.web.PublicWarrantyController;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(assignableTypes = {
        StorefrontController.class,
        CartController.class,
        CustomerController.class,
        CustomerPasswordResetController.class,
        OrderController.class,
        OrderLookupController.class,
        PublicWarrantyController.class,
        CustomerWarrantyController.class
})
public class StorefrontNavigation {
    private final ObjectProvider<StorefrontService> storefront;

    public StorefrontNavigation(ObjectProvider<StorefrontService> storefront) {
        this.storefront = storefront;
    }

    @ModelAttribute
    public void populateHeaderCatalog(Model model) {
        StorefrontService service = storefront.getIfAvailable();
        if (service == null) {
            return;
        }
        @SuppressWarnings("unchecked")
        List<CatalogChoice> cats = model.containsAttribute("categories")
                ? (List<CatalogChoice>) model.asMap().get("categories")
                : null;
        if (cats == null) {
            cats = service.categories();
            if (cats != null) {
                model.addAttribute("categories", cats);
            }
        }
        if (cats != null) {
            Map<String, CatalogChoice> catMap = new LinkedHashMap<>();
            for (CatalogChoice c : cats) {
                if (c != null && c.name() != null) {
                    catMap.put(c.name().trim().toLowerCase(Locale.ROOT), c);
                }
            }
            // Menu và danh mục có thể dùng hai tên khác nhau cho cùng một nhóm hàng.
            if (catMap.containsKey("điều hòa")) {
                catMap.putIfAbsent("máy lạnh", catMap.get("điều hòa"));
            }
            model.addAttribute("catMap", catMap);
        }
        if (!model.containsAttribute("navBrands")) {
            List<CatalogChoice> brands = service.brands();
            if (brands != null) {
                model.addAttribute("navBrands", brands);
            }
        }
    }
}
